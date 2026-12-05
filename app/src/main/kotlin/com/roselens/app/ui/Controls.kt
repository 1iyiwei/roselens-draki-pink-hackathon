package com.roselens.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.roselens.core.CorrectionSettings
import com.roselens.core.ViewMode
import com.roselens.core.ViewState
import com.roselens.core.VisionDeficiency
import kotlin.math.roundToInt

@Composable
private fun chipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = MaterialTheme.colorScheme.primary,
    selectedLabelColor = Color.White,
)

private val ModeLabels = mapOf(
    ViewMode.NORMAL to "Normal",
    ViewMode.SIMULATION to "Simulate",
    ViewMode.CORRECTION to "Correct",
    ViewMode.COMPARISON to "Compare",
)

/** Bottom panel: mode, deficiency, and (when relevant) adjustment sliders. */
@Composable
fun ControlPanel(
    state: ViewState,
    onChange: (ViewState) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showAdjust by rememberSaveable { mutableStateOf(false) }
    val adjustable = state.mode == ViewMode.CORRECTION || state.mode == ViewMode.COMPARISON

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
    ) {
        Column(
            modifier = Modifier.navigationBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ChipRow {
                ViewMode.entries.forEach { mode ->
                    FilterChip(
                        selected = state.mode == mode,
                        onClick = { onChange(state.copy(mode = mode)) },
                        label = { Text(ModeLabels.getValue(mode)) },
                        colors = chipColors(),
                    )
                }
            }

            if (state.mode != ViewMode.NORMAL) {
                ChipRow {
                    VisionDeficiency.entries.forEach { d ->
                        FilterChip(
                            selected = state.deficiency == d,
                            onClick = { onChange(state.copy(deficiency = d)) },
                            label = { Text(d.label) },
                            colors = chipColors(),
                        )
                    }
                    if (adjustable) {
                        FilterChip(
                            selected = showAdjust,
                            onClick = { showAdjust = !showAdjust },
                            label = { Text("Adjust") },
                            colors = chipColors(),
                        )
                    }
                }
            }

            if (adjustable && showAdjust) {
                AdjustmentSlider(
                    label = "Contrast",
                    value = state.settings.contrast,
                    range = CorrectionSettings.CONTRAST_RANGE,
                    onValue = { onChange(state.copy(settings = state.settings.copy(contrast = it))) },
                )
                AdjustmentSlider(
                    label = "Brightness",
                    value = state.settings.brightness,
                    range = CorrectionSettings.BRIGHTNESS_RANGE,
                    onValue = { onChange(state.copy(settings = state.settings.copy(brightness = it))) },
                )
                AdjustmentSlider(
                    label = "Saturation",
                    value = state.settings.saturation,
                    range = CorrectionSettings.SATURATION_RANGE,
                    onValue = { onChange(state.copy(settings = state.settings.copy(saturation = it))) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) { content() }
}

@Composable
private fun AdjustmentSlider(
    label: String,
    value: Double,
    range: ClosedFloatingPointRange<Double>,
    onValue: (Double) -> Unit,
) {
    Column {
        Text(
            text = "$label  ${"%.2f".format(value)}",
            style = MaterialTheme.typography.labelLarge,
        )
        Slider(
            value = value.toFloat(),
            onValueChange = { onValue(it.toDouble()) },
            valueRange = range.start.toFloat()..range.endInclusive.toFloat(),
        )
    }
}

/**
 * Vertical divider for Comparison mode. Only the strip around the handle takes
 * touches, so the rest of the camera view stays live underneath.
 */
@Composable
fun SplitDivider(
    state: ViewState,
    viewSize: IntSize,
    onChange: (ViewState) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (viewSize.width == 0) return
    val accent = MaterialTheme.colorScheme.primary
    val handleWidthPx = 48f
    val lineX = viewSize.width * state.splitPosition.toFloat()

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                color = Color.White,
                topLeft = Offset(lineX - 1.5f, 0f),
                size = androidx.compose.ui.geometry.Size(3f, size.height),
            )
        }
        Box(
            modifier = Modifier
                .offset { IntOffset((lineX - handleWidthPx / 2).roundToInt(), 0) }
                .width(handleWidthPx.dp)
                .fillMaxHeight()
                .pointerInput(viewSize.width) {
                    detectHorizontalDragGestures { _, dragAmount ->
                        val next = (state.splitPosition + dragAmount / viewSize.width)
                            .coerceIn(0.0, 1.0)
                        onChange(state.copy(splitPosition = next))
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(accent, RoundedCornerShape(18.dp)),
            ) {
                Text(
                    text = "⇆",
                    color = Color.White,
                    fontSize = 18.sp,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }
    }
}
