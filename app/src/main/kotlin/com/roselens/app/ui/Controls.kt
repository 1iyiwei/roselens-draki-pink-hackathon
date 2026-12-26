package com.roselens.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.roselens.core.CorrectionSettings
import com.roselens.core.FocusDeficiency
import com.roselens.core.ViewMode
import com.roselens.core.ViewState
import com.roselens.core.VisionDeficiency
import com.roselens.core.colorDescription
import com.roselens.core.colorLabel
import com.roselens.core.focusDescription
import com.roselens.core.focusLabel
import com.roselens.core.hasCondition
import kotlin.math.roundToInt

/** Filter chip in the brand style: pink fill and a heavy plum outline when selected. */
@Composable
private fun PinkChip(selected: Boolean, onClick: () -> Unit, label: String) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = Plum,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = MaterialTheme.colorScheme.outline,
            selectedBorderColor = Plum,
            borderWidth = 1.dp,
            selectedBorderWidth = 2.5.dp,
        ),
    )
}

private val ModeLabels = mapOf(
    ViewMode.NORMAL to "Normal",
    ViewMode.SIMULATION to "Simulate",
    ViewMode.CORRECTION to "Correct",
    ViewMode.COMPARISON to "Compare",
)

/**
 * Control panel: mode, condition rows, a plain-words caption, and optional
 * adjustment sliders. In landscape it becomes a side panel so it doesn't cover
 * the short dimension of the camera view.
 */
@Composable
fun ControlPanel(
    state: ViewState,
    onChange: (ViewState) -> Unit,
    landscape: Boolean,
    modifier: Modifier = Modifier,
) {
    var showAdjust by rememberSaveable { mutableStateOf(false) }

    val hasCorrection = state.mode == ViewMode.CORRECTION || state.mode == ViewMode.COMPARISON
    val adjustable = hasCorrection

    // Colour severity changes both the simulation and the correction. Focus severity
    // only changes the blur, which only Simulate and Compare show.
    val colorHasSeverity = state.deficiency?.supportsSeverity == true
    val focusHasSeverity = state.focus != null &&
        (state.mode == ViewMode.SIMULATION || state.mode == ViewMode.COMPARISON)

    val shape = if (landscape) {
        RoundedCornerShape(topStart = 24.dp)
    } else {
        RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    }
    val sizing = if (landscape) {
        modifier.width(380.dp)
    } else {
        modifier.fillMaxWidth().heightIn(max = 500.dp)
    }
    val insets = if (landscape) Modifier.safeDrawingPadding() else Modifier.navigationBarsPadding()

    Surface(
        modifier = sizing,
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = insets
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ChipRow {
                ViewMode.entries.forEach { mode ->
                    PinkChip(
                        selected = state.mode == mode,
                        onClick = { onChange(state.copy(mode = mode)) },
                        label = ModeLabels.getValue(mode),
                    )
                }
            }

            if (state.mode != ViewMode.NORMAL) {
                // The two groups are independent: pick one from each, either, or neither.
                // Tapping the selected chip clears that group.
                RowLabel("Color vision")
                ChipRow {
                    VisionDeficiency.entries.forEach { d ->
                        PinkChip(
                            selected = state.deficiency == d,
                            onClick = {
                                onChange(state.copy(deficiency = if (state.deficiency == d) null else d))
                            },
                            label = d.label,
                        )
                    }
                }
                state.colorLabel?.let { name ->
                    ConditionBlock(
                        name = name,
                        description = state.colorDescription.orEmpty(),
                        sliderLabel = if (colorHasSeverity) "Severity" else null,
                        sliderValue = state.colorSeverity,
                        onSlider = { onChange(state.copy(colorSeverity = it)) },
                    )
                }

                RowLabel("Focus")
                ChipRow {
                    FocusDeficiency.entries.forEach { f ->
                        PinkChip(
                            selected = state.focus == f,
                            onClick = { onChange(state.copy(focus = if (state.focus == f) null else f)) },
                            label = f.label,
                        )
                    }
                    if (adjustable) {
                        PinkChip(
                            selected = showAdjust,
                            onClick = { showAdjust = !showAdjust },
                            label = "Adjust",
                        )
                    }
                }
                state.focusLabel?.let { name ->
                    ConditionBlock(
                        name = name,
                        description = state.focusDescription.orEmpty(),
                        sliderLabel = if (focusHasSeverity) "Blur strength" else null,
                        sliderValue = state.focusSeverity,
                        onSlider = { onChange(state.copy(focusSeverity = it)) },
                    )
                }

                if (!state.hasCondition) {
                    Text(
                        text = "Pick a color vision condition, a focus condition, or both together.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            if (adjustable && showAdjust) {
                if (state.deficiency != null) {
                    AdjustmentSlider(
                        label = "Correction strength",
                        value = state.settings.strength,
                        range = CorrectionSettings.STRENGTH_RANGE,
                        onValue = { onChange(state.copy(settings = state.settings.copy(strength = it))) },
                    )
                }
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
                // Adjustments are remembered between launches, so there must be a way back.
                TextButton(
                    onClick = { onChange(state.copy(settings = CorrectionSettings.DEFAULT)) },
                    enabled = state.settings != CorrectionSettings.DEFAULT,
                    colors = ButtonDefaults.textButtonColors(contentColor = Plum),
                ) { Text("Reset adjustments") }
            }

            AboutButton()
        }
    }
}

@Composable
private fun RowLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
    )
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

/** A selected condition: its name, an optional severity slider, and a plain-words description. */
@Composable
private fun ConditionBlock(
    name: String,
    description: String,
    sliderLabel: String?,
    sliderValue: Double,
    onSlider: (Double) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = name,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (sliderLabel != null) PercentSlider(sliderLabel, sliderValue, onSlider)
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun PercentSlider(label: String, value: Double, onValue: (Double) -> Unit) {
    Column {
        Text(
            text = "$label  ${(value * 100).roundToInt()}%",
            style = MaterialTheme.typography.labelLarge,
        )
        Slider(
            value = value.toFloat(),
            onValueChange = { onValue(it.toDouble()) },
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(
                thumbColor = Plum,
                activeTrackColor = Plum,
                inactiveTrackColor = MaterialTheme.colorScheme.primary,
            ),
        )
    }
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
            colors = SliderDefaults.colors(
                thumbColor = Plum,
                activeTrackColor = Plum,
                inactiveTrackColor = MaterialTheme.colorScheme.primary,
            ),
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
    grabWidth: Dp = 72.dp,
) {
    if (viewSize.width == 0) return

    // The drag callback outlives a single composition, so it must read the latest
    // state and callback instead of the values captured when it was created.
    val latestState by rememberUpdatedState(state)
    val latestOnChange by rememberUpdatedState(onChange)

    val accent = MaterialTheme.colorScheme.primary
    val density = LocalDensity.current
    val grabWidthPx = with(density) { grabWidth.toPx() }
    val lineWidthPx = with(density) { 3.dp.toPx() }
    val lineX = viewSize.width * state.splitPosition.toFloat()

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                color = Color.White,
                topLeft = Offset(lineX - lineWidthPx / 2, 0f),
                size = Size(lineWidthPx, size.height),
            )
        }
        Box(
            modifier = Modifier
                .offset { IntOffset((lineX - grabWidthPx / 2).roundToInt(), 0) }
                .width(grabWidth)
                .fillMaxHeight()
                .pointerInput(viewSize.width) {
                    detectHorizontalDragGestures { change, dragAmount ->
                        change.consume()
                        val s = latestState
                        val next = (s.splitPosition + dragAmount / viewSize.width).coerceIn(0.0, 1.0)
                        latestOnChange(s.copy(splitPosition = next))
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .border(2.5.dp, Plum, CircleShape)
                    .background(accent, CircleShape),
            ) {
                Text(
                    text = "⇆",
                    color = Plum,
                    fontSize = 20.sp,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }
    }
}
