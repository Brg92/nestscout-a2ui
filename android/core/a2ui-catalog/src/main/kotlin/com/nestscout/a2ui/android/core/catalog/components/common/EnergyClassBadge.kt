package com.nestscout.a2ui.android.core.catalog.components.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.nestscout.a2ui.android.core.catalog.theme.NestScoutThemeTokens
import com.nestscout.a2ui.contract.domain.EnergyClass

@Composable
fun EnergyClassBadge(
    energyClass: EnergyClass,
    modifier: Modifier = Modifier,
) {
    val palette = NestScoutThemeTokens.energyBadgePalette(energyClass)
    val label = "Classe ${energyClass.name}"

    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .testTag("energy-badge-${energyClass.name}")
            .semantics { contentDescription = "Classe energetica ${energyClass.name}" }
            .clip(CircleShape)
            .background(palette.containerColor)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = "⚡",
            style = MaterialTheme.typography.labelSmall,
            color = palette.contentColor,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.contentColor,
        )
    }
}
