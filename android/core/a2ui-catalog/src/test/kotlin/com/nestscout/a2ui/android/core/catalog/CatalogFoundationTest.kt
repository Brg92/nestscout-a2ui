package com.nestscout.a2ui.android.core.catalog

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.nestscout.a2ui.android.core.catalog.components.common.EnergyClassBadge
import com.nestscout.a2ui.android.core.catalog.components.common.SafeComponentFallbackCard
import com.nestscout.a2ui.android.core.catalog.components.common.VerifiedPropertyImage
import com.nestscout.a2ui.android.core.catalog.registry.A2uiWireBridge
import com.nestscout.a2ui.android.core.catalog.registry.CatalogMode
import com.nestscout.a2ui.android.core.catalog.registry.NestScoutA2uiSurfaceHost
import com.nestscout.a2ui.android.core.catalog.registry.NestScoutCatalogRegistry
import com.nestscout.a2ui.android.core.catalog.theme.NestScoutTheme
import com.nestscout.a2ui.android.core.catalog.theme.energyBadgePaletteFor
import com.nestscout.a2ui.android.core.security.SafeFallbackCardSpec
import com.nestscout.a2ui.contract.domain.EnergyClass
import com.nestscout.a2ui.contract.protocol.A2uiCatalogIds
import com.nestscout.a2ui.contract.protocol.A2uiComponentNode
import com.nestscout.a2ui.contract.protocol.A2uiWireEvent
import com.nestscout.a2ui.contract.protocol.CorrectionStrategy
import com.nestscout.a2ui.contract.protocol.UiErrorCode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CatalogFoundationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun nestScoutTheme_rendersEnergyBadgesAndFallbackCard() {
        val spec = SafeFallbackCardSpec(
            componentId = "card-apt-99",
            title = "Componente non supportato",
            message = "Scheda sostituita con vista sicura.",
            errorCode = UiErrorCode.UNKNOWN_COMPONENT,
            strategy = CorrectionStrategy.ABORT_RETRY_BUDGET_EXCEEDED,
            retryExhausted = true,
        )

        composeRule.setContent {
            NestScoutTheme(darkTheme = false, animatedSkeletons = false) {
                Column {
                    EnergyClassBadge(energyClass = EnergyClass.A4)
                    EnergyClassBadge(energyClass = EnergyClass.G)
                    SafeComponentFallbackCard(spec = spec)
                }
            }
        }

        composeRule.onNodeWithTag("energy-badge-A4").assertIsDisplayed()
        composeRule.onNodeWithText("Classe A4").assertIsDisplayed()
        composeRule.onNodeWithTag("energy-badge-G").assertIsDisplayed()
        composeRule.onNodeWithTag("safe-fallback-card-apt-99").assertIsDisplayed()
        composeRule.onNodeWithText("Componente non supportato").assertIsDisplayed()
        composeRule.onNodeWithText("Scheda sostituita con vista sicura.").assertIsDisplayed()

        assertNotEquals(
            energyBadgePaletteFor(EnergyClass.A4).containerColor,
            energyBadgePaletteFor(EnergyClass.G).containerColor,
        )
    }

    @Test
    fun verifiedPropertyImage_blocksUntrustedUrlAndShowsSkeletonWhenLoading() {
        var blockedReason: String? = null

        composeRule.setContent {
            NestScoutTheme(animatedSkeletons = false) {
                Column {
                    VerifiedPropertyImage(
                        imageUrl = "http://evil.example/leak.png",
                        contentDescription = "Appartamento",
                        isLoading = false,
                        onUnsafeUrlBlocked = { reason -> blockedReason = reason },
                        modifier = Modifier.size(120.dp),
                    )
                    VerifiedPropertyImage(
                        imageUrl = "https://images.unsplash.com/photo-1502672260266-1c1ef2d93688",
                        contentDescription = "Appartamento in caricamento",
                        isLoading = true,
                        modifier = Modifier.size(120.dp),
                    )
                }
            }
        }

        composeRule.onNodeWithTag("blocked-image-placeholder").assertIsDisplayed()
        composeRule.onNodeWithTag("property-image-skeleton").assertIsDisplayed()
        composeRule.runOnIdle {
            val reason = assertNotNull(blockedReason)
            assertTrue(reason.contains("https"))
        }
    }

    @Test
    fun catalogRegistry_enforcesModeCapabilitiesAndRendersBasicSurfaceViaProcessor() {
        val registry = NestScoutCatalogRegistry()

        val v1OnlyCatalogs = registry.buildCatalogs(CatalogMode.V1_ONLY)
        assertEquals(
            setOf(A2uiCatalogIds.BASIC_M3_CATALOG_ID, A2uiCatalogIds.NESTSCOUT_V1_CATALOG_ID),
            v1OnlyCatalogs.map { it.id }.toSet(),
        )
        assertFalse(CatalogMode.V1_ONLY.toClientCapabilities().supportsV2())
        assertTrue(CatalogMode.V1_AND_V2.toClientCapabilities().supportsV2())

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val processor = registry.createMessageProcessor(CatalogMode.V1_AND_V2)
            scope.launch { processor.collectMessages() }

            processor.processMessage(
                A2uiWireBridge.toEngineMessage(
                    A2uiWireEvent.CreateSurface(
                        surfaceId = "foundation-surface",
                        catalogId = A2uiCatalogIds.BASIC_M3_CATALOG_ID,
                    ),
                ),
            )
            processor.processMessage(
                A2uiWireBridge.toEngineMessage(
                    A2uiWireEvent.UpdateComponents(
                        surfaceId = "foundation-surface",
                        components = listOf(
                            A2uiComponentNode(
                                id = "root",
                                component = mapOf(
                                    "Column" to buildJsonObject {
                                        put(
                                            "children",
                                            buildJsonArray {
                                                add(JsonPrimitive("banner"))
                                                add(JsonPrimitive("summary-card"))
                                            },
                                        )
                                    },
                                ),
                            ),
                            A2uiComponentNode(
                                id = "banner",
                                component = mapOf(
                                    "Text" to buildJsonObject {
                                        put("text", JsonPrimitive("Superficie A2UI verificata"))
                                    },
                                ),
                            ),
                            A2uiComponentNode(
                                id = "summary-card",
                                component = mapOf(
                                    "Card" to buildJsonObject {
                                        put("title", JsonPrimitive("Scheda base M3"))
                                        put("body", JsonPrimitive("Isola - EUR 1550/mese"))
                                    },
                                ),
                            ),
                        ),
                    ),
                ),
            )

            val surface = processor.activeSurfaces.value.firstOrNull()
            assertNotNull(surface, "A2uiMessageProcessor must expose active surface after CreateSurface")

            var recompositions = 0
            composeRule.setContent {
                NestScoutTheme(animatedSkeletons = false) {
                    NestScoutA2uiSurfaceHost(
                        surfaceModel = surface,
                        onRecomposition = { recompositions += 1 },
                    )
                }
            }

            composeRule.onNodeWithText("Superficie A2UI verificata").assertIsDisplayed()
            composeRule.onNodeWithText("Scheda base M3").assertIsDisplayed()
            composeRule.onNodeWithText("Isola - EUR 1550/mese").assertIsDisplayed()
            assertTrue(recompositions >= 1)

            val fallbackPatch = A2uiWireBridge.buildFallbackPatchMessage(
                surfaceId = "foundation-surface",
                spec = SafeFallbackCardSpec(
                    componentId = "summary-card",
                    title = "Risorsa esterna bloccata",
                    message = "Elemento sostituito in-place.",
                    errorCode = UiErrorCode.UNSAFE_URL_BLOCKED,
                    strategy = CorrectionStrategy.ABORT_RETRY_BUDGET_EXCEEDED,
                    retryExhausted = true,
                ),
            )
            processor.processMessage(fallbackPatch)
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("safe-fallback-summary-card").assertIsDisplayed()
            composeRule.onNodeWithText("Elemento sostituito in-place.").assertIsDisplayed()
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun a2uiContractSmoke_v2CatalogContainsNeighborhoodChipAndGuardedFunctions() {
        val registry = NestScoutCatalogRegistry()
        val v2Catalog = registry.buildCatalogs(CatalogMode.V1_AND_V2).last()
        val componentNames = v2Catalog.components.map { it.name }.toSet()

        assertTrue(A2uiCatalogIds.V2.NEIGHBORHOOD_CHIP in componentNames)
        assertTrue(A2uiCatalogIds.V2.PROPERTY_CARD in componentNames)
        assertTrue(A2uiCatalogIds.V1.PROPERTY_CARD in componentNames)
    }
}
