package com.roselens.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.roselens.core.ViewMode

private val Blush = Color(0xFFFFD9E8)
private val BlushSurface = Color(0xFFFFF0F6)
private val Plum = Color(0xFF4A0E2E)

/** Accent shifts per mode so the chrome reads as part of the camera view. */
fun accentFor(mode: ViewMode): Color = when (mode) {
    ViewMode.NORMAL -> Color(0xFFE0437F)      // rose
    ViewMode.SIMULATION -> Color(0xFFC2185B)  // deep magenta
    ViewMode.CORRECTION -> Color(0xFFFF4F9A)  // bright pink
    ViewMode.COMPARISON -> Color(0xFF9C1B66)  // plum-magenta
}

@Composable
fun RoseLensTheme(mode: ViewMode, content: @Composable () -> Unit) {
    val accent = accentFor(mode)
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = accent,
            onPrimary = Color.White,
            primaryContainer = Blush,
            onPrimaryContainer = Plum,
            secondary = accent,
            onSecondary = Color.White,
            secondaryContainer = Blush,
            onSecondaryContainer = Plum,
            surface = BlushSurface,
            onSurface = Plum,
            background = BlushSurface,
            onBackground = Plum,
            surfaceVariant = Blush,
            onSurfaceVariant = Plum,
        ),
        content = content,
    )
}
