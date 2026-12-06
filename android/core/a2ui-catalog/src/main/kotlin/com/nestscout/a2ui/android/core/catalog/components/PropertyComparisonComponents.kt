package com.nestscout.a2ui.android.core.catalog.components

import androidx.a2ui.compose.runtime.A2uiComponentProperties
import androidx.a2ui.compose.runtime.A2uiComponentScope
import androidx.a2ui.compose.runtime.A2uiProperty
import androidx.a2ui.compose.ui.A2uiComponent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import com.nestscout.a2ui.android.core.catalog.components.common.AccentPill
import com.nestscout.a2ui.android.core.catalog.components.common.EmojiSectionLabel
import com.nestscout.a2ui.android.core.catalog.components.common.EnergyClassBadge
import com.nestscout.a2ui.android.core.catalog.components.common.NestScoutActionNames
import com.nestscout.a2ui.android.core.catalog.components.common.TrackCatalogRecomposition
import com.nestscout.a2ui.android.core.catalog.components.common.dispatchNestScoutAction
import com.nestscout.a2ui.android.core.catalog.components.common.playfulChipColors
import com.nestscout.a2ui.android.core.catalog.theme.NestScoutThemeTokens
import com.nestscout.a2ui.contract.catalog.ComparisonItemV1
import com.nestscout.a2ui.contract.catalog.ComparisonItemV2
import com.nestscout.a2ui.contract.domain.EnergyClass
import com.nestscout.a2ui.contract.protocol.A2uiCatalogIds

private data class ComparisonMetricRow(
    val key: String,
    val label: String,
    val values: List<String>,
) {
    val hasDifferences: Boolean
        get() = values.distinct().size > 1
}

@Composable
fun PropertyComparisonTableV1(
    items: List<ComparisonItemV1>,
    onRequestVisit: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    TrackCatalogRecomposition("ComparisonTableV1")
    val spacing = NestScoutThemeTokens.spacing
    val bounded = items.take(2)

    ElevatedCard(
        shape = MaterialTheme.shapes.large,
        modifier = modifier
            .fillMaxWidth()
            .testTag("comparison-table-v1"),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
            modifier = Modifier.padding(spacing.md),
        ) {
            EmojiSectionLabel(emoji = "⚖️", text = "Confronto appartamenti (v1)")
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                modifier = Modifier.fillMaxWidth(),
            ) {
                bounded.forEach { item ->
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            HorizontalDivider()

            val rows = listOf(
                ComparisonMetricRow("price", "Canone", bounded.map { "EUR ${it.priceEur}/mese" }),
                ComparisonMetricRow("sqm", "Superficie", bounded.map { "${it.sqm} mq" }),
                ComparisonMetricRow("rooms", "Locali", bounded.map { "${it.rooms}" }),
                ComparisonMetricRow("floor", "Piano", bounded.map { "${it.floor}" }),
                ComparisonMetricRow("condo", "Spese cond.", bounded.map { "EUR ${it.condoFeesEur}" }),
            )
            rows.forEach { row ->
                MetricRowView(row = row)
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                modifier = Modifier.fillMaxWidth(),
            ) {
                bounded.forEach { item ->
                    Button(
                        onClick = { onRequestVisit(item.propertyId) },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.weight(1f).testTag("comparison-v1-visit-${item.propertyId}"),
                    ) {
                        Text("📅 Visita")
                    }
                }
            }
        }
    }
}

@Composable
fun PropertyComparisonTableV2(
    items: List<ComparisonItemV2>,
    highlightBestValue: Boolean,
    showOnlyDiff: Boolean,
    winnerPropertyId: String?,
    onToggleShowOnlyDiff: (Boolean) -> Unit,
    onRequestVisit: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    TrackCatalogRecomposition("ComparisonTableV2")
    val spacing = NestScoutThemeTokens.spacing
    val bounded = items.take(3)

    val allRows = listOf(
        ComparisonMetricRow("price", "Canone", bounded.map { "EUR ${it.priceEur}/mese" }),
        ComparisonMetricRow("sqm", "Superficie", bounded.map { "${it.sqm} mq" }),
        ComparisonMetricRow("rooms", "Locali", bounded.map { "${it.rooms} locali" }),
        ComparisonMetricRow("floor", "Piano", bounded.map { "Piano ${it.floor}" }),
        ComparisonMetricRow("condo", "Spese cond.", bounded.map { "EUR ${it.condoFeesEur}" }),
        ComparisonMetricRow("energy", "Classe energ.", bounded.map { it.energyClass.name }),
        ComparisonMetricRow("transit", "Metro", bounded.map { "${it.transitMinutes} min" }),
    )
    val visibleRows = if (showOnlyDiff) allRows.filter { it.hasDifferences } else allRows

    ElevatedCard(
        shape = MaterialTheme.shapes.large,
        modifier = modifier
            .fillMaxWidth()
            .testTag("comparison-table-v2"),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
            modifier = Modifier.padding(spacing.md),
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                EmojiSectionLabel(emoji = "⚖️", text = "Confronto certificato")
                FilterChip(
                    selected = showOnlyDiff,
                    onClick = { onToggleShowOnlyDiff(!showOnlyDiff) },
                    label = { Text("Solo differenze") },
                    shape = CircleShape,
                    colors = playfulChipColors(
                        selectedContainer = MaterialTheme.colorScheme.tertiary,
                        selectedContent = MaterialTheme.colorScheme.onTertiary,
                    ),
                    modifier = Modifier.testTag("comparison-show-only-diff-toggle"),
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                modifier = Modifier.fillMaxWidth(),
            ) {
                bounded.forEach { item ->
                    Column(
                        verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                        modifier = Modifier.weight(1f),
                    ) {
                        if (highlightBestValue && winnerPropertyId == item.propertyId) {
                            AccentPill(
                                text = "Miglior valore",
                                emoji = "🏆",
                                containerColor = NestScoutThemeTokens.accents.sun,
                                contentColor = NestScoutThemeTokens.accents.onSun,
                                modifier = Modifier.testTag("winner-badge-${item.propertyId}"),
                            )
                        }
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        EnergyClassBadge(energyClass = item.energyClass)
                    }
                }
            }
            HorizontalDivider()

            visibleRows.forEach { row ->
                MetricRowView(row = row)
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                modifier = Modifier.fillMaxWidth(),
            ) {
                bounded.forEach { item ->
                    Button(
                        onClick = { onRequestVisit(item.propertyId) },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.weight(1f).testTag("comparison-v2-visit-${item.propertyId}"),
                    ) {
                        Text("📅 Visita")
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricRowView(row: ComparisonMetricRow) {
    val spacing = NestScoutThemeTokens.spacing
    Column(
        verticalArrangement = Arrangement.spacedBy(spacing.xxs),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("comparison-row-${row.key}")
            .clip(MaterialTheme.shapes.small)
            .background(
                if (row.hasDifferences) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                },
            )
            .padding(horizontal = spacing.sm, vertical = spacing.xs),
    ) {
        Text(
            text = row.label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            modifier = Modifier.fillMaxWidth(),
        ) {
            row.values.forEach { value ->
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

object PropertyComparisonTableV1A2uiComponent : A2uiComponent {
    private val itemsProp = A2uiProperty.anyList("items", required = true)

    override val name: String = A2uiCatalogIds.V1.PROPERTY_COMPARISON_TABLE
    override val description: String = "Side-by-side comparison table for up to 2 certified listings (v1)."
    override val properties: List<A2uiProperty<*>> = listOf(itemsProp)

    @Composable
    override fun A2uiComponentScope.isReady(properties: A2uiComponentProperties): Boolean =
        !properties[itemsProp].isNullOrEmpty()

    @Composable
    override fun A2uiComponentScope.Content(
        properties: A2uiComponentProperties,
        modifier: Modifier,
    ) {
        val parsedItems = properties[itemsProp].orEmpty().mapNotNull(::parseComparisonItemV1)
        PropertyComparisonTableV1(
            items = parsedItems,
            onRequestVisit = { propId ->
                dispatchNestScoutAction(
                    actionName = NestScoutActionNames.REQUEST_VISIT,
                    context = mapOf("propertyId" to propId),
                )
            },
            modifier = modifier,
        )
    }
}

object PropertyComparisonTableV2A2uiComponent : A2uiComponent {
    private val itemsProp = A2uiProperty.anyList("items", required = true)
    private val highlightBestValueProp = A2uiProperty.booleanWithDefault("highlightBestValue", true)
    private val showOnlyDiffBindingProp = A2uiProperty.dynamicBoolean("showOnlyDiffBinding", required = true)
    private val winnerPropertyIdProp = A2uiProperty.string("winnerPropertyId", required = false)

    override val name: String = A2uiCatalogIds.V2.PROPERTY_COMPARISON_TABLE
    override val description: String = "Rich v2 comparison table for up to 3 listings with diff toggle binding."
    override val properties: List<A2uiProperty<*>> = listOf(
        itemsProp,
        highlightBestValueProp,
        showOnlyDiffBindingProp,
        winnerPropertyIdProp,
    )

    @Composable
    override fun A2uiComponentScope.isReady(properties: A2uiComponentProperties): Boolean =
        !properties[itemsProp].isNullOrEmpty()

    @Composable
    override fun A2uiComponentScope.Content(
        properties: A2uiComponentProperties,
        modifier: Modifier,
    ) {
        val parsedItems = properties[itemsProp].orEmpty().mapNotNull(::parseComparisonItemV2)
        val showOnlyDiff = properties.bind(showOnlyDiffBindingProp) ?: false
        val updateShowOnlyDiff = properties.bindUpdater(showOnlyDiffBindingProp)

        PropertyComparisonTableV2(
            items = parsedItems,
            highlightBestValue = properties[highlightBestValueProp] ?: true,
            showOnlyDiff = showOnlyDiff,
            winnerPropertyId = properties[winnerPropertyIdProp],
            onToggleShowOnlyDiff = { next -> updateShowOnlyDiff?.invoke(next) },
            onRequestVisit = { propId ->
                dispatchNestScoutAction(
                    actionName = NestScoutActionNames.REQUEST_VISIT,
                    context = mapOf("propertyId" to propId),
                )
            },
            modifier = modifier,
        )
    }
}

private fun parseComparisonItemV1(raw: Any?): ComparisonItemV1? {
    val map = raw as? Map<*, *> ?: return null
    val id = map["propertyId"] as? String ?: return null
    val title = map["title"] as? String ?: return null
    return ComparisonItemV1(
        propertyId = id,
        title = title,
        priceEur = (map["priceEur"] as? Number)?.toInt() ?: 0,
        sqm = (map["sqm"] as? Number)?.toInt() ?: 0,
        rooms = (map["rooms"] as? Number)?.toInt() ?: 1,
        floor = (map["floor"] as? Number)?.toInt() ?: 0,
        condoFeesEur = (map["condoFeesEur"] as? Number)?.toInt() ?: 0,
    )
}

private fun parseComparisonItemV2(raw: Any?): ComparisonItemV2? {
    val map = raw as? Map<*, *> ?: return null
    val id = map["propertyId"] as? String ?: return null
    val title = map["title"] as? String ?: return null
    val rawEnergy = map["energyClass"] as? String ?: "C"
    val energyClass = EnergyClass.entries.firstOrNull { it.name == rawEnergy } ?: EnergyClass.C
    return ComparisonItemV2(
        propertyId = id,
        title = title,
        priceEur = (map["priceEur"] as? Number)?.toInt() ?: 0,
        sqm = (map["sqm"] as? Number)?.toInt() ?: 0,
        rooms = (map["rooms"] as? Number)?.toInt() ?: 1,
        floor = (map["floor"] as? Number)?.toInt() ?: 0,
        condoFeesEur = (map["condoFeesEur"] as? Number)?.toInt() ?: 0,
        energyClass = energyClass,
        transitMinutes = (map["transitMinutes"] as? Number)?.toInt() ?: 0,
    )
}
