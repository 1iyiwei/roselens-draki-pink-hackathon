package com.roselens.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.roselens.core.AskResult
import com.roselens.core.NamedColor
import com.roselens.core.Rgb

/**
 * One "what colour is this?" question. [color] and [local] arrive from the next camera
 * frame (instant, offline); [answer] from the vision model a moment later.
 */
data class AskUi(
    val id: Long,
    val x: Float,
    val y: Float,
    val color: Rgb? = null,
    val local: NamedColor? = null,
    val thinking: Boolean = false,
    val result: AskResult? = null,
    val error: String? = null,
)

/** Ring at the tapped spot, matching the marker the model sees. */
@Composable
fun TapMarker(ask: AskUi) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val c = Offset(ask.x, ask.y)
        val r = 22.dp.toPx()
        drawCircle(Color.Black, radius = r + 3.dp.toPx(), center = c, style = Stroke(3.dp.toPx()))
        drawCircle(Color.White, radius = r, center = c, style = Stroke(2.dp.toPx()))
    }
}

/** The answer card: swatch, offline name, then the model's sentence. Tap to dismiss. */
@Composable
fun AskCard(ask: AskUi, aiEnabled: Boolean, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.widthIn(max = 420.dp).clickable(onClick = onDismiss),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(2.dp, Plum),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val swatch = ask.color?.let { Color(it.r.toFloat(), it.g.toFloat(), it.b.toFloat()) }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(swatch ?: Color.Transparent, RoundedCornerShape(10.dp))
                    .border(2.dp, Plum, RoundedCornerShape(10.dp)),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                // The model corrects for lighting, so its name leads once it arrives; the
                // raw camera reading stays as a footnote.
                Text(
                    text = ask.result?.color?.replaceFirstChar { it.uppercase() }
                        ?: ask.local?.label ?: "Reading color…",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val detail = when {
                    ask.result != null -> ask.result.answer
                    ask.error != null -> ask.error
                    ask.thinking -> "Asking AI…"
                    !aiEnabled -> "AI off: set ai.apiKey in local.properties"
                    else -> null
                }
                if (detail != null) {
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                if (ask.result?.color != null && ask.local != null) {
                    Text(
                        text = "Camera pixel: ${ask.local.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}
