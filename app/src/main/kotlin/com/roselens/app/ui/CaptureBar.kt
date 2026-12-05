package com.roselens.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

enum class CaptureMode(val label: String) {
    PHOTO("Photo"),
    VIDEO("Video"),
}

private val RecordRed = Color(0xFFE5254B)

/** Photo/Video switch plus the shutter. Vertical in landscape, horizontal in portrait. */
@Composable
fun CaptureBar(
    captureMode: CaptureMode,
    recording: Boolean,
    onModeChange: (CaptureMode) -> Unit,
    onShutter: () -> Unit,
    panelVisible: Boolean,
    onTogglePanel: () -> Unit,
    landscape: Boolean,
    modifier: Modifier = Modifier,
) {
    val panelButton = @Composable { PanelButton(panelVisible, onTogglePanel) }
    val toggle = @Composable {
        // Locked while recording: switching to Photo mid-clip would orphan the recording.
        SegmentedToggle(CaptureMode.entries, captureMode, { it.label }, enabled = !recording, onModeChange)
    }
    val shutter = @Composable { Shutter(captureMode, recording, onShutter) }

    if (landscape) {
        Column(
            modifier = modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            shutter()
            toggle()
            panelButton()
        }
    } else {
        // Shutter at the true center; the switch sits at the start edge.
        Box(modifier = modifier.fillMaxWidth().padding(vertical = 12.dp)) {
            Box(modifier = Modifier.align(Alignment.CenterStart).padding(start = 16.dp)) { toggle() }
            Box(modifier = Modifier.align(Alignment.Center)) { shutter() }
            Box(modifier = Modifier.align(Alignment.CenterEnd).padding(end = 16.dp)) { panelButton() }
        }
    }
}

/** Hides or shows the control panel so the camera view can fill the screen. */
@Composable
private fun PanelButton(panelVisible: Boolean, onToggle: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(role = Role.Button, onClick = onToggle)
            .semantics { contentDescription = if (panelVisible) "Hide controls" else "Show controls" },
    ) {
        Text(
            text = if (panelVisible) "▾ Hide" else "▴ Controls",
            color = Plum,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
        )
    }
}

/** Pill with one selectable segment per option, in the brand style. */
@Composable
fun <T> SegmentedToggle(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    enabled: Boolean = true,
    onChange: (T) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Row(modifier = Modifier.padding(4.dp)) {
            options.forEach { m ->
                val isSelected = m == selected
                Text(
                    text = label(m),
                    color = Plum.copy(alpha = if (enabled || isSelected) 1f else 0.45f),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                        .clickable(enabled = enabled && !isSelected, role = Role.Tab) { onChange(m) }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun Shutter(captureMode: CaptureMode, recording: Boolean, onClick: () -> Unit) {
    val description = when {
        recording -> "Stop recording"
        captureMode == CaptureMode.PHOTO -> "Take photo"
        else -> "Start recording"
    }
    Box(
        modifier = Modifier
            .size(76.dp)
            .border(4.dp, Color.White, CircleShape)
            .padding(7.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        val inner = Modifier
            .size(if (recording) 30.dp else 62.dp)
            .background(
                color = when {
                    recording || captureMode == CaptureMode.VIDEO -> RecordRed
                    else -> MaterialTheme.colorScheme.primary
                },
                shape = if (recording) RoundedCornerShape(8.dp) else CircleShape,
            )
        Box(modifier = inner)
    }
}

/** "● 0:07" pill shown at the top while recording. */
@Composable
fun RecordingBadge(elapsed: String, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, shape = RoundedCornerShape(16.dp), color = RecordRed) {
        Text(
            text = "●  $elapsed",
            color = Color.White,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
        )
    }
}

/** Short confirmation or error message. */
@Composable
fun ToastPill(text: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primary,
        border = androidx.compose.foundation.BorderStroke(2.dp, Plum),
    ) {
        Text(
            text = text,
            color = Plum,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}
