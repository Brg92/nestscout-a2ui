package com.nestscout.a2ui.android.feature.search

import android.app.Application
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.test.core.app.ApplicationProvider
import com.nestscout.a2ui.android.core.catalog.theme.NestScoutTheme
import com.nestscout.a2ui.android.core.network.A2uiStreamDataSource
import com.nestscout.a2ui.android.core.network.OfflineReplayDataSource
import com.nestscout.a2ui.android.core.network.OfflineUiErrorTransport
import com.nestscout.a2ui.android.core.network.ReplayAssetLoader
import com.nestscout.a2ui.android.core.network.UiErrorReporter
import com.nestscout.a2ui.android.core.security.PayloadSanitizer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class SearchScreenUiTest {

    @Test
    fun searchScreen_runsOfflineReplay_andTogglesV1ViaInspector() = runComposeUiTest {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val app = ApplicationProvider.getApplicationContext<Application>()
        val assetLoader = ReplayAssetLoader.fromAndroidAssets(app.assets)
        val controller = SearchController(
            scope = scope,
            liveDataSource = A2uiStreamDataSource { flowOf() },
            offlineDataSourceFactory = { forced ->
                OfflineReplayDataSource(
                    assetLoader = assetLoader,
                    payloadSanitizer = PayloadSanitizer(),
                    forcedScenario = forced,
                    dispatcher = Dispatchers.Unconfined,
                )
            },
            liveErrorReporter = UiErrorReporter(OfflineUiErrorTransport()),
            offlineErrorReporter = UiErrorReporter(OfflineUiErrorTransport()),
        )

        try {
            setContent {
                val uiState by controller.uiState.collectAsState()
                val recompositions by controller.recompositionCount.collectAsState()
                NestScoutTheme(animatedSkeletons = false) {
                    SearchScreen(
                        uiState = uiState,
                        recompositionCount = recompositions,
                        onQueryChanged = controller::onQueryChanged,
                        onSubmitSearch = { controller.submitSearch() },
                        onApplyPreset = controller::applyQuickPreset,
                        onOpenInspector = { controller.setInspectorOpen(true) },
                        onCloseInspector = { controller.setInspectorOpen(false) },
                        onCatalogModeSelected = controller::setCatalogMode,
                        onStreamModeSelected = controller::setStreamMode,
                        onReplayScenarioSelected = controller::selectReplayScenario,
                        onClearInspectorLogs = controller::clearInspectorLogs,
                        onSurfaceRecomposition = controller::recordSurfaceRecomposition,
                        onDeveloperModeChanged = controller::setDeveloperModeEnabled,
                        onDarkThemeOverrideChanged = controller::setDarkThemeOverride,
                        onDemoStepSelected = controller::runDemoStep,
                    )
                }
            }

            onNodeWithTag("search-empty-state").performScrollTo().assertIsDisplayed()
            onNodeWithTag("search-submit-button").performScrollTo().performClick()
            waitUntil(timeoutMillis = 5_000) {
                !controller.uiState.value.isStreaming && controller.uiState.value.activeSurface != null
            }
            waitForIdle()

            assertNull(controller.uiState.value.errorMessage)
            onAllNodesWithText("Bilocale luminoso con terrazzo piantumato")
                .onLast()
                .performScrollTo()
                .assertIsDisplayed()
            assertTrue(controller.recompositionCount.value >= 1)

            // Inspector is a developer tool: hidden until developer mode is enabled from Profilo.
            onNodeWithTag("open-inspector-button").assertDoesNotExist()
            onNodeWithTag("nav-tab-PROFILE").performClick()
            waitForIdle()
            onNodeWithTag("developer-mode-toggle").performScrollTo().performClick()
            waitForIdle()
            assertTrue(controller.uiState.value.isDeveloperModeEnabled)
            onNodeWithTag("nav-tab-SEARCH").performClick()
            waitForIdle()
            onNodeWithTag("developer-mode-ribbon").assertIsDisplayed()

            onNodeWithTag("open-inspector-button").performClick()
            waitForIdle()

            onNodeWithTag("a2ui-inspector-panel").assertIsDisplayed()
            onNodeWithTag("inspector-catalog-v1").performScrollTo().performClick()
            waitUntil(timeoutMillis = 5_000) {
                !controller.uiState.value.isStreaming
            }
            waitForIdle()

            onNodeWithTag("inspector-close-button").performClick()
            waitForIdle()

            onNodeWithTag("property-card-v1-apt-01")
                .performScrollTo()
                .assertIsDisplayed()
        } finally {
            scope.cancel()
        }
    }
}
