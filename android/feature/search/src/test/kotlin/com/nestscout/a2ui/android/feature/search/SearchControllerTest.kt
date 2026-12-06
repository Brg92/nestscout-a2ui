package com.nestscout.a2ui.android.feature.search

import com.nestscout.a2ui.android.core.catalog.registry.CatalogMode
import com.nestscout.a2ui.android.core.network.A2uiStreamDataSource
import com.nestscout.a2ui.android.core.network.A2uiStreamEmission
import com.nestscout.a2ui.android.core.network.OfflineReplayDataSource
import com.nestscout.a2ui.android.core.network.OfflineUiErrorTransport
import com.nestscout.a2ui.android.core.network.ReplayAssetLoader
import com.nestscout.a2ui.android.core.network.ReplayScenario
import com.nestscout.a2ui.android.core.network.UiErrorReporter
import com.nestscout.a2ui.android.core.security.PayloadSanitizer
import com.nestscout.a2ui.android.core.security.RejectedComponent
import com.nestscout.a2ui.contract.protocol.A2uiCatalogIds
import com.nestscout.a2ui.contract.protocol.A2uiComponentNode
import com.nestscout.a2ui.contract.protocol.A2uiWireEvent
import com.nestscout.a2ui.contract.protocol.UiErrorCode
import com.nestscout.a2ui.contract.protocol.UiStreamRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SearchControllerTest {

    private val assetLoader = ReplayAssetLoader.fromClasspath()

    private fun createController(
        scope: TestScope,
        liveDataSource: A2uiStreamDataSource = A2uiStreamDataSource { flowOf() },
        offlineFactory: (ReplayScenario?) -> A2uiStreamDataSource = { forced ->
            OfflineReplayDataSource(
                assetLoader = assetLoader,
                payloadSanitizer = PayloadSanitizer(),
                forcedScenario = forced,
                dispatcher = Dispatchers.Unconfined,
            )
        },
        liveReporter: UiErrorReporter = UiErrorReporter(OfflineUiErrorTransport()),
        offlineReporter: UiErrorReporter = UiErrorReporter(OfflineUiErrorTransport()),
    ): SearchController = SearchController(
        scope = scope.backgroundScope,
        liveDataSource = liveDataSource,
        offlineDataSourceFactory = offlineFactory,
        liveErrorReporter = liveReporter,
        offlineErrorReporter = offlineReporter,
    )

    @Test
    fun submitSearch_inOfflineReplay_hydratesV2SurfaceAndTracksFrames() = runTest(UnconfinedTestDispatcher()) {
        val controller = createController(this)

        controller.submitSearch("Bilocale luminoso Milano")
        advanceUntilIdle()

        val state = controller.uiState.value
        val surface = assertNotNull(state.activeSurface)
        assertEquals(A2uiCatalogIds.NESTSCOUT_V2_CATALOG_ID, state.activeSurfaceCatalogId)
        assertEquals("replay-search-v2", surface.id)
        assertEquals(4, state.inspector.framesReceived)
        assertEquals(0, state.inspector.rejectedComponentsCount)
        assertTrue(state.inspector.logs.isNotEmpty())
    }

    @Test
    fun developerMode_disablingClosesInspector_andDemoStepDowngradesCatalog() = runTest(UnconfinedTestDispatcher()) {
        val controller = createController(this)
        assertFalse(controller.uiState.value.isDeveloperModeEnabled)

        controller.setDeveloperModeEnabled(true)
        controller.setInspectorOpen(true)
        assertTrue(controller.uiState.value.isDeveloperModeEnabled)
        assertTrue(controller.uiState.value.isInspectorOpen)

        controller.runDemoStep(InspectorDemoStep.CATALOG_DOWNGRADE)
        advanceUntilIdle()
        assertEquals(CatalogMode.V1_ONLY, controller.uiState.value.inspector.catalogMode)

        controller.setDeveloperModeEnabled(false)
        assertFalse(controller.uiState.value.isDeveloperModeEnabled)
        assertFalse(controller.uiState.value.isInspectorOpen)
    }

    @Test
    fun darkThemeOverride_isStoredInUiState() = runTest(UnconfinedTestDispatcher()) {
        val controller = createController(this)
        assertEquals(null, controller.uiState.value.darkThemeOverride)

        controller.setDarkThemeOverride(true)
        assertEquals(true, controller.uiState.value.darkThemeOverride)

        controller.setDarkThemeOverride(null)
        assertEquals(null, controller.uiState.value.darkThemeOverride)
    }

    @Test
    fun setCatalogModeV1Only_downgradesSurfaceToV1Catalog() = runTest(UnconfinedTestDispatcher()) {
        val controller = createController(this)

        controller.submitSearch("Bilocale luminoso Milano")
        advanceUntilIdle()
        assertEquals(
            A2uiCatalogIds.NESTSCOUT_V2_CATALOG_ID,
            controller.uiState.value.activeSurfaceCatalogId,
        )

        controller.setCatalogMode(CatalogMode.V1_ONLY)
        advanceUntilIdle()

        assertNotNull(controller.uiState.value.activeSurface)
        assertEquals(CatalogMode.V1_ONLY, controller.uiState.value.inspector.catalogMode)
        assertEquals(A2uiCatalogIds.NESTSCOUT_V1_CATALOG_ID, controller.uiState.value.activeSurfaceCatalogId)
    }

    @Test
    fun setStreamModeLiveSse_switchesToLiveDataSource() = runTest(UnconfinedTestDispatcher()) {
        var liveRequests = 0
        val liveSource = A2uiStreamDataSource { request ->
            liveRequests += 1
            flowOf(
                A2uiStreamEmission.WireFrame(
                    sequenceNumber = 1,
                    event = A2uiWireEvent.CreateSurface(
                        surfaceId = "live-surface-${request.sessionId}",
                        catalogId = A2uiCatalogIds.BASIC_M3_CATALOG_ID,
                    ),
                ),
                A2uiStreamEmission.WireFrame(
                    sequenceNumber = 2,
                    event = A2uiWireEvent.UpdateComponents(
                        surfaceId = "live-surface-${request.sessionId}",
                        components = listOf(
                            A2uiComponentNode(
                                id = "root",
                                component = mapOf(
                                    "Column" to buildJsonObject {
                                        put("children", buildJsonArray { add(JsonPrimitive("banner")) })
                                    },
                                ),
                            ),
                            A2uiComponentNode(
                                id = "banner",
                                component = mapOf(
                                    "Text" to buildJsonObject {
                                        put("text", JsonPrimitive("Risposta live SSE"))
                                    },
                                ),
                            ),
                        ),
                    ),
                ),
            )
        }
        val controller = createController(this, liveDataSource = liveSource)

        controller.setStreamMode(StreamSourceMode.LIVE_SSE)
        advanceUntilIdle()

        assertEquals(1, liveRequests)
        assertEquals(StreamSourceMode.LIVE_SSE, controller.uiState.value.inspector.streamMode)
        assertEquals(
            "live-surface-${SearchUiState.DEFAULT_SESSION_ID}",
            controller.uiState.value.activeSurface?.id,
        )
    }

    @Test
    fun rejectedComponentInStream_triggersSelfCorrectionAndLogsExchange() = runTest(UnconfinedTestDispatcher()) {
        val rejectingSource = A2uiStreamDataSource { _: UiStreamRequest ->
            flowOf(
                A2uiStreamEmission.WireFrame(
                    sequenceNumber = 1,
                    event = A2uiWireEvent.CreateSurface(
                        surfaceId = "self-heal-surface",
                        catalogId = A2uiCatalogIds.NESTSCOUT_V2_CATALOG_ID,
                    ),
                ),
                A2uiStreamEmission.WireFrame(
                    sequenceNumber = 2,
                    event = A2uiWireEvent.UpdateComponents(
                        surfaceId = "self-heal-surface",
                        components = listOf(
                            A2uiComponentNode(
                                id = "root",
                                component = mapOf(
                                    "Column" to buildJsonObject {
                                        put("children", buildJsonArray { add(JsonPrimitive("card-apt-01")) })
                                    },
                                ),
                            ),
                        ),
                    ),
                    rejectedComponents = listOf(
                        RejectedComponent(
                            componentId = "card-apt-01",
                            componentType = A2uiCatalogIds.V2.PROPERTY_CARD,
                            errorCode = UiErrorCode.UNSAFE_URL_BLOCKED,
                            reason = "Host immagine non consentito",
                        ),
                    ),
                ),
            )
        }
        val controller = createController(
            scope = this,
            offlineFactory = { rejectingSource },
        )

        controller.submitSearch("Test self correction")
        advanceUntilIdle()

        val inspector = controller.uiState.value.inspector
        assertEquals(1, inspector.rejectedComponentsCount)
        assertEquals(1, inspector.errorExchanges.size)
        assertTrue(inspector.logs.any { it.level == InspectorLogLevel.SELF_CORRECTION })
    }

    @Test
    fun malformedAttackPreset_isolatesBlankIdsAndMaliciousNodesWithoutCrashing() = runTest(UnconfinedTestDispatcher()) {
        val controller = createController(this)

        controller.applyQuickPreset(SearchQuickPreset.ATTACK)
        advanceUntilIdle()

        val state = controller.uiState.value
        assertEquals("replay-attack-v2", state.activeSurface?.id)
        assertTrue(state.inspector.rejectedComponentsCount >= 5)
        assertTrue(state.inspector.rawFrames.isNotEmpty())
        assertTrue(state.inspector.logs.any { it.level == InspectorLogLevel.WARNING })
        assertTrue(state.inspector.logs.any { it.level == InspectorLogLevel.ERROR })
    }

    @Test
    fun setReplayDelayMillis_updatesInspectorState() = runTest(UnconfinedTestDispatcher()) {
        val controller = createController(this)
        controller.setReplayDelayMillis(250L)
        assertEquals(250L, controller.uiState.value.inspector.replayDelayMillis)
    }
}
