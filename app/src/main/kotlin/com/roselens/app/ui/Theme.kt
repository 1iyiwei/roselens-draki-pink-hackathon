package com.roselens.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.roselens.core.ViewMode

/** Official sponsor pink, #FFBAFF. */
val BrandPink = Color(0xFFFFBAFF)

/** Deep plum for text and outlines on pink; contrasts strongly with [BrandPink]. */
val Plum = Color(0xFF4A0E4E)

private val PanelSurface = Color(0xFFFFF1FF)

/**
 * Accent per mode. All stay in the sponsor-pink family and shift hue slightly,
 * so the chrome reads as part of each mode without leaving the brand.
 */
fun accentFor(mode: ViewMode): Color = when (mode) {
    ViewMode.NORMAL -> BrandPink                // #FFBAFF, the sponsor color itself
    ViewMode.SIMULATION -> Color(0xFFE5A8FF)    // cooler, lavender-pink
    ViewMode.CORRECTION -> Color(0xFFFFB0D8)    // warmer, rosy
    ViewMode.COMPARISON -> Color(0xFFF2A6EE)    // magenta-leaning
}

@Composable
fun RoseLensTheme(mode: ViewMode, content: @Composable () -> Unit) {
    val accent = accentFor(mode)
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = accent,
            onPrimary = Plum,
            primaryContainer = accent,
            onPrimaryContainer = Plum,
            secondary = accent,
            onSecondary = Plum,
            secondaryContainer = accent,
            onSecondaryContainer = Plum,
            surface = PanelSurface,
            onSurface = Plum,
            background = PanelSurface,
            onBackground = Plum,
            surfaceVariant = accent,
            onSurfaceVariant = Plum,
            outline = Plum.copy(alpha = 0.45f),
        ),
        content = content,
    )
}
