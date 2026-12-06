package com.nestscout.a2ui.android.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nestscout.a2ui.android.core.catalog.components.common.CatalogRecompositionTracker
import com.nestscout.a2ui.android.core.catalog.registry.CatalogMode
import com.nestscout.a2ui.android.core.network.ReplayScenario
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow

class SearchViewModel(
    controllerFactory: (CoroutineScope) -> SearchController,
) : ViewModel() {

    val controller: SearchController = controllerFactory(viewModelScope)
    val uiState: StateFlow<SearchUiState> = controller.uiState
    val recompositionCount: StateFlow<Int> = controller.recompositionCount
    val recompositionTracker: CatalogRecompositionTracker
        get() = controller.recompositionTracker

    fun onQueryChanged(query: String) = controller.onQueryChanged(query)
    fun submitSearch(query: String = uiState.value.queryInput) = controller.submitSearch(query)
    fun applyQuickPreset(preset: SearchQuickPreset) = controller.applyQuickPreset(preset)
    fun setCatalogMode(mode: CatalogMode) = controller.setCatalogMode(mode)
    fun setStreamMode(mode: StreamSourceMode) = controller.setStreamMode(mode)
    fun selectReplayScenario(scenario: ReplayScenario?) = controller.selectReplayScenario(scenario)
    fun setReplayDelayMillis(delayMillis: Long) = controller.setReplayDelayMillis(delayMillis)
    fun setLiveBaseUrl(baseUrl: String) = controller.setLiveBaseUrl(baseUrl)
    fun setInspectorOpen(open: Boolean) = controller.setInspectorOpen(open)
    fun clearInspectorLogs() = controller.clearInspectorLogs()
    fun recordSurfaceRecomposition() = controller.recordSurfaceRecomposition()
    fun setDeveloperModeEnabled(enabled: Boolean) = controller.setDeveloperModeEnabled(enabled)
    fun setDarkThemeOverride(darkTheme: Boolean?) = controller.setDarkThemeOverride(darkTheme)
    fun runDemoStep(step: InspectorDemoStep) = controller.runDemoStep(step)

    companion object {
        fun factory(
            controllerFactory: (CoroutineScope) -> SearchController,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                require(modelClass.isAssignableFrom(SearchViewModel::class.java)) {
                    "Unsupported ViewModel class: ${modelClass.name}"
                }
                return SearchViewModel(controllerFactory) as T
            }
        }
    }
}
