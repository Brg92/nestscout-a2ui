package com.nestscout.a2ui.android.feature.search

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.nestscout.a2ui.android.core.catalog.registry.CatalogMode
import com.nestscout.a2ui.android.core.catalog.theme.NestScoutTheme
import com.nestscout.a2ui.android.core.network.ReplayScenario

@Preview(showBackground = true, name = "SearchScreen Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "SearchScreen Dark")
@Composable
private fun SearchScreenPreview() {
    NestScoutTheme {
        SearchScreen(
            uiState = SearchUiState(
                noticeMessage = "Componente degradato automaticamente a catalogo v1 (offline replay).",
                inspector = InspectorState(
                    catalogMode = CatalogMode.V1_AND_V2,
                    streamMode = StreamSourceMode.OFFLINE_REPLAY,
                    recompositionCount = 1,
                ),
            ),
            recompositionCount = 1,
            onQueryChanged = {},
            onSubmitSearch = {},
            onApplyPreset = {},
            onOpenInspector = {},
            onCloseInspector = {},
            onCatalogModeSelected = {},
            onStreamModeSelected = {},
            onReplayScenarioSelected = {},
            onClearInspectorLogs = {},
            onSurfaceRecomposition = {},
        )
    }
}

@Preview(showBackground = true, name = "A2uiInspectorPanel Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "A2uiInspectorPanel Dark")
@Composable
private fun A2uiInspectorPanelPreview() {
    NestScoutTheme {
        A2uiInspectorPanel(
            inspector = InspectorState(
                catalogMode = CatalogMode.V1_AND_V2,
                streamMode = StreamSourceMode.OFFLINE_REPLAY,
                selectedReplayScenario = ReplayScenario.SEARCH_V2_PROGRESSIVE,
                recompositionCount = 3,
                framesReceived = 5,
                rejectedComponentsCount = 1,
                logs = listOf(
                    InspectorLogEntry(
                        id = 1L,
                        level = InspectorLogLevel.INFO,
                        source = "Stream",
                        message = "Loaded offline replay scenario SEARCH_V2_PROGRESSIVE.",
                    ),
                    InspectorLogEntry(
                        id = 2L,
                        level = InspectorLogLevel.WARNING,
                        source = "Capability",
                        message = "Component degraded to v1.",
                    ),
                ),
            ),
            recompositionCount = 3,
            onCatalogModeSelected = {},
            onStreamModeSelected = {},
            onReplayScenarioSelected = {},
            onClearLogs = {},
            onClose = {},
        )
    }
}
