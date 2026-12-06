package com.nestscout.a2ui.android.core.catalog.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.nestscout.a2ui.contract.domain.EnergyClass

val EmeraldPrimaryLight = Color(0xFF155E4B)
val OnEmeraldPrimaryLight = Color(0xFFFFFFFF)
val EmeraldContainerLight = Color(0xFFA7F2D8)
val OnEmeraldContainerLight = Color(0xFF002117)

val TerracottaSecondaryLight = Color(0xFF8F4C33)
val OnTerracottaSecondaryLight = Color(0xFFFFFFFF)
val TerracottaContainerLight = Color(0xFFFFDBCF)
val OnTerracottaContainerLight = Color(0xFF380D00)

val SlateTertiaryLight = Color(0xFF3E6374)
val OnSlateTertiaryLight = Color(0xFFFFFFFF)
val SlateContainerLight = Color(0xFFC2E8FC)
val OnSlateContainerLight = Color(0xFF001F2A)

val NeutralBackgroundLight = Color(0xFFF7FAF8)
val NeutralSurfaceLight = Color(0xFFFFFFFF)
val NeutralSurfaceVariantLight = Color(0xFFDBE5DF)
val OnNeutralSurfaceLight = Color(0xFF181D1B)
val OnNeutralVariantLight = Color(0xFF3F4945)

val EmeraldPrimaryDark = Color(0xFF8CD6BC)
val OnEmeraldPrimaryDark = Color(0xFF00382A)
val EmeraldContainerDark = Color(0xFF00513E)
val OnEmeraldContainerDark = Color(0xFFA7F2D8)

val TerracottaSecondaryDark = Color(0xFFFFB59B)
val OnTerracottaSecondaryDark = Color(0xFF55200A)
val TerracottaContainerDark = Color(0xFF72351E)
val OnTerracottaContainerDark = Color(0xFFFFDBCF)

val SlateTertiaryDark = Color(0xFFA6CCDF)
val OnSlateTertiaryDark = Color(0xFF093544)
val SlateContainerDark = Color(0xFF254B5B)
val OnSlateContainerDark = Color(0xFFC2E8FC)

val NeutralBackgroundDark = Color(0xFF101413)
val NeutralSurfaceDark = Color(0xFF181D1B)
val NeutralSurfaceVariantDark = Color(0xFF3F4945)
val OnNeutralSurfaceDark = Color(0xFFE0E4E0)
val OnNeutralVariantDark = Color(0xFFBFC9C3)

internal val NestScoutLightColorScheme = lightColorScheme(
    primary = EmeraldPrimaryLight,
    onPrimary = OnEmeraldPrimaryLight,
    primaryContainer = EmeraldContainerLight,
    onPrimaryContainer = OnEmeraldContainerLight,
    secondary = TerracottaSecondaryLight,
    onSecondary = OnTerracottaSecondaryLight,
    secondaryContainer = TerracottaContainerLight,
    onSecondaryContainer = OnTerracottaContainerLight,
    tertiary = SlateTertiaryLight,
    onTertiary = OnSlateTertiaryLight,
    tertiaryContainer = SlateContainerLight,
    onTertiaryContainer = OnSlateTertiaryLight.copy(alpha = 0.9f).let { OnSlateContainerLight },
    background = NeutralBackgroundLight,
    onBackground = OnNeutralSurfaceLight,
    surface = NeutralSurfaceLight,
    onSurface = OnNeutralSurfaceLight,
    surfaceVariant = NeutralSurfaceVariantLight,
    onSurfaceVariant = OnNeutralVariantLight,
)

internal val NestScoutDarkColorScheme = darkColorScheme(
    primary = EmeraldPrimaryDark,
    onPrimary = OnEmeraldPrimaryDark,
    primaryContainer = EmeraldContainerDark,
    onPrimaryContainer = OnEmeraldContainerDark,
    secondary = TerracottaSecondaryDark,
    onSecondary = OnTerracottaSecondaryDark,
    secondaryContainer = TerracottaContainerDark,
    onSecondaryContainer = OnTerracottaContainerDark,
    tertiary = SlateTertiaryDark,
    onTertiary = OnSlateTertiaryDark,
    tertiaryContainer = SlateContainerDark,
    onTertiaryContainer = OnSlateContainerDark,
    background = NeutralBackgroundDark,
    onBackground = OnNeutralSurfaceDark,
    surface = NeutralSurfaceDark,
    onSurface = OnNeutralSurfaceDark,
    surfaceVariant = NeutralSurfaceVariantDark,
    onSurfaceVariant = OnNeutralVariantDark,
)

/**
 * Playful accent palette derived from the emerald / terracotta / slate brand colors.
 * Used for preset chips, highlight tags, match score rings, hero gradients and
 * developer-mode affordances. Brand roles in the M3 color scheme stay unchanged.
 */
@Immutable
data class NestScoutAccents(
    val mint: Color,
    val onMint: Color,
    val coral: Color,
    val onCoral: Color,
    val sun: Color,
    val onSun: Color,
    val sky: Color,
    val onSky: Color,
    val heart: Color,
    val heroGradient: List<Color>,
    val devContainer: Color,
    val onDevContainer: Color,
    val devStripe: Color,
)

val NestScoutLightAccents = NestScoutAccents(
    mint = Color(0xFF8FE3C4),
    onMint = Color(0xFF00382A),
    coral = Color(0xFFF6B39A),
    onCoral = Color(0xFF4A1B08),
    sun = Color(0xFFF8E08A),
    onSun = Color(0xFF3D3300),
    sky = Color(0xFFADD6F0),
    onSky = Color(0xFF0B3346),
    heart = Color(0xFFE5484D),
    heroGradient = listOf(EmeraldContainerLight, SlateContainerLight, TerracottaContainerLight),
    devContainer = SlateTertiaryLight,
    onDevContainer = OnSlateTertiaryLight,
    devStripe = Color(0xFFF8E08A),
)

val NestScoutDarkAccents = NestScoutAccents(
    mint = Color(0xFF2E7D62),
    onMint = Color(0xFFD6FFEE),
    coral = Color(0xFF8A4B33),
    onCoral = Color(0xFFFFE3D8),
    sun = Color(0xFF7A6A1E),
    onSun = Color(0xFFFFF4C2),
    sky = Color(0xFF2F5A70),
    onSky = Color(0xFFDDF2FF),
    heart = Color(0xFFFF6B6E),
    heroGradient = listOf(EmeraldContainerDark, SlateContainerDark, TerracottaContainerDark),
    devContainer = SlateContainerDark,
    onDevContainer = OnSlateContainerDark,
    devStripe = Color(0xFF7A6A1E),
)

@Immutable
data class EnergyBadgePalette(
    val containerColor: Color,
    val contentColor: Color,
)

fun energyBadgePaletteFor(
    energyClass: EnergyClass,
    darkTheme: Boolean = false,
): EnergyBadgePalette = when (energyClass) {
    EnergyClass.A4,
    EnergyClass.A3,
    -> if (darkTheme) {
        EnergyBadgePalette(containerColor = Color(0xFF0E5A36), contentColor = Color(0xFFB9F6D2))
    } else {
        EnergyBadgePalette(containerColor = Color(0xFFD2F8E2), contentColor = Color(0xFF084226))
    }

    EnergyClass.A2,
    EnergyClass.A1,
    -> if (darkTheme) {
        EnergyBadgePalette(containerColor = Color(0xFF1D5930), contentColor = Color(0xFFC8F5D2))
    } else {
        EnergyBadgePalette(containerColor = Color(0xFFE0F7E6), contentColor = Color(0xFF144B24))
    }

    EnergyClass.B,
    EnergyClass.C,
    -> if (darkTheme) {
        EnergyBadgePalette(containerColor = Color(0xFF524B12), contentColor = Color(0xFFF9EE9E))
    } else {
        EnergyBadgePalette(containerColor = Color(0xFFFEF6C7), contentColor = Color(0xFF4B4200))
    }

    EnergyClass.D,
    EnergyClass.E,
    -> if (darkTheme) {
        EnergyBadgePalette(containerColor = Color(0xFF633B10), contentColor = Color(0xFFFFDDBB))
    } else {
        EnergyBadgePalette(containerColor = Color(0xFFFFE8CE), contentColor = Color(0xFF5C3200))
    }

    EnergyClass.F,
    EnergyClass.G,
    -> if (darkTheme) {
        EnergyBadgePalette(containerColor = Color(0xFF69211E), contentColor = Color(0xFFFFDAD6))
    } else {
        EnergyBadgePalette(containerColor = Color(0xFFFFDAD6), contentColor = Color(0xFF690005))
    }
}
