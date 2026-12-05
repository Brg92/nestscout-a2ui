package com.nestscout.a2ui.android.feature.search

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nestscout.a2ui.android.core.catalog.registry.CatalogMode
import com.nestscout.a2ui.android.core.catalog.theme.NestScoutThemeTokens
import com.nestscout.a2ui.android.core.network.ReplayScenario

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun A2uiInspectorPanel(
    inspector: InspectorState,
    recompositionCount: Int,
    onCatalogModeSelected: (CatalogMode) -> Unit,
    onStreamModeSelected: (StreamSourceMode) -> Unit,
    onReplayScenarioSelected: (ReplayScenario?) -> Unit,
    onClearLogs: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = NestScoutThemeTokens.spacing

    Column(
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.md, vertical = spacing.sm)
            .testTag("a2ui-inspector-panel"),
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                Text(
                    text = "A2UI Inspector",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Capability negotiation, sorgente stream & telemetria",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(
                onClick = onClose,
                modifier = Modifier.testTag("inspector-close-button"),
            ) {
                Text("Chiudi")
            }
        }

        HorizontalDivider()

        Text(
            text = "Catalogo supportato",
            style = MaterialTheme.typography.labelLarge,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            verticalArrangement = Arrangement.spacedBy(spacing.xxs),
        ) {
            FilterChip(
                selected = inspector.catalogMode == CatalogMode.V1_AND_V2,
                onClick = { onCatalogModeSelected(CatalogMode.V1_AND_V2) },
                label = { Text("v1 + v2") },
                modifier = Modifier.testTag("inspector-catalog-v2"),
            )
            FilterChip(
                selected = inspector.catalogMode == CatalogMode.V1_ONLY,
                onClick = { onCatalogModeSelected(CatalogMode.V1_ONLY) },
                label = { Text("v1 only") },
                modifier = Modifier.testTag("inspector-catalog-v1"),
            )
            FilterChip(
                selected = inspector.catalogMode == CatalogMode.BASIC_ONLY,
                onClick = { onCatalogModeSelected(CatalogMode.BASIC_ONLY) },
                label = { Text("Basic M3") },
                modifier = Modifier.testTag("inspector-catalog-basic"),
            )
        }

        Text(
            text = "Sorgente dati",
            style = MaterialTheme.typography.labelLarge,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
            FilterChip(
                selected = inspector.streamMode == StreamSourceMode.OFFLINE_REPLAY,
                onClick = { onStreamModeSelected(StreamSourceMode.OFFLINE_REPLAY) },
                label = { Text("Offline Replay") },
                modifier = Modifier.testTag("inspector-source-offline"),
            )
            FilterChip(
                selected = inspector.streamMode == StreamSourceMode.LIVE_SSE,
                onClick = { onStreamModeSelected(StreamSourceMode.LIVE_SSE) },
                label = { Text("Live SSE") },
                modifier = Modifier.testTag("inspector-source-live"),
            )
        }

        if (inspector.streamMode == StreamSourceMode.OFFLINE_REPLAY) {
            Text(
                text = "Fixture JSONL",
                style = MaterialTheme.typography.labelLarge,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                FilterChip(
                    selected = inspector.selectedReplayScenario == null,
                    onClick = { onReplayScenarioSelected(null) },
                    label = { Text("Auto") },
                    modifier = Modifier.testTag("inspector-fixture-auto"),
                )
                ReplayScenario.entries.forEach { scenario ->
                    FilterChip(
                        selected = inspector.selectedReplayScenario == scenario,
                        onClick = { onReplayScenarioSelected(scenario) },
                        label = { Text(scenario.name.lowercase().replace('_', ' ')) },
                        modifier = Modifier.testTag("inspector-fixture-${scenario.name}"),
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            modifier = Modifier.fillMaxWidth(),
        ) {
            MetricTile(
                label = "Frame",
                value = inspector.framesReceived.toString(),
                modifier = Modifier.weight(1f).testTag("inspector-frames-count"),
            )
            MetricTile(
                label = "Ricomposizioni",
                value = recompositionCount.toString(),
                modifier = Modifier.weight(1f).testTag("inspector-recomposition-count"),
            )
            MetricTile(
                label = "Nodi isolati",
                value = inspector.rejectedComponentsCount.toString(),
                modifier = Modifier.weight(1f).testTag("inspector-rejected-count"),
            )
        }

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "Log validazione & self-correction (${inspector.logs.size})",
                style = MaterialTheme.typography.labelLarge,
            )
            TextButton(
                onClick = onClearLogs,
                modifier = Modifier.testTag("inspector-clear-logs"),
            ) {
                Text("Pulisci")
            }
        }

        if (inspector.logs.isEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Nessun evento registrato. Avvia una ricerca per ispezionare il flusso A2UI.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(spacing.sm),
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 220.dp)
                    .testTag("inspector-log-list"),
            ) {
                items(inspector.logs, key = { it.id }) { entry ->
                    InspectorLogRow(entry = entry)
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val spacing = NestScoutThemeTokens.spacing
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
        modifier = modifier,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = spacing.xs, horizontal = spacing.xs),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun InspectorLogRow(entry: InspectorLogEntry) {
    val spacing = NestScoutThemeTokens.spacing
    val (containerColor, contentColor) = when (entry.level) {
        InspectorLogLevel.INFO -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
        InspectorLogLevel.WARNING -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        InspectorLogLevel.SELF_CORRECTION -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        InspectorLogLevel.ERROR -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }

    Surface(
        color = containerColor,
        shape = MaterialTheme.shapes.extraSmall,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = spacing.xs, vertical = spacing.xxs)) {
            Text(
                text = "[${entry.level.name}] ${entry.source}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
            )
            Text(
                text = entry.message,
                style = MaterialTheme.typography.bodySmall,
                color = contentColor,
            )
        }
    }
}
