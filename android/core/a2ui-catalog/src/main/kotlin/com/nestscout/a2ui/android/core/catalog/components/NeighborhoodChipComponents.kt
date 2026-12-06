package com.nestscout.a2ui.android.core.catalog.components

import androidx.a2ui.compose.runtime.A2uiComponentProperties
import androidx.a2ui.compose.runtime.A2uiComponentScope
import androidx.a2ui.compose.runtime.A2uiProperty
import androidx.a2ui.compose.ui.A2uiComponent
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import com.nestscout.a2ui.android.core.catalog.components.common.TrackCatalogRecomposition
import com.nestscout.a2ui.android.core.catalog.theme.NestScoutTheme
import com.nestscout.a2ui.contract.protocol.A2uiCatalogIds

/**
 * Minimal v2 catalog component used as the reference example in `docs/ADD_YOUR_OWN_COMPONENT.md`.
 */
@Composable
fun NeighborhoodChipV2(
    name: String,
    selected: Boolean,
    onSelectedChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    TrackCatalogRecomposition("NeighborhoodChip:$name")
    FilterChip(
        selected = selected,
        onClick = { onSelectedChanged(!selected) },
        label = { Text(name) },
        modifier = modifier.testTag("neighborhood-chip-$name"),
    )
}

object NeighborhoodChipV2A2uiComponent : A2uiComponent {
    private val nameProp = A2uiProperty.string("name", required = true)
    private val selectedBindingProp = A2uiProperty.dynamicBoolean("selectedBinding", required = true)

    override val name: String = A2uiCatalogIds.V2.NEIGHBORHOOD_CHIP
    override val description: String = "Minimal selectable neighborhood chip with two-way data binding."
    override val properties: List<A2uiProperty<*>> = listOf(nameProp, selectedBindingProp)

    @Composable
    override fun A2uiComponentScope.isReady(properties: A2uiComponentProperties): Boolean =
        !properties[nameProp].isNullOrBlank()

    @Composable
    override fun A2uiComponentScope.Content(
        properties: A2uiComponentProperties,
        modifier: Modifier,
    ) {
        val name = properties[nameProp].orEmpty()
        val selected = properties.bind(selectedBindingProp) ?: false
        val updateSelected = properties.bindUpdater(selectedBindingProp)

        NeighborhoodChipV2(
            name = name,
            selected = selected,
            onSelectedChanged = { next -> updateSelected?.invoke(next) },
            modifier = modifier,
        )
    }
}

@Preview(showBackground = true, name = "NeighborhoodChip Light")
@Composable
private fun NeighborhoodChipV2Preview() {
    NestScoutTheme {
        NeighborhoodChipV2(
            name = "Isola",
            selected = true,
            onSelectedChanged = {},
        )
    }
}
