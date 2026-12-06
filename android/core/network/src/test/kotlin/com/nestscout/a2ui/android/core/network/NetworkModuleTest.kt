package com.nestscout.a2ui.android.core.network

import com.nestscout.a2ui.android.core.security.FallbackDecision
import com.nestscout.a2ui.contract.protocol.A2uiCatalogIds
import com.nestscout.a2ui.contract.protocol.A2uiComponentNode
import com.nestscout.a2ui.contract.protocol.A2uiWireEvent
import com.nestscout.a2ui.contract.protocol.ClientCapabilities
import com.nestscout.a2ui.contract.protocol.CorrectionStrategy
import com.nestscout.a2ui.contract.protocol.UiActionEvent
import com.nestscout.a2ui.contract.protocol.UiErrorCode
import com.nestscout.a2ui.contract.protocol.UiErrorResolution
import com.nestscout.a2ui.contract.protocol.UiStreamRequest
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.put
import org.junit.jupiter.api.Test
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class NetworkModuleTest {

    @Test
    fun `KtorSseDataSource parses progressive SSE frames and quarantines unknown components`() = runTest {
        val createFrame = NetworkJson.encodeToString(
            A2uiWireEvent.serializer(),
            A2uiWireEvent.CreateSurface(
                surfaceId = "sse-turn-1",
                catalogId = A2uiCatalogIds.NESTSCOUT_V2_CATALOG_ID,
            ),
        )
        val mixedUpdateFrame = NetworkJson.encodeToString(
            A2uiWireEvent.serializer(),
            A2uiWireEvent.UpdateComponents(
                surfaceId = "sse-turn-1",
                components = listOf(
                    A2uiComponentNode(
                        id = "summary-banner",
                        component = mapOf("Text" to buildJsonObject { put("text", "Risultati verificati") }),
                    ),
                    A2uiComponentNode(
                        id = "hallucinated-widget",
                        component = mapOf("urn:nestscout:v99:MagicMap" to buildJsonObject { }),
                    ),
                ),
            ),
        )
        val dataModelFrame = NetworkJson.encodeToString(
            A2uiWireEvent.serializer(),
            A2uiWireEvent.UpdateDataModel(
                surfaceId = "sse-turn-1",
                path = "/",
                contents = buildJsonObject { put("ready", JsonPrimitive(true)) },
            ),
        )

        val ssePayload = buildString {
            appendLine(": stream-open")
            appendLine("id: 1")
            appendLine("event: createSurface")
            appendLine("data: $createFrame")
            appendLine()
            appendLine("id: 2")
            appendLine("event: updateComponents")
            appendLine("data: $mixedUpdateFrame")
            appendLine()
            appendLine("id: 3")
            appendLine("event: updateDataModel")
            appendLine("data: $dataModelFrame")
            appendLine()
        }

        val mockEngine = MockEngine { request ->
            assertEquals("/api/v1/ui/stream", request.url.encodedPath)
            respond(
                content = ssePayload,
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Text.EventStream.toString()),
            )
        }
        val client = HttpClient(mockEngine) {
            install(ContentNegotiation) { json(NetworkJson) }
        }

        val dataSource = KtorSseDataSource(
            config = NetworkEndpointConfig(baseUrl = "http://localhost:8080"),
            httpClient = client,
        )

        val emissions = dataSource.stream(
            UiStreamRequest(sessionId = "sess-1", query = "Bilocale Isola"),
        ).toList()

        assertEquals(3, emissions.size)
        val frame1 = assertIs<A2uiStreamEmission.WireFrame>(emissions[0])
        assertIs<A2uiWireEvent.CreateSurface>(frame1.event)

        val frame2 = assertIs<A2uiStreamEmission.WireFrame>(emissions[1])
        val update = assertIs<A2uiWireEvent.UpdateComponents>(frame2.event)
        assertEquals(listOf("summary-banner"), update.components.map { it.id })
        assertEquals(1, frame2.rejectedComponents.size)
        assertEquals(UiErrorCode.UNKNOWN_COMPONENT, frame2.rejectedComponents.single().errorCode)

        val frame3 = assertIs<A2uiStreamEmission.WireFrame>(emissions[2])
        assertIs<A2uiWireEvent.UpdateDataModel>(frame3.event)
    }

    @Test
    fun `KtorSseDataSource throws A2uiNetworkException on non-2xx HTTP status`() = runTest {
        val mockEngine = MockEngine {
            respond(
                content = """{"error":"Upstream unavailable"}""",
                status = HttpStatusCode.BadGateway,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }
        val dataSource = KtorSseDataSource(
            httpClient = HttpClient(mockEngine),
        )

        val error = assertFailsWith<A2uiNetworkException> {
            dataSource.stream(UiStreamRequest(sessionId = "sess-err", query = "Isola")).toList()
        }
        assertEquals(502, error.statusCode)
    }

    @Test
    fun `OfflineReplayDataSource validates all deterministic JSONL fixtures without crashing`() = runTest {
        val loader = ReplayAssetLoader.fromClasspath()

        ReplayScenario.entries.forEach { scenario ->
            val capabilities = if (scenario == ReplayScenario.SEARCH_V1_DOWNGRADE) {
                ClientCapabilities(
                    supportedCatalogIds = setOf(
                        A2uiCatalogIds.BASIC_M3_CATALOG_ID,
                        A2uiCatalogIds.NESTSCOUT_V1_CATALOG_ID,
                    ),
                    maxComparisonItems = 2,
                )
            } else {
                ClientCapabilities()
            }

            val replay = OfflineReplayDataSource(
                assetLoader = loader,
                forcedScenario = scenario,
            )
            val emissions = replay.stream(
                UiStreamRequest(
                    sessionId = "offline-session",
                    query = "test",
                    capabilities = capabilities,
                ),
            ).toList()

            assertTrue(emissions.size >= 3, "Scenario $scenario must emit at least 3 progressive frames")
            if (scenario == ReplayScenario.MALFORMED_ATTACK_V2) {
                val totalRejected = emissions.filterIsInstance<A2uiStreamEmission.WireFrame>()
                    .sumOf { it.rejectedComponents.size }
                val surfaceRejections = emissions.filterIsInstance<A2uiStreamEmission.SurfaceRejected>()
                assertTrue(totalRejected >= 4, "Attack fixture must isolate malformed/unsafe nodes")
                assertTrue(surfaceRejections.isNotEmpty(), "Attack fixture must isolate blank surfaceId frame")
            } else {
                emissions.forEach { emission ->
                    val wireFrame = assertIs<A2uiStreamEmission.WireFrame>(
                        emission,
                        "Scenario $scenario emitted unexpected surface rejection: $emission",
                    )
                    assertTrue(
                        wireFrame.rejectedComponents.isEmpty(),
                        "Scenario $scenario had rejected components: ${wireFrame.rejectedComponents}",
                    )
                }
            }
        }
    }

    @Test
    fun `OfflineReplayDataSource selects scenario from capabilities, query, and actions`() {
        val replay = OfflineReplayDataSource(assetLoader = ReplayAssetLoader.fromClasspath())

        val v1Caps = ClientCapabilities(
            supportedCatalogIds = setOf(
                A2uiCatalogIds.BASIC_M3_CATALOG_ID,
                A2uiCatalogIds.NESTSCOUT_V1_CATALOG_ID,
            ),
        )
        assertEquals(
            ReplayScenario.SEARCH_V1_DOWNGRADE,
            replay.selectScenario(UiStreamRequest(sessionId = "s1", query = "Isola", capabilities = v1Caps)),
        )
        assertEquals(
            ReplayScenario.COMPARISON_V2,
            replay.selectScenario(UiStreamRequest(sessionId = "s1", query = "Confronta bilocali")),
        )
        assertEquals(
            ReplayScenario.FILTER_REFINE_V2,
            replay.selectScenario(
                UiStreamRequest(
                    sessionId = "s1",
                    query = "Milano",
                    actionEvent = UiActionEvent("surf", "btn", "open_filter_sheet"),
                ),
            ),
        )
        assertEquals(
            ReplayScenario.VISIT_REQUEST_V2,
            replay.selectScenario(UiStreamRequest(sessionId = "s1", query = "Prenota visita apt-01")),
        )
        assertEquals(
            ReplayScenario.SEARCH_V2_PROGRESSIVE,
            replay.selectScenario(UiStreamRequest(sessionId = "s1", query = "Bilocale luminoso Isola")),
        )
    }

    @Test
    fun `UiErrorReporter enforces max 2 retries per turn circuit breaker and supports OfflineUiErrorTransport`() = runTest {
        val networkCalls = AtomicInteger(0)
        val basicCardNode = A2uiComponentNode(
            id = "card-apt-01",
            component = mapOf(
                "Card" to buildJsonObject {
                    put("title", JsonPrimitive("Scheda base"))
                    put("body", JsonPrimitive("Fallback verificato"))
                },
            ),
        )

        val mockEngine = MockEngine {
            val count = networkCalls.incrementAndGet()
            val resolution = UiErrorResolution(
                accepted = true,
                strategy = CorrectionStrategy.FALLBACK_TO_BASIC_CATALOG,
                patchPayload = buildJsonObject {
                    put("catalogId", JsonPrimitive(A2uiCatalogIds.BASIC_M3_CATALOG_ID))
                    put("componentNode", NetworkJson.encodeToJsonElement(A2uiComponentNode.serializer(), basicCardNode))
                },
                fallbackMessage = "Attempt $count resolved",
            )
            respond(
                content = NetworkJson.encodeToString(UiErrorResolution.serializer(), resolution),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }
        val client = HttpClient(mockEngine) {
            install(ContentNegotiation) { json(NetworkJson) }
        }
        val reporter = UiErrorReporter(
            transport = KtorUiErrorTransport(
                config = NetworkEndpointConfig(baseUrl = "http://localhost:8080"),
                httpClient = client,
            ),
        )

        val first = reporter.reportAndResolve(
            sessionId = "sess-cb",
            surfaceId = "turn-1",
            componentId = "card-apt-01",
            catalogId = A2uiCatalogIds.NESTSCOUT_V2_CATALOG_ID,
            errorCode = UiErrorCode.RENDER_EXCEPTION,
            message = "Render failed #1",
        )
        assertFalse(first.shortCircuitedByClient)
        assertIs<FallbackDecision.ApplyPatchedComponent>(first.fallbackDecision)

        val second = reporter.reportAndResolve(
            sessionId = "sess-cb",
            surfaceId = "turn-1",
            componentId = "card-apt-01",
            catalogId = A2uiCatalogIds.NESTSCOUT_V2_CATALOG_ID,
            errorCode = UiErrorCode.RENDER_EXCEPTION,
            message = "Render failed #2",
        )
        assertFalse(second.shortCircuitedByClient)
        assertEquals(2, networkCalls.get())

        val third = reporter.reportAndResolve(
            sessionId = "sess-cb",
            surfaceId = "turn-1",
            componentId = "card-apt-01",
            catalogId = A2uiCatalogIds.NESTSCOUT_V2_CATALOG_ID,
            errorCode = UiErrorCode.RENDER_EXCEPTION,
            message = "Render failed #3",
        )
        assertTrue(third.shortCircuitedByClient)
        assertEquals(2, networkCalls.get(), "Circuit breaker must prevent 3rd HTTP request")
        assertEquals(CorrectionStrategy.ABORT_RETRY_BUDGET_EXCEEDED, third.resolution.strategy)
        val fallbackCard = assertIs<FallbackDecision.RenderSafeFallbackCard>(third.fallbackDecision)
        assertTrue(fallbackCard.spec.retryExhausted)
        assertEquals(3, reporter.exchangeHistory.size)

        reporter.resetTurn(sessionId = "sess-cb", surfaceId = "turn-1")
        val afterReset = reporter.reportAndResolve(
            sessionId = "sess-cb",
            surfaceId = "turn-1",
            componentId = "card-apt-01",
            catalogId = A2uiCatalogIds.NESTSCOUT_V2_CATALOG_ID,
            errorCode = UiErrorCode.RENDER_EXCEPTION,
            message = "Fresh turn attempt",
        )
        assertFalse(afterReset.shortCircuitedByClient)
        assertEquals(3, networkCalls.get())

        val offlineReporter = UiErrorReporter(transport = OfflineUiErrorTransport())
        val offlineFirst = offlineReporter.reportAndResolve(
            sessionId = "offline",
            surfaceId = "replay-1",
            componentId = "card-apt-01",
            catalogId = A2uiCatalogIds.NESTSCOUT_V2_CATALOG_ID,
            errorCode = UiErrorCode.SCHEMA_VALIDATION_FAILED,
            message = "Simulated v2 failure",
        )
        assertEquals(CorrectionStrategy.DOWNGRADE_TO_V1, offlineFirst.resolution.strategy)
        assertIs<FallbackDecision.ApplyPatchedComponent>(offlineFirst.fallbackDecision)
    }

    @Test
    fun `UiErrorReporter handles blank surfaceId and componentId without throwing or calling server`() = runTest {
        val networkCalls = AtomicInteger(0)
        val reporter = UiErrorReporter(
            transport = {
                networkCalls.incrementAndGet()
                error("Transport should not be called for blank IDs")
            },
        )

        val blankSurface = reporter.reportAndResolve(
            sessionId = "sess-1",
            surfaceId = "",
            componentId = "root",
            catalogId = A2uiCatalogIds.NESTSCOUT_V2_CATALOG_ID,
            errorCode = UiErrorCode.SCHEMA_VALIDATION_FAILED,
            message = "surfaceId must not be blank",
        )
        assertTrue(blankSurface.shortCircuitedByClient)
        assertIs<FallbackDecision.RenderSafeFallbackCard>(blankSurface.fallbackDecision)

        val blankComponent = reporter.reportAndResolve(
            sessionId = "sess-1",
            surfaceId = "surf-1",
            componentId = "",
            catalogId = A2uiCatalogIds.NESTSCOUT_V2_CATALOG_ID,
            errorCode = UiErrorCode.SCHEMA_VALIDATION_FAILED,
            message = "Component node id must not be blank",
        )
        assertTrue(blankComponent.shortCircuitedByClient)
        assertIs<FallbackDecision.RenderSafeFallbackCard>(blankComponent.fallbackDecision)
        assertEquals(0, networkCalls.get())
    }

    @Test
    fun `UiErrorReporter rethrows CancellationException instead of swallowing it`() = runTest {
        val reporter = UiErrorReporter(
            transport = { throw CancellationException("Stream cancelled") },
        )

        assertFailsWith<CancellationException> {
            reporter.reportAndResolve(
                sessionId = "sess-cancel",
                surfaceId = "surf-1",
                componentId = "card-1",
                catalogId = A2uiCatalogIds.NESTSCOUT_V2_CATALOG_ID,
                errorCode = UiErrorCode.RENDER_EXCEPTION,
                message = "Render failed",
            )
        }
    }

    @Test
    fun `KtorSseDataSource rejects oversized SSE events`() = runTest {
        val hugeLine = "data: " + "x".repeat(KtorSseDataSource.MAX_SSE_EVENT_BYTES + 128) + "\n\n"
        val mockEngine = MockEngine {
            respond(
                content = hugeLine,
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Text.EventStream.toString()),
            )
        }
        val dataSource = KtorSseDataSource(httpClient = HttpClient(mockEngine))

        assertFailsWith<A2uiNetworkException> {
            dataSource.stream(UiStreamRequest(sessionId = "sess-oversize", query = "Isola")).toList()
        }
    }
}
