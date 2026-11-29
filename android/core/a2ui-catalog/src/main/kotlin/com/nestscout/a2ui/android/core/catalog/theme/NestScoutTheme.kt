package com.nestscout.a2ui.android.core.catalog.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import com.nestscout.a2ui.contract.domain.EnergyClass

val LocalDarkThemeFlag = staticCompositionLocalOf { false }
val LocalAnimatedSkeletonEnabled = staticCompositionLocalOf { true }

@Composable
fun NestScoutTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    animatedSkeletons: Boolean = true,
    spacing: NestScoutSpacing = NestScoutSpacing(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) NestScoutDarkColorScheme else NestScoutLightColorScheme

    CompositionLocalProvider(
        LocalNestScoutSpacing provides spacing,
        LocalDarkThemeFlag provides darkTheme,
        LocalAnimatedSkeletonEnabled provides animatedSkeletons,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NestScoutTypography,
            shapes = NestScoutShapes,
            content = content,
        )
    }
}

object NestScoutThemeTokens {
    val spacing: NestScoutSpacing
        @Composable
        @ReadOnlyComposable
        get() = LocalNestScoutSpacing.current

    @Composable
    @ReadOnlyComposable
    fun energyBadgePalette(energyClass: EnergyClass): EnergyBadgePalette =
        energyBadgePaletteFor(energyClass, LocalDarkThemeFlag.current)
}
