package com.nestscout.a2ui.android.core.security

import com.nestscout.a2ui.contract.catalog.DataBindingPath
import com.nestscout.a2ui.contract.catalog.PropertyCardV1Props
import com.nestscout.a2ui.contract.catalog.PropertyCardV2Props
import com.nestscout.a2ui.contract.domain.EnergyClass
import com.nestscout.a2ui.contract.domain.VisitMode
import com.nestscout.a2ui.contract.domain.VisitTimeSlot
import com.nestscout.a2ui.contract.protocol.A2uiCatalogIds
import com.nestscout.a2ui.contract.protocol.A2uiComponentNode
import com.nestscout.a2ui.contract.protocol.A2uiWireEvent
import com.nestscout.a2ui.contract.protocol.ClientCapabilities
import com.nestscout.a2ui.contract.protocol.CorrectionStrategy
import com.nestscout.a2ui.contract.protocol.UiErrorCode
import com.nestscout.a2ui.contract.protocol.UiErrorResolution
import com.nestscout.a2ui.contract.protocol.VisitRequestSubmission
import com.nestscout.a2ui.contract.schema.ValidationResult
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SecurityModuleTest {

    private val json = Json { encodeDefaults = true }
    private val allowlist = ImageUrlAllowlist()
    private val sanitizer = PayloadSanitizer(allowlist)
    private val fallbackPolicy = SafeFallbackPolicy(sanitizer)

    @Test
    fun `ImageUrlAllowlist accepts approved HTTPS hosts and blocks unsafe URLs`() {
        val valid = allowlist.validate("https://images.unsplash.com/photo-1502672260266-1c1ef2d93688?w=800")
        assertIs<ClientUrlValidationResult.Allowed>(valid)
        assertTrue(allowlist.isAllowed("https://cdn.nestscout.example/listings/apt-01.jpg"))

        assertIs<ClientUrlValidationResult.Blocked>(
            allowlist.validate("http://images.unsplash.com/photo-1502672260266-1c1ef2d93688"),
        )
        assertIs<ClientUrlValidationResult.Blocked>(
            allowlist.validate("https://admin:secret@images.unsplash.com/photo.jpg"),
        )
        assertIs<ClientUrlValidationResult.Blocked>(
            allowlist.validate("https://192.168.1.10/photo.jpg"),
        )
        assertIs<ClientUrlValidationResult.Blocked>(
            allowlist.validate("https://[::1]/photo.jpg"),
        )
        assertIs<ClientUrlValidationResult.Blocked>(
            allowlist.validate("https://images.unsplash.com/photos/../private/key"),
        )
        assertIs<ClientUrlValidationResult.Blocked>(
            allowlist.validate("https://tracker.evil.example/pixel.png"),
        )

        assertNull(allowlist.sanitizeOrNull("https://tracker.evil.example/pixel.png"))
        assertEquals(
            ImageUrlAllowlist.DEFAULT_VERIFIED_PLACEHOLDER_URL,
            allowlist.sanitizeOrPlaceholder("https://tracker.evil.example/pixel.png"),
        )
    }

    @Test
    fun `PayloadSanitizer rejects v2 CreateSurface when client advertises v1-only capabilities`() {
        val v1OnlyCapabilities = ClientCapabilities(
            supportedCatalogIds = setOf(
                A2uiCatalogIds.BASIC_M3_CATALOG_ID,
                A2uiCatalogIds.NESTSCOUT_V1_CATALOG_ID,
            ),
            maxComparisonItems = 2,
        )

        val createV2 = A2uiWireEvent.CreateSurface(
            surfaceId = "search-turn-1",
            catalogId = A2uiCatalogIds.NESTSCOUT_V2_CATALOG_ID,
        )
        val result = sanitizer.sanitizeWireEvent(createV2, v1OnlyCapabilities)
        val rejected = assertIs<WireEventSanitizationResult.RejectedSurface>(result)
        assertEquals(UiErrorCode.UNKNOWN_COMPONENT, rejected.errorCode)
    }

    @Test
    fun `PayloadSanitizer isolates invalid or unsafe components without dropping valid siblings`() {
        val validCardProps = PropertyCardV2Props(
            propertyId = "apt-01",
            title = "Bilocale Isola",
            neighborhood = "Isola",
            priceEur = 1450,
            pricePerSqm = 22,
            sqm = 65,
            rooms = 2,
            energyClass = EnergyClass.A2,
            imageUrl = "https://images.unsplash.com/photo-1502672260266-1c1ef2d93688",
            matchScore = 92,
            highlights = listOf("Terrazzo"),
            isFavoriteBinding = DataBindingPath("/favorites/apt-01"),
        )
        val validNode = A2uiComponentNode(
            id = "card-apt-01",
            component = mapOf(A2uiCatalogIds.V2.PROPERTY_CARD to json.encodeToJsonElement(validCardProps).jsonObject),
        )

        val unknownNode = A2uiComponentNode(
            id = "rogue-script",
            component = mapOf("urn:nestscout:v2:ArbitraryWebView" to buildJsonObject { put("html", "<script/>") }),
        )

        val unsafeImageProps = validCardProps.copy(
            propertyId = "apt-02",
            imageUrl = "https://evil.example/exfiltrate.jpg",
        )
        val unsafeImageNode = A2uiComponentNode(
            id = "card-apt-02",
            component = mapOf(A2uiCatalogIds.V2.PROPERTY_CARD to json.encodeToJsonElement(unsafeImageProps).jsonObject),
        )

        val traversalBindingProps = validCardProps.copy(
            propertyId = "apt-03",
            isFavoriteBinding = DataBindingPath("/favorites/../secrets/token"),
        )
        val badBindingNode = A2uiComponentNode(
            id = "card-apt-03",
            component = mapOf(
                A2uiCatalogIds.V2.PROPERTY_CARD to json.encodeToJsonElement(traversalBindingProps).jsonObject,
            ),
        )

        val updateEvent = A2uiWireEvent.UpdateComponents(
            surfaceId = "search-turn-1",
            components = listOf(validNode, unknownNode, unsafeImageNode, badBindingNode),
        )

        val outcome = assertIs<WireEventSanitizationResult.PartiallyAccepted>(
            sanitizer.sanitizeWireEvent(updateEvent),
        )
        assertEquals(listOf("card-apt-01"), outcome.sanitizedEvent.components.map { it.id })
        assertEquals(3, outcome.rejectedComponents.size)

        val codesById = outcome.rejectedComponents.associate { it.componentId to it.errorCode }
        assertEquals(UiErrorCode.UNKNOWN_COMPONENT, codesById["rogue-script"])
        assertEquals(UiErrorCode.UNSAFE_URL_BLOCKED, codesById["card-apt-02"])
        assertEquals(UiErrorCode.INVALID_DATA_BINDING, codesById["card-apt-03"])
    }

    @Test
    fun `PayloadSanitizer validates UpdateDataModel paths and visit submission confirmation`() {
        val validDataUpdate = A2uiWireEvent.UpdateDataModel(
            surfaceId = "search-turn-1",
            path = "/filters/maxPriceEur",
            contents = JsonPrimitive(1500),
        )
        assertIs<WireEventSanitizationResult.Accepted>(sanitizer.sanitizeWireEvent(validDataUpdate))

        val invalidDataUpdate = A2uiWireEvent.UpdateDataModel(
            surfaceId = "search-turn-1",
            path = "/filters/../system",
            contents = JsonPrimitive(true),
        )
        val rejectedSurface = assertIs<WireEventSanitizationResult.RejectedSurface>(
            sanitizer.sanitizeWireEvent(invalidDataUpdate),
        )
        assertEquals(UiErrorCode.INVALID_DATA_BINDING, rejectedSurface.errorCode)

        val unconfirmedVisit = VisitRequestSubmission(
            propertyId = "apt-01",
            preferredDate = "2026-12-12",
            timeSlot = VisitTimeSlot.AFTERNOON,
            visitMode = VisitMode.IN_PERSON,
            visitorName = "Giulia Bianchi",
            visitorEmail = "giulia@example.com",
            explicitConfirmed = false,
        )
        assertIs<ValidationResult.Invalid>(sanitizer.validateVisitSubmission(unconfirmedVisit))
        assertIs<ValidationResult.Valid>(
            sanitizer.validateVisitSubmission(unconfirmedVisit.copy(explicitConfirmed = true)),
        )
        assertFalse(sanitizer.isValidBindingPath("relative/path"))
        assertTrue(sanitizer.isValidBindingPath("/"))
    }

    @Test
    fun `SafeFallbackPolicy accepts verified patch and falls back when budget exceeded or patch tampered`() {
        val v1Props = PropertyCardV1Props(
            propertyId = "apt-01",
            title = "Bilocale Isola",
            neighborhood = "Isola",
            priceEur = 1450,
            sqm = 65,
            rooms = 2,
            energyClass = EnergyClass.A2,
            imageUrl = "https://cdn.nestscout.example/listings/apt-01.jpg",
        )
        val downgradedNode = A2uiComponentNode(
            id = "card-apt-01",
            component = mapOf(A2uiCatalogIds.V1.PROPERTY_CARD to json.encodeToJsonElement(v1Props).jsonObject),
        )
        val validResolution = UiErrorResolution(
            accepted = true,
            strategy = CorrectionStrategy.DOWNGRADE_TO_V1,
            patchPayload = buildJsonObject {
                put("catalogId", JsonPrimitive(A2uiCatalogIds.NESTSCOUT_V1_CATALOG_ID))
                put("componentNode", json.encodeToJsonElement(A2uiComponentNode.serializer(), downgradedNode))
            },
            fallbackMessage = "Downgraded to v1",
        )

        val applied = assertIs<FallbackDecision.ApplyPatchedComponent>(
            fallbackPolicy.evaluateResolution(
                componentId = "card-apt-01",
                originalErrorCode = UiErrorCode.RENDER_EXCEPTION,
                resolution = validResolution,
            ),
        )
        assertEquals(A2uiCatalogIds.NESTSCOUT_V1_CATALOG_ID, applied.catalogId)
        assertEquals("card-apt-01", applied.node.id)

        val budgetExceeded = UiErrorResolution(
            accepted = false,
            strategy = CorrectionStrategy.ABORT_RETRY_BUDGET_EXCEEDED,
            patchPayload = null,
            fallbackMessage = "Retry budget exceeded",
        )
        val fallbackCard = assertIs<FallbackDecision.RenderSafeFallbackCard>(
            fallbackPolicy.evaluateResolution(
                componentId = "card-apt-01",
                originalErrorCode = UiErrorCode.RENDER_EXCEPTION,
                resolution = budgetExceeded,
            ),
        )
        assertTrue(fallbackCard.spec.retryExhausted)

        val tamperedPatchNode = A2uiComponentNode(
            id = "card-apt-01",
            component = mapOf(
                A2uiCatalogIds.V1.PROPERTY_CARD to json.encodeToJsonElement(
                    v1Props.copy(imageUrl = "http://untrusted.example/img.jpg"),
                ).jsonObject,
            ),
        )
        val tamperedResolution = validResolution.copy(
            patchPayload = buildJsonObject {
                put("catalogId", JsonPrimitive(A2uiCatalogIds.NESTSCOUT_V1_CATALOG_ID))
                put("componentNode", json.encodeToJsonElement(A2uiComponentNode.serializer(), tamperedPatchNode))
            },
        )
        val rejectedPatchDecision = assertIs<FallbackDecision.RenderSafeFallbackCard>(
            fallbackPolicy.evaluateResolution(
                componentId = "card-apt-01",
                originalErrorCode = UiErrorCode.UNSAFE_URL_BLOCKED,
                resolution = tamperedResolution,
            ),
        )
        assertEquals(UiErrorCode.UNSAFE_URL_BLOCKED, rejectedPatchDecision.spec.errorCode)
    }

    @Test
    fun `PayloadSanitizer enforces recursive binding paths, basic component validation, DataModel limits, and ExternalUrlAllowlist`() {
        val externalAllowlist = ExternalUrlAllowlist()
        assertIs<ClientUrlValidationResult.Allowed>(externalAllowlist.validate("https://nestscout.example/guide"))
        assertIs<ClientUrlValidationResult.Blocked>(externalAllowlist.validate("https://images.unsplash.com/photo.jpg"))

        // C1: nested binding path traversal inside array/object
        val nestedBadBinding = A2uiComponentNode(
            id = "btn-1",
            component = mapOf(
                "Button" to buildJsonObject {
                    put(
                        "action",
                        buildJsonObject {
                            put("name", JsonPrimitive("refine"))
                            put(
                                "context",
                                buildJsonObject {
                                    put("filterBinding", buildJsonObject { put("path", JsonPrimitive("/../secret")) })
                                },
                            )
                        },
                    )
                },
            ),
        )
        val badBindingRes = assertIs<NodeSanitizationResult.Rejected>(sanitizer.inspectNode(nestedBadBinding))
        assertEquals(UiErrorCode.INVALID_DATA_BINDING, badBindingRes.rejected.errorCode)

        // C2: basic component openUrl must satisfy ExternalUrlAllowlist
        val unsafeOpenUrl = A2uiComponentNode(
            id = "btn-evil",
            component = mapOf(
                "Button" to buildJsonObject {
                    put(
                        "action",
                        buildJsonObject {
                            put("openUrl", JsonPrimitive("https://evil.example/phish"))
                        },
                    )
                },
            ),
        )
        val unsafeOpenUrlRes = assertIs<NodeSanitizationResult.Rejected>(sanitizer.inspectNode(unsafeOpenUrl))
        assertEquals(UiErrorCode.UNSAFE_URL_BLOCKED, unsafeOpenUrlRes.rejected.errorCode)

        // C3: UpdateDataModel contents depth limit
        var deepObj = buildJsonObject { put("leaf", JsonPrimitive("ok")) }
        repeat(PayloadSanitizer.MAX_DATA_MODEL_DEPTH + 2) { idx ->
            deepObj = buildJsonObject { put("lvl$idx", deepObj) }
        }
        val deepEvent = A2uiWireEvent.UpdateDataModel(
            surfaceId = "surf-1",
            path = "/",
            contents = deepObj,
        )
        val deepRes = assertIs<WireEventSanitizationResult.RejectedSurface>(sanitizer.sanitizeWireEvent(deepEvent))
        assertEquals(UiErrorCode.SCHEMA_VALIDATION_FAILED, deepRes.errorCode)
    }
}
