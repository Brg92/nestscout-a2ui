package com.nestscout.a2ui.android.feature.search

import androidx.a2ui.model.processor.A2uiSurfaceModel
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nestscout.a2ui.android.core.catalog.components.common.CatalogRecompositionTracker
import com.nestscout.a2ui.android.core.catalog.registry.CatalogMode
import com.nestscout.a2ui.android.core.catalog.registry.NestScoutA2uiSurfaceHost
import com.nestscout.a2ui.android.core.catalog.theme.NestScoutThemeTokens
import com.nestscout.a2ui.android.core.network.ReplayScenario

@Composable
fun SearchRoute(
    viewModel: SearchViewModel,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val recompositionCount by viewModel.recompositionCount.collectAsStateWithLifecycle()

    SearchScreen(
        uiState = uiState,
        recompositionCount = recompositionCount,
        onQueryChanged = viewModel::onQueryChanged,
        onSubmitSearch = { viewModel.submitSearch() },
        onApplyPreset = viewModel::applyQuickPreset,
        onOpenInspector = { viewModel.setInspectorOpen(true) },
        onCloseInspector = { viewModel.setInspectorOpen(false) },
        onCatalogModeSelected = viewModel::setCatalogMode,
        onStreamModeSelected = viewModel::setStreamMode,
        onReplayScenarioSelected = viewModel::selectReplayScenario,
        onClearInspectorLogs = viewModel::clearInspectorLogs,
        onSurfaceRecomposition = viewModel::recordSurfaceRecomposition,
        recompositionTracker = viewModel.recompositionTracker,
        onReplayDelaySelected = viewModel::setReplayDelayMillis,
        onLiveBaseUrlApplied = viewModel::setLiveBaseUrl,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    uiState: SearchUiState,
    recompositionCount: Int,
    onQueryChanged: (String) -> Unit,
    onSubmitSearch: () -> Unit,
    onApplyPreset: (SearchQuickPreset) -> Unit,
    onOpenInspector: () -> Unit,
    onCloseInspector: () -> Unit,
    onCatalogModeSelected: (CatalogMode) -> Unit,
    onStreamModeSelected: (StreamSourceMode) -> Unit,
    onReplayScenarioSelected: (ReplayScenario?) -> Unit,
    onClearInspectorLogs: () -> Unit,
    onSurfaceRecomposition: () -> Unit,
    modifier: Modifier = Modifier,
    recompositionTracker: CatalogRecompositionTracker? = null,
    onReplayDelaySelected: (Long) -> Unit = {},
    onLiveBaseUrlApplied: (String) -> Unit = {},
) {
    val spacing = NestScoutThemeTokens.spacing

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "NestScout A2UI",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "${uiState.inspector.streamMode.label} • ${uiState.inspector.catalogMode.name}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    TextButton(
                        onClick = onOpenInspector,
                        modifier = Modifier.testTag("open-inspector-button"),
                    ) {
                        Text("Inspector ($recompositionCount)")
                    }
                },
            )
        },
        modifier = modifier.fillMaxSize(),
    ) { innerPadding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = spacing.md, vertical = spacing.xs),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedTextField(
                    value = uiState.queryInput,
                    onValueChange = onQueryChanged,
                    label = { Text("Cerca immobile o azione") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("search-query-input"),
                )
                Button(
                    onClick = onSubmitSearch,
                    modifier = Modifier.testTag("search-submit-button"),
                ) {
                    Text("Cerca")
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            ) {
                SearchQuickPreset.entries.forEach { preset ->
                    AssistChip(
                        onClick = { onApplyPreset(preset) },
                        label = { Text(preset.label) },
                        modifier = Modifier.testTag("preset-${preset.name}"),
                    )
                }
            }

            if (uiState.isStreaming) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search-streaming-indicator"),
                )
            }

            uiState.noticeMessage?.let { notice ->
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search-notice-banner"),
                ) {
                    Text(
                        text = notice,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(spacing.sm),
                    )
                }
            }

            uiState.errorMessage?.let { error ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search-error-banner"),
                ) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(spacing.sm),
                    )
                }
            }

            SearchSurfaceSection(
                activeSurface = uiState.activeSurface,
                recompositionTracker = recompositionTracker,
                onSurfaceRecomposition = onSurfaceRecomposition,
                onRunDefaultSearch = onSubmitSearch,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
        }
    }

    if (uiState.isInspectorOpen) {
        ModalBottomSheet(
            onDismissRequest = onCloseInspector,
        ) {
            A2uiInspectorPanel(
                inspector = uiState.inspector,
                recompositionCount = recompositionCount,
                onCatalogModeSelected = onCatalogModeSelected,
                onStreamModeSelected = onStreamModeSelected,
                onReplayScenarioSelected = onReplayScenarioSelected,
                onClearLogs = onClearInspectorLogs,
                onClose = onCloseInspector,
                onReplayDelaySelected = onReplayDelaySelected,
                onLiveBaseUrlApplied = onLiveBaseUrlApplied,
            )
        }
    }
}

@Composable
private fun SearchSurfaceSection(
    activeSurface: A2uiSurfaceModel?,
    recompositionTracker: CatalogRecompositionTracker?,
    onSurfaceRecomposition: () -> Unit,
    onRunDefaultSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = NestScoutThemeTokens.spacing

    if (activeSurface == null) {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
            ),
            modifier = modifier.testTag("search-empty-state"),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
                modifier = Modifier.padding(spacing.md),
            ) {
                Text(
                    text = "Esplora immobili certificati con A2UI",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Avvia una ricerca o usa uno dei preset rapidi (Appartamenti, Confronta, Filtra, Visita). " +
                        "Puoi aprire l'A2UI Inspector in alto per cambiare catalogo v1/v2 o sorgente Live/Offline.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = onRunDefaultSearch,
                    modifier = Modifier.testTag("empty-state-start-button"),
                ) {
                    Text("Avvia demo Offline Replay")
                }
            }
        }
    } else {
        Column(
            modifier = modifier
                .verticalScroll(rememberScrollState())
                .padding(bottom = spacing.md)
                .testTag("search-surface-container"),
        ) {
            NestScoutA2uiSurfaceHost(
                surfaceModel = activeSurface,
                recompositionTracker = recompositionTracker,
                onRecomposition = onSurfaceRecomposition,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
