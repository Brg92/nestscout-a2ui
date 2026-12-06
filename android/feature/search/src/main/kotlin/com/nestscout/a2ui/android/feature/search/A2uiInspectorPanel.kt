package com.nestscout.a2ui.android.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nestscout.a2ui.android.core.catalog.registry.CatalogMode
import com.nestscout.a2ui.android.core.catalog.theme.NestScoutThemeTokens
import com.nestscout.a2ui.android.core.network.ReplayScenario

private enum class InspectorDetailTab(val label: String) {
    LOGS("Log"),
    RAW_FRAMES("Frame grezzi"),
    DATA_MODEL("Data Model"),
    CAPABILITIES("Capabilities"),
}

private val REPLAY_SPEED_OPTIONS_MS = listOf(0L, 250L, 700L)

@Composable
private fun devChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = MaterialTheme.colorScheme.tertiary,
    selectedLabelColor = MaterialTheme.colorScheme.onTertiary,
)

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
    onReplayDelaySelected: (Long) -> Unit = {},
    onLiveBaseUrlApplied: (String) -> Unit = {},
    onDemoStepSelected: (InspectorDemoStep) -> Unit = {},
    onDisableDeveloperMode: (() -> Unit)? = null,
) {
    val spacing = NestScoutThemeTokens.spacing
    var activeTab by remember { mutableStateOf(InspectorDetailTab.LOGS) }
    var urlDraft by remember(inspector.liveBaseUrl) { mutableStateOf(inspector.liveBaseUrl) }

    Column(
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.md, vertical = spacing.sm)
            .testTag("a2ui-inspector-panel"),
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.tertiaryContainer),
                ) {
                    Text(text = devModeEmoji, style = MaterialTheme.typography.titleLarge)
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Inspector A2UI",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.testTag("inspector-status-pill"),
                    ) {
                        Text(
                            text = "● ${inspector.streamMode.label} · ${inspector.catalogMode.name}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = spacing.xs, vertical = 2.dp),
                        )
                    }
                }
            }
            TextButton(
                onClick = onClose,
                modifier = Modifier.testTag("inspector-close-button"),
            ) {
                Text("Chiudi")
            }
        }

        Text(
            text = "Debug, test e demo del rendering A2UI: capability negotiation, frame grezzi, data model e telemetria.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        HorizontalDivider()

        Text(
            text = "🎬 Modalità demo",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.tertiary,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            InspectorDemoStep.entries.forEach { step ->
                FilledTonalButton(
                    onClick = { onDemoStepSelected(step) },
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    ),
                    modifier = Modifier.testTag("inspector-demo-${step.name}"),
                ) {
                    Text("${step.emoji} ${step.label}")
                }
            }
        }

        HorizontalDivider()

        Text(
            text = "Catalogo supportato",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.tertiary,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            verticalArrangement = Arrangement.spacedBy(spacing.xxs),
        ) {
            FilterChip(
                selected = inspector.catalogMode == CatalogMode.V1_AND_V2,
                onClick = { onCatalogModeSelected(CatalogMode.V1_AND_V2) },
                label = { Text("v1 + v2") },
                colors = devChipColors(),
                modifier = Modifier.testTag("inspector-catalog-v2"),
            )
            FilterChip(
                selected = inspector.catalogMode == CatalogMode.V1_ONLY,
                onClick = { onCatalogModeSelected(CatalogMode.V1_ONLY) },
                label = { Text("v1 only") },
                colors = devChipColors(),
                modifier = Modifier.testTag("inspector-catalog-v1"),
            )
            FilterChip(
                selected = inspector.catalogMode == CatalogMode.BASIC_ONLY,
                onClick = { onCatalogModeSelected(CatalogMode.BASIC_ONLY) },
                label = { Text("Basic M3") },
                colors = devChipColors(),
                modifier = Modifier.testTag("inspector-catalog-basic"),
            )
        }

        Text(
            text = "Sorgente dati",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.tertiary,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
            FilterChip(
                selected = inspector.streamMode == StreamSourceMode.OFFLINE_REPLAY,
                onClick = { onStreamModeSelected(StreamSourceMode.OFFLINE_REPLAY) },
                label = { Text("Offline Replay") },
                colors = devChipColors(),
                modifier = Modifier.testTag("inspector-source-offline"),
            )
            FilterChip(
                selected = inspector.streamMode == StreamSourceMode.LIVE_SSE,
                onClick = { onStreamModeSelected(StreamSourceMode.LIVE_SSE) },
                label = { Text("Live SSE") },
                colors = devChipColors(),
                modifier = Modifier.testTag("inspector-source-live"),
            )
        }

        if (inspector.streamMode == StreamSourceMode.OFFLINE_REPLAY) {
            Text(
                text = "Fixture JSONL",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.tertiary,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                FilterChip(
                    selected = inspector.selectedReplayScenario == null,
                    onClick = { onReplayScenarioSelected(null) },
                    label = { Text("Auto") },
                    colors = devChipColors(),
                    modifier = Modifier.testTag("inspector-fixture-auto"),
                )
                ReplayScenario.entries.forEach { scenario ->
                    FilterChip(
                        selected = inspector.selectedReplayScenario == scenario,
                        onClick = { onReplayScenarioSelected(scenario) },
                        label = { Text(scenario.name.lowercase().replace('_', ' ')) },
                        colors = devChipColors(),
                        modifier = Modifier.testTag("inspector-fixture-${scenario.name}"),
                    )
                }
            }

            Text(
                text = "Velocità replay (skeleton -> hydrate)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.tertiary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                REPLAY_SPEED_OPTIONS_MS.forEach { delayMs ->
                    FilterChip(
                        selected = inspector.replayDelayMillis == delayMs,
                        onClick = { onReplayDelaySelected(delayMs) },
                        label = { Text(if (delayMs == 0L) "Istantaneo" else "${delayMs}ms") },
                        colors = devChipColors(),
                        modifier = Modifier.testTag("inspector-speed-$delayMs"),
                    )
                }
            }
        } else {
            Text(
                text = "Server Live URL",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.tertiary,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedTextField(
                    value = urlDraft,
                    onValueChange = { urlDraft = it },
                    singleLine = true,
                    label = { Text("Base URL") },
                    modifier = Modifier.weight(1f).testTag("inspector-live-url-input"),
                )
                Button(
                    onClick = { onLiveBaseUrlApplied(urlDraft) },
                    modifier = Modifier.testTag("inspector-live-url-apply"),
                ) {
                    Text("Applica")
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
                label = "Render host",
                value = recompositionCount.toString(),
                modifier = Modifier.weight(1f).testTag("inspector-recomposition-count"),
            )
            MetricTile(
                label = "Nodi isolati",
                value = inspector.rejectedComponentsCount.toString(),
                modifier = Modifier.weight(1f).testTag("inspector-rejected-count"),
            )
        }

        if (inspector.componentRecompositions.isNotEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth().testTag("inspector-component-recompositions"),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                    modifier = Modifier.padding(spacing.sm),
                ) {
                    Text(
                        text = "Ricomposizioni per componente",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    inspector.componentRecompositions.forEach { (componentKey, count) ->
                        Text(
                            text = "• $componentKey: $count",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            InspectorDetailTab.entries.forEach { tab ->
                FilterChip(
                    selected = activeTab == tab,
                    onClick = { activeTab = tab },
                    label = {
                        val suffix = when (tab) {
                            InspectorDetailTab.LOGS -> " (${inspector.logs.size})"
                            InspectorDetailTab.RAW_FRAMES -> " (${inspector.rawFrames.size})"
                            else -> ""
                        }
                        Text("${tab.label}$suffix")
                    },
                    colors = devChipColors(),
                    modifier = Modifier.testTag("inspector-tab-${tab.name}"),
                )
            }
        }

        when (activeTab) {
            InspectorDetailTab.LOGS -> {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Log validazione & self-correction",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                    TextButton(
                        onClick = onClearLogs,
                        modifier = Modifier.testTag("inspector-clear-logs"),
                    ) {
                        Text("Pulisci")
                    }
                }
                if (inspector.logs.isEmpty()) {
                    EmptyInspectorCard("Nessun evento registrato. Avvia una ricerca per ispezionare il flusso A2UI.")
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

            InspectorDetailTab.RAW_FRAMES -> {
                if (inspector.rawFrames.isEmpty()) {
                    EmptyInspectorCard("Nessun frame ricevuto nello stream corrente.")
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 240.dp)
                            .testTag("inspector-raw-frames-list"),
                    ) {
                        items(inspector.rawFrames, key = { it.sequenceNumber }) { frame ->
                            InspectorRawFrameCard(frame = frame)
                        }
                    }
                }
            }

            InspectorDetailTab.DATA_MODEL -> {
                MonospaceCodeCard(
                    title = "Data Model attivo (JSON)",
                    content = inspector.liveDataModelJson,
                    testTag = "inspector-data-model-json",
                )
            }

            InspectorDetailTab.CAPABILITIES -> {
                MonospaceCodeCard(
                    title = "ClientCapabilities negoziate",
                    content = inspector.serializedCapabilitiesJson,
                    testTag = "inspector-capabilities-json",
                )
            }
        }

        if (onDisableDeveloperMode != null) {
            HorizontalDivider()
            OutlinedButton(
                onClick = onDisableDeveloperMode,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("inspector-disable-developer-mode"),
            ) {
                Text("Disattiva modalità sviluppatore")
            }
        }
    }
}

@Composable
private fun EmptyInspectorCard(message: String) {
    val spacing = NestScoutThemeTokens.spacing
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(spacing.sm),
        )
    }
}

@Composable
private fun MonospaceCodeCard(
    title: String,
    content: String,
    testTag: String,
) {
    val spacing = NestScoutThemeTokens.spacing
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth().testTag(testTag),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(spacing.xxs),
            modifier = Modifier.padding(spacing.sm),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = content,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
            )
        }
    }
}

@Composable
private fun InspectorRawFrameCard(frame: InspectorFrameRecord) {
    val spacing = NestScoutThemeTokens.spacing
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(spacing.xxs),
            modifier = Modifier.padding(spacing.xs),
        ) {
            Text(
                text = "#${frame.sequenceNumber} ${frame.eventType} — ${frame.sanitizedSummary}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
            )
            if (frame.strippedNodes.isNotEmpty()) {
                Text(
                    text = "Rimossi: ${frame.strippedNodes.joinToString(", ")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Text(
                text = frame.rawJson.take(400),
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
            )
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
            containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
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
