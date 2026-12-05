package com.roselens.app.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.roselens.app.render.VisionShader
import com.roselens.core.ViewState

@Composable
fun RoseLensApp() {
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val requestPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted = it }

    RoseLensTheme(mode = com.roselens.core.ViewMode.NORMAL) {
        if (granted) {
            CameraScreen()
        } else {
            PermissionPrompt(onRequest = { requestPermission.launch(Manifest.permission.CAMERA) })
        }
    }
}

@Composable
private fun CameraScreen() {
    var viewState by remember { mutableStateOf(ViewState()) }
    var viewSize by remember { mutableStateOf(IntSize.Zero) }

    // One shader instance; uniforms are rewritten on each state change.
    val shader = remember { VisionShader.createShader() }
    val renderEffect = remember(viewState, viewSize) {
        if (viewSize.width == 0) {
            null
        } else {
            VisionShader.configure(shader, viewState, viewSize.width.toFloat(), viewSize.height.toFloat())
            VisionShader.renderEffectFor(shader, viewState.mode)
        }
    }

    RoseLensTheme(mode = viewState.mode) {
        Box(modifier = Modifier.fillMaxSize()) {
            CameraPreview(
                modifier = Modifier.onSizeChanged { viewSize = it },
                renderEffect = renderEffect,
            )

            if (viewState.mode == com.roselens.core.ViewMode.COMPARISON) {
                SplitDivider(
                    state = viewState,
                    viewSize = viewSize,
                    onChange = { viewState = it },
                )
            }

            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(16.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primary,
            ) {
                Text(
                    text = "RoséLens",
                    color = androidx.compose.ui.graphics.Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }

            val landscape = viewSize.width > viewSize.height
            ControlPanel(
                state = viewState,
                onChange = { viewState = it },
                landscape = landscape,
                modifier = Modifier.align(if (landscape) Alignment.BottomEnd else Alignment.BottomCenter),
            )
        }
    }
}

@Composable
private fun PermissionPrompt(onRequest: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "RoséLens needs the camera",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Button(onClick = onRequest, modifier = Modifier.padding(top = 16.dp)) {
            Text("Allow camera")
        }
    }
}
