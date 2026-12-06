package com.nestscout.a2ui.android.core.catalog.components.common

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nestscout.a2ui.android.core.catalog.theme.LocalAnimatedSkeletonEnabled
import com.nestscout.a2ui.android.core.catalog.theme.LocalDarkThemeFlag
import com.nestscout.a2ui.android.core.catalog.theme.NestScoutThemeTokens

/**
 * Original NestScout mascot: a small bird sitting in its nest, drawn with Canvas so it
 * follows the active theme. It gently bobs when animations are enabled.
 */
@Composable
fun NestScoutMascot(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
) {
    val colors = MaterialTheme.colorScheme
    val accents = NestScoutThemeTokens.accents
    val animated = LocalAnimatedSkeletonEnabled.current
    val offsetY = if (animated) {
        val transition = rememberInfiniteTransition(label = "mascotBob")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = -3f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "mascotOffset",
        )
        value
    } else {
        0f
    }

    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer { translationY = offsetY * density }
            .semantics { contentDescription = "Mascotte NestScout" },
    ) {
        val u = this.size.minDimension / 64f
        // Nest
        drawOval(
            color = colors.secondary,
            topLeft = Offset(8f * u, 38f * u),
            size = Size(48f * u, 20f * u),
        )
        drawLine(
            color = colors.secondaryContainer,
            start = Offset(12f * u, 46f * u),
            end = Offset(52f * u, 46f * u),
            strokeWidth = 2f * u,
            cap = StrokeCap.Round,
        )
        // Body
        drawCircle(color = colors.primary, radius = 15f * u, center = Offset(32f * u, 30f * u))
        // Crest
        val crest = Path().apply {
            moveTo(32f * u, 15f * u)
            cubicTo(30f * u, 9f * u, 36f * u, 7f * u, 37f * u, 11f * u)
        }
        drawPath(crest, color = colors.primary, style = Stroke(width = 3f * u, cap = StrokeCap.Round))
        // Eyes
        drawCircle(color = Color.White, radius = 3.4f * u, center = Offset(27f * u, 27f * u))
        drawCircle(color = Color.White, radius = 3.4f * u, center = Offset(37f * u, 27f * u))
        drawCircle(color = Color(0xFF181D1B), radius = 1.6f * u, center = Offset(27.6f * u, 27.6f * u))
        drawCircle(color = Color(0xFF181D1B), radius = 1.6f * u, center = Offset(37.6f * u, 27.6f * u))
        // Beak
        val beak = Path().apply {
            moveTo(29f * u, 33f * u)
            lineTo(32f * u, 36f * u)
            lineTo(35f * u, 33f * u)
            close()
        }
        drawPath(beak, color = accents.sun)
        // Cheeks
        drawCircle(color = accents.coral, radius = 2f * u, center = Offset(23f * u, 33f * u), alpha = 0.85f)
        drawCircle(color = accents.coral, radius = 2f * u, center = Offset(41f * u, 33f * u), alpha = 0.85f)
    }
}

/**
 * Circular progress ring used to visualize the match score. The numeric label is rendered
 * by the caller so existing copy (e.g. "94% affinità") stays unchanged.
 */
@Composable
fun MatchScoreRing(
    score: Int,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
) {
    val isDark = LocalDarkThemeFlag.current
    val track = MaterialTheme.colorScheme.surfaceVariant
    val progressColor = when {
        score >= 85 -> MaterialTheme.colorScheme.primary
        score >= 70 -> if (isDark) Color(0xFFF5C84C) else Color(0xFFD99B00)
        else -> MaterialTheme.colorScheme.secondary
    }
    val fraction = score.coerceIn(0, 100) / 100f
    Canvas(modifier = modifier.size(size)) {
        val stroke = this.size.minDimension * 0.18f
        val inset = stroke / 2f
        val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
        drawArc(
            color = track,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = stroke),
        )
        drawArc(
            color = progressColor,
            startAngle = -90f,
            sweepAngle = 360f * fraction,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
    }
}

/** Small rounded pill with an accent background, used for tags and badges. */
@Composable
fun AccentPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    emoji: String? = null,
) {
    Surface(
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
        modifier = modifier,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            if (emoji != null) {
                Text(text = emoji, style = MaterialTheme.typography.labelMedium)
            }
            Text(text = text, style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** Section header with a leading emoji, used inside forms and sheets. */
@Composable
fun EmojiSectionLabel(
    emoji: String,
    text: String,
    modifier: Modifier = Modifier,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier,
    ) {
        Text(text = emoji, style = MaterialTheme.typography.labelLarge)
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
}

/** Accent colors for the rotating highlight tags (mint, coral, sky). */
@Composable
fun highlightTagColors(index: Int): Pair<Color, Color> {
    val accents = NestScoutThemeTokens.accents
    return when (index % 3) {
        0 -> accents.mint to accents.onMint
        1 -> accents.coral to accents.onCoral
        else -> accents.sky to accents.onSky
    }
}

/** Filter chip colors with a colorful selected state. */
@Composable
fun playfulChipColors(
    selectedContainer: Color = MaterialTheme.colorScheme.primary,
    selectedContent: Color = MaterialTheme.colorScheme.onPrimary,
): SelectableChipColors = FilterChipDefaults.filterChipColors(
    selectedContainerColor = selectedContainer,
    selectedLabelColor = selectedContent,
    selectedLeadingIconColor = selectedContent,
)
