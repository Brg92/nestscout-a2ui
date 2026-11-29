package com.nestscout.a2ui.android.core.catalog.components.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.nestscout.a2ui.android.core.catalog.theme.NestScoutThemeTokens
import com.nestscout.a2ui.contract.domain.EnergyClass

@Composable
fun EnergyClassBadge(
    energyClass: EnergyClass,
    modifier: Modifier = Modifier,
) {
    val palette = NestScoutThemeTokens.energyBadgePalette(energyClass)
    val spacing = NestScoutThemeTokens.spacing
    val label = "Classe ${energyClass.name}"

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .testTag("energy-badge-${energyClass.name}")
            .semantics { contentDescription = "Classe energetica ${energyClass.name}" }
            .clip(MaterialTheme.shapes.extraSmall)
            .background(palette.containerColor)
            .padding(horizontal = spacing.xs, vertical = spacing.xxs),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.contentColor,
        )
    }
}
