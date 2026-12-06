package com.nestscout.a2ui.android.core.catalog.components

import androidx.a2ui.compose.runtime.A2uiComponentProperties
import androidx.a2ui.compose.runtime.A2uiComponentScope
import androidx.a2ui.compose.runtime.A2uiProperty
import androidx.a2ui.compose.ui.A2uiComponent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.nestscout.a2ui.android.core.catalog.components.common.EmojiSectionLabel
import com.nestscout.a2ui.android.core.catalog.components.common.NestScoutActionNames
import com.nestscout.a2ui.android.core.catalog.components.common.TrackCatalogRecomposition
import com.nestscout.a2ui.android.core.catalog.components.common.dispatchNestScoutAction
import com.nestscout.a2ui.android.core.catalog.components.common.playfulChipColors
import com.nestscout.a2ui.android.core.catalog.theme.NestScoutThemeTokens
import com.nestscout.a2ui.contract.domain.Amenity
import com.nestscout.a2ui.contract.domain.EnergyClass
import com.nestscout.a2ui.contract.domain.SortOrder
import com.nestscout.a2ui.contract.protocol.A2uiCatalogIds

private val PRICE_PRESETS = listOf(1200, 1500, 1800, 2500)
private val ROOM_PRESETS = listOf(1, 2, 3, 4)
private val SQM_PRESETS = listOf(40, 60, 80, 100)
private val QUICK_ENERGY_CLASSES = listOf(EnergyClass.A4, EnergyClass.A2, EnergyClass.A1, EnergyClass.B, EnergyClass.C)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FilterRefineSheetV1(
    availableNeighborhoods: List<String>,
    selectedMaxPriceEur: Int?,
    selectedMinRooms: Int?,
    selectedNeighborhood: String?,
    onMaxPriceChanged: (Int?) -> Unit,
    onMinRoomsChanged: (Int?) -> Unit,
    onNeighborhoodChanged: (String?) -> Unit,
    onApplyFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TrackCatalogRecomposition("FilterRefineSheetV1")
    val spacing = NestScoutThemeTokens.spacing

    ElevatedCard(
        shape = MaterialTheme.shapes.large,
        modifier = modifier
            .fillMaxWidth()
            .testTag("filter-sheet-v1"),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
            modifier = Modifier.padding(spacing.md),
        ) {
            EmojiSectionLabel(emoji = "🎛️", text = "Affina ricerca (v1)")

            EmojiSectionLabel(emoji = "💶", text = "Budget massimo mensile")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                PRICE_PRESETS.forEach { preset ->
                    val selected = selectedMaxPriceEur == preset
                    FilterChip(
                        selected = selected,
                        onClick = { onMaxPriceChanged(if (selected) null else preset) },
                        label = { Text("EUR $preset") },
                        shape = CircleShape,
                        colors = playfulChipColors(),
                        modifier = Modifier.testTag("filter-v1-price-$preset"),
                    )
                }
            }

            EmojiSectionLabel(emoji = "🚪", text = "Locali minimi")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                ROOM_PRESETS.forEach { rooms ->
                    val selected = selectedMinRooms == rooms
                    FilterChip(
                        selected = selected,
                        onClick = { onMinRoomsChanged(if (selected) null else rooms) },
                        label = { Text("${rooms}+") },
                        shape = CircleShape,
                        colors = playfulChipColors(),
                        modifier = Modifier.testTag("filter-v1-rooms-$rooms"),
                    )
                }
            }

            if (availableNeighborhoods.isNotEmpty()) {
                EmojiSectionLabel(emoji = "📍", text = "Quartiere")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    availableNeighborhoods.forEach { zone ->
                        val selected = selectedNeighborhood == zone
                        FilterChip(
                            selected = selected,
                            onClick = { onNeighborhoodChanged(if (selected) null else zone) },
                            label = { Text(zone) },
                            shape = CircleShape,
                            colors = playfulChipColors(),
                            modifier = Modifier.testTag("filter-v1-zone-$zone"),
                        )
                    }
                }
            }

            Button(
                onClick = onApplyFilters,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("filter-v1-apply"),
            ) {
                Text("✅ Applica filtri")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FilterRefineSheetV2(
    availableNeighborhoods: List<String>,
    selectedMaxPriceEur: Int?,
    selectedMinRooms: Int?,
    selectedNeighborhood: String?,
    selectedMinSqm: Int?,
    selectedEnergyClasses: List<String>,
    selectedAmenities: List<String>,
    selectedSortBy: String,
    matchingCount: Int,
    onMaxPriceChanged: (Int?) -> Unit,
    onMinRoomsChanged: (Int?) -> Unit,
    onNeighborhoodChanged: (String?) -> Unit,
    onMinSqmChanged: (Int?) -> Unit,
    onEnergyClassesChanged: (List<String>) -> Unit,
    onAmenitiesChanged: (List<String>) -> Unit,
    onSortByChanged: (String) -> Unit,
    onApplyFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TrackCatalogRecomposition("FilterRefineSheetV1")
    val spacing = NestScoutThemeTokens.spacing

    ElevatedCard(
        shape = MaterialTheme.shapes.large,
        modifier = modifier
            .fillMaxWidth()
            .testTag("filter-sheet-v2"),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
            modifier = Modifier.padding(spacing.md),
        ) {
            EmojiSectionLabel(emoji = "🎛️", text = "Affina ricerca certificata")

            EmojiSectionLabel(emoji = "💶", text = "Budget massimo mensile")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                PRICE_PRESETS.forEach { preset ->
                    val selected = selectedMaxPriceEur == preset
                    FilterChip(
                        selected = selected,
                        onClick = { onMaxPriceChanged(if (selected) null else preset) },
                        label = { Text("EUR $preset") },
                        shape = CircleShape,
                        colors = playfulChipColors(),
                        modifier = Modifier.testTag("filter-v2-price-$preset"),
                    )
                }
            }

            EmojiSectionLabel(emoji = "🚪", text = "Locali minimi")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                ROOM_PRESETS.forEach { rooms ->
                    val selected = selectedMinRooms == rooms
                    FilterChip(
                        selected = selected,
                        onClick = { onMinRoomsChanged(if (selected) null else rooms) },
                        label = { Text("${rooms}+") },
                        shape = CircleShape,
                        colors = playfulChipColors(),
                        modifier = Modifier.testTag("filter-v2-rooms-$rooms"),
                    )
                }
            }

            EmojiSectionLabel(emoji = "📐", text = "Superficie minima")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                SQM_PRESETS.forEach { sqm ->
                    val selected = selectedMinSqm == sqm
                    FilterChip(
                        selected = selected,
                        onClick = { onMinSqmChanged(if (selected) null else sqm) },
                        label = { Text("${sqm}+ mq") },
                        shape = CircleShape,
                        colors = playfulChipColors(),
                        modifier = Modifier.testTag("filter-v2-sqm-$sqm"),
                    )
                }
            }

            if (availableNeighborhoods.isNotEmpty()) {
                EmojiSectionLabel(emoji = "📍", text = "Quartiere")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    availableNeighborhoods.forEach { zone ->
                        val selected = selectedNeighborhood == zone
                        FilterChip(
                            selected = selected,
                            onClick = { onNeighborhoodChanged(if (selected) null else zone) },
                            label = { Text(zone) },
                            shape = CircleShape,
                            colors = playfulChipColors(),
                            modifier = Modifier.testTag("filter-v2-zone-$zone"),
                        )
                    }
                }
            }

            EmojiSectionLabel(emoji = "⚡", text = "Classe energetica")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                QUICK_ENERGY_CLASSES.forEach { cls ->
                    val selected = cls.name in selectedEnergyClasses
                    FilterChip(
                        selected = selected,
                        onClick = {
                            val updated = if (selected) {
                                selectedEnergyClasses - cls.name
                            } else {
                                selectedEnergyClasses + cls.name
                            }
                            onEnergyClassesChanged(updated)
                        },
                        label = { Text(cls.name) },
                        shape = CircleShape,
                        colors = NestScoutThemeTokens.energyBadgePalette(cls).let { palette ->
                            playfulChipColors(
                                selectedContainer = palette.contentColor,
                                selectedContent = palette.containerColor,
                            )
                        },
                        modifier = Modifier.testTag("filter-v2-energy-${cls.name}"),
                    )
                }
            }

            EmojiSectionLabel(emoji = "✨", text = "Dotazioni")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                Amenity.entries.forEach { amenity ->
                    val selected = amenity.name in selectedAmenities
                    FilterChip(
                        selected = selected,
                        onClick = {
                            val updated = if (selected) {
                                selectedAmenities - amenity.name
                            } else {
                                selectedAmenities + amenity.name
                            }
                            onAmenitiesChanged(updated)
                        },
                        label = { Text(amenityLabel(amenity)) },
                        shape = CircleShape,
                        colors = playfulChipColors(),
                        modifier = Modifier.testTag("filter-v2-amenity-${amenity.name}"),
                    )
                }
            }

            EmojiSectionLabel(emoji = "↕️", text = "Ordinamento")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                SortOrder.entries.forEach { order ->
                    FilterChip(
                        selected = selectedSortBy == order.name,
                        onClick = { onSortByChanged(order.name) },
                        label = { Text(sortLabel(order)) },
                        shape = CircleShape,
                        colors = playfulChipColors(),
                        modifier = Modifier.testTag("filter-v2-sort-${order.name}"),
                    )
                }
            }

            Button(
                onClick = onApplyFilters,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("filter-v2-apply"),
            ) {
                Text("🏠 Mostra $matchingCount immobili")
            }
        }
    }
}

private fun amenityLabel(amenity: Amenity): String = when (amenity) {
    Amenity.BALCONY -> "🌿 Balcone"
    Amenity.ELEVATOR -> "⬆️ Ascensore"
    Amenity.METRO_NEAR -> "🚇 Vicino metro"
    Amenity.TERRACE -> "☀️ Terrazzo"
    Amenity.PARKING -> "🚗 Box auto"
    Amenity.AIR_CONDITIONING -> "❄️ Aria cond."
}

private fun sortLabel(order: SortOrder): String = when (order) {
    SortOrder.RELEVANCE -> "Rilevanza"
    SortOrder.PRICE_ASC -> "Prezzo crescente"
    SortOrder.SQM_DESC -> "Superficie"
}

object FilterRefineSheetV1A2uiComponent : A2uiComponent {
    private val availableNeighborhoodsProp = A2uiProperty.stringList("availableNeighborhoods", required = true)
    private val maxPriceBindingProp = A2uiProperty.dynamicNumber("maxPriceBinding", required = true)
    private val minRoomsBindingProp = A2uiProperty.dynamicNumber("minRoomsBinding", required = true)
    private val neighborhoodBindingProp = A2uiProperty.dynamicString("neighborhoodBinding", required = true)

    override val name: String = A2uiCatalogIds.V1.FILTER_REFINE_SHEET
    override val description: String = "Basic v1 filter sheet bound to maxPrice, minRooms, and neighborhood."
    override val properties: List<A2uiProperty<*>> = listOf(
        availableNeighborhoodsProp,
        maxPriceBindingProp,
        minRoomsBindingProp,
        neighborhoodBindingProp,
    )

    @Composable
    override fun A2uiComponentScope.isReady(properties: A2uiComponentProperties): Boolean =
        properties[availableNeighborhoodsProp] != null

    @Composable
    override fun A2uiComponentScope.Content(
        properties: A2uiComponentProperties,
        modifier: Modifier,
    ) {
        val maxPrice = properties.bind(maxPriceBindingProp)?.toInt()
        val minRooms = properties.bind(minRoomsBindingProp)?.toInt()
        val neighborhood = properties.bind(neighborhoodBindingProp)

        val updateMaxPrice = properties.bindUpdater(maxPriceBindingProp)
        val updateMinRooms = properties.bindUpdater(minRoomsBindingProp)
        val updateNeighborhood = properties.bindUpdater(neighborhoodBindingProp)

        FilterRefineSheetV1(
            availableNeighborhoods = properties[availableNeighborhoodsProp].orEmpty(),
            selectedMaxPriceEur = maxPrice,
            selectedMinRooms = minRooms,
            selectedNeighborhood = neighborhood,
            onMaxPriceChanged = { next -> updateMaxPrice?.invoke(next) },
            onMinRoomsChanged = { next -> updateMinRooms?.invoke(next) },
            onNeighborhoodChanged = { next -> updateNeighborhood?.invoke(next) },
            onApplyFilters = {
                dispatchNestScoutAction(
                    actionName = NestScoutActionNames.REFINE_FILTERS,
                    context = mapOf(
                        "maxPriceEur" to maxPrice,
                        "minRooms" to minRooms,
                        "neighborhood" to neighborhood,
                    ),
                )
            },
            modifier = modifier,
        )
    }
}

object FilterRefineSheetV2A2uiComponent : A2uiComponent {
    private val availableNeighborhoodsProp = A2uiProperty.stringList("availableNeighborhoods", required = true)
    private val maxPriceBindingProp = A2uiProperty.dynamicNumber("maxPriceBinding", required = true)
    private val minRoomsBindingProp = A2uiProperty.dynamicNumber("minRoomsBinding", required = true)
    private val neighborhoodBindingProp = A2uiProperty.dynamicString("neighborhoodBinding", required = true)
    private val minSqmBindingProp = A2uiProperty.dynamicNumber("minSqmBinding", required = true)
    private val energyClassesBindingProp = A2uiProperty.dynamicStringList("energyClassesBinding", required = true)
    private val amenitiesBindingProp = A2uiProperty.dynamicStringList("amenitiesBinding", required = true)
    private val sortByBindingProp = A2uiProperty.dynamicString("sortByBinding", required = true)
    private val matchingCountProp = A2uiProperty.number("matchingCount", required = true)

    override val name: String = A2uiCatalogIds.V2.FILTER_REFINE_SHEET
    override val description: String = "Rich v2 filter sheet with two-way bindings and live matching count."
    override val properties: List<A2uiProperty<*>> = listOf(
        availableNeighborhoodsProp,
        maxPriceBindingProp,
        minRoomsBindingProp,
        neighborhoodBindingProp,
        minSqmBindingProp,
        energyClassesBindingProp,
        amenitiesBindingProp,
        sortByBindingProp,
        matchingCountProp,
    )

    @Composable
    override fun A2uiComponentScope.isReady(properties: A2uiComponentProperties): Boolean =
        properties[availableNeighborhoodsProp] != null && properties[matchingCountProp] != null

    @Composable
    override fun A2uiComponentScope.Content(
        properties: A2uiComponentProperties,
        modifier: Modifier,
    ) {
        val maxPrice = properties.bind(maxPriceBindingProp)?.toInt()
        val minRooms = properties.bind(minRoomsBindingProp)?.toInt()
        val neighborhood = properties.bind(neighborhoodBindingProp)
        val minSqm = properties.bind(minSqmBindingProp)?.toInt()
        val energyClasses = properties.bind(energyClassesBindingProp).orEmpty()
        val amenities = properties.bind(amenitiesBindingProp).orEmpty()
        val sortBy = properties.bind(sortByBindingProp) ?: SortOrder.RELEVANCE.name

        val updateMaxPrice = properties.bindUpdater(maxPriceBindingProp)
        val updateMinRooms = properties.bindUpdater(minRoomsBindingProp)
        val updateNeighborhood = properties.bindUpdater(neighborhoodBindingProp)
        val updateMinSqm = properties.bindUpdater(minSqmBindingProp)
        val updateEnergyClasses = properties.bindUpdater(energyClassesBindingProp)
        val updateAmenities = properties.bindUpdater(amenitiesBindingProp)
        val updateSortBy = properties.bindUpdater(sortByBindingProp)

        FilterRefineSheetV2(
            availableNeighborhoods = properties[availableNeighborhoodsProp].orEmpty(),
            selectedMaxPriceEur = maxPrice,
            selectedMinRooms = minRooms,
            selectedNeighborhood = neighborhood,
            selectedMinSqm = minSqm,
            selectedEnergyClasses = energyClasses,
            selectedAmenities = amenities,
            selectedSortBy = sortBy,
            matchingCount = (properties[matchingCountProp]?.toInt() ?: 0).coerceAtLeast(0),
            onMaxPriceChanged = { next -> updateMaxPrice?.invoke(next) },
            onMinRoomsChanged = { next -> updateMinRooms?.invoke(next) },
            onNeighborhoodChanged = { next -> updateNeighborhood?.invoke(next) },
            onMinSqmChanged = { next -> updateMinSqm?.invoke(next) },
            onEnergyClassesChanged = { next -> updateEnergyClasses?.invoke(next) },
            onAmenitiesChanged = { next -> updateAmenities?.invoke(next) },
            onSortByChanged = { next -> updateSortBy?.invoke(next) },
            onApplyFilters = {
                dispatchNestScoutAction(
                    actionName = NestScoutActionNames.REFINE_FILTERS,
                    context = mapOf(
                        "maxPriceEur" to maxPrice,
                        "minRooms" to minRooms,
                        "neighborhood" to neighborhood,
                        "minSqm" to minSqm,
                        "energyClasses" to energyClasses,
                        "amenities" to amenities,
                        "sortBy" to sortBy,
                    ),
                )
            },
            modifier = modifier,
        )
    }
}
