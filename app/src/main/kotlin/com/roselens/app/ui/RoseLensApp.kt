package com.roselens.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.RenderEffect
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Surface as DisplaySurface
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import com.roselens.app.BuildConfig
import com.roselens.app.PreferenceStore
import com.roselens.app.capture.CaptureController
import com.roselens.app.capture.TapRequest
import com.roselens.app.capture.TapSample
import androidx.compose.ui.graphics.Color
import com.roselens.core.AiConfig
import com.roselens.core.AskKind
import com.roselens.core.ColorNames
import com.roselens.core.VisionAsk
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong
import com.roselens.app.render.VisionShader
import com.roselens.core.CaptureNaming
import com.roselens.core.ViewMode
import com.roselens.core.ViewPreferences
import kotlinx.coroutines.delay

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

    RoseLensTheme(mode = ViewMode.NORMAL) {
        if (granted) {
            CameraScreen()
        } else {
            PermissionPrompt(onRequest = { requestPermission.launch(Manifest.permission.CAMERA) })
        }
    }
}

@Composable
private fun CameraScreen() {
    val context = LocalContext.current
    val store = remember { PreferenceStore(context) }
    val saved = remember { store.load() }
    var viewState by remember { mutableStateOf(saved.state) }
    var viewSize by remember { mutableStateOf(IntSize.Zero) }

    var captureMode by rememberSaveable { mutableStateOf(CaptureMode.PHOTO) }
    var panelVisible by rememberSaveable { mutableStateOf(true) }
    val recordingStart = remember { mutableStateOf<Long?>(null) }
    var elapsedMillis by remember { mutableStateOf(0L) }
    val toast = remember { mutableStateOf<String?>(null) }

    // Tap-to-name: the tapped colour is read from the next frame, then sent to the model.
    val ask = remember { mutableStateOf<AskUi?>(null) }
    val nextAskId = remember { AtomicLong(0) }
    val vision = remember {
        VisionAsk(AiConfig(BuildConfig.AI_BASE_URL, BuildConfig.AI_API_KEY, BuildConfig.AI_MODEL))
    }
    // The AI needs both a key in the build and a working connection. Without it, taps
    // still name colours offline, and Object mode is hidden.
    val hasKey = BuildConfig.AI_API_KEY.isNotBlank()
    val online by rememberOnline()
    val aiAvailable = remember { mutableStateOf(false) }
    SideEffect { aiAvailable.value = hasKey && online }
    val askExecutor = remember { Executors.newSingleThreadExecutor() }
    DisposableEffect(askExecutor) { onDispose { askExecutor.shutdownNow() } }
    // Held as state objects so the long-lived capture listener reads the current value.
    val askKind = rememberSaveable { mutableStateOf(AskKind.COLOR) }
    val speakAnswers = rememberSaveable { mutableStateOf(saved.speakAnswers) }
    val speaker = remember { Speaker(context) }
    DisposableEffect(speaker) { onDispose { speaker.release() } }

    // Capture callbacks arrive on the capture thread; hop to main before touching state.
    val controller = remember {
        val main = Handler(Looper.getMainLooper())
        CaptureController(
            context,
            object : CaptureController.Listener {
                override fun onSaved(displayName: String) {
                    main.post {
                        toast.value = if (displayName.endsWith(".mp4")) {
                            "Video saved to Movies/RoseLens"
                        } else {
                            "Photo saved to Pictures/RoseLens"
                        }
                    }
                }

                override fun onSample(sample: TapSample) {
                    val useAi = aiAvailable.value
                    val local = ColorNames.nearest(sample.color)
                    main.post {
                        val current = ask.value?.takeIf { it.id == sample.id } ?: return@post
                        ask.value = current.copy(color = sample.color, local = local, thinking = useAi)
                        // Offline, the colour name is the whole answer, so say it.
                        if (!useAi && sample.kind == AskKind.COLOR && speakAnswers.value) speaker.say(local.label)
                    }
                    if (!useAi) return
                    if (BuildConfig.DEBUG) {
                        // What the model saw, for checking the tap mapping: adb pull it from the app cache.
                        runCatching { java.io.File(context.cacheDir, "last_ask.jpg").writeBytes(sample.jpeg) }
                    }
                    askExecutor.execute {
                        val t0 = System.nanoTime()
                        val result = runCatching { vision.describeTap(sample.jpeg, sample.color, sample.kind) }
                        Log.d("RoseLens", "vision ask ${(System.nanoTime() - t0) / 1_000_000} ms, ${sample.jpeg.size} bytes: $result")
                        main.post {
                            val current = ask.value?.takeIf { it.id == sample.id } ?: return@post
                            result.onSuccess { if (speakAnswers.value) speaker.say(it.answer) }
                            ask.value = result.fold(
                                { current.copy(thinking = false, result = it) },
                                { current.copy(thinking = false, error = it.message ?: "AI request failed") },
                            )
                        }
                    }
                }

                override fun onError(message: String) {
                    main.post {
                        toast.value = message
                        recordingStart.value = null
                    }
                }
            },
        )
    }
    DisposableEffect(controller) { onDispose { controller.release() } }
    SideEffect { controller.updateState(viewState) }

    // Frames must be upright for the current screen orientation.
    val view = LocalView.current
    val orientation = LocalConfiguration.current.orientation
    LaunchedEffect(orientation) {
        controller.setDisplayRotation(view.display?.rotation ?: DisplaySurface.ROTATION_0)
    }

    // Leaving the app ends a recording cleanly instead of losing the file.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, controller) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && recordingStart.value != null) {
                controller.stopRecording()
                recordingStart.value = null
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(viewState.deficiency, viewState.focus, aiAvailable.value) {
        when {
            !aiAvailable.value -> askKind.value = AskKind.COLOR
            viewState.focus != null && viewState.deficiency == null -> askKind.value = AskKind.OBJECT
            viewState.deficiency != null && viewState.focus == null -> askKind.value = AskKind.COLOR
        }
    }

    // Remember the settings. The short wait means a slider drag is saved once, not per step.
    LaunchedEffect(viewState, speakAnswers.value) {
        delay(300)
        store.save(ViewPreferences(viewState, speakAnswers.value))
    }

    val recording = recordingStart.value != null
    LaunchedEffect(recordingStart.value) {
        val start = recordingStart.value ?: return@LaunchedEffect
        while (true) {
            elapsedMillis = System.currentTimeMillis() - start
            delay(250)
        }
    }
    LaunchedEffect(toast.value) {
        val shown = toast.value ?: return@LaunchedEffect
        delay(3000)
        if (toast.value == shown) toast.value = null
    }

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

    // The controls take on the same colour change as the camera, so the whole screen shows
    // the simulated (or corrected) view. Colour only: blurring the controls would break them.
    val uiShader = remember { VisionShader.createShader() }
    val uiEffect = remember(viewState, viewSize) {
        if (viewSize.width == 0 || viewState.mode == ViewMode.NORMAL || viewState.deficiency == null) {
            null
        } else {
            VisionShader.configure(
                uiShader, viewState, viewSize.width.toFloat(), viewSize.height.toFloat(), uiLayer = true,
            )
            RenderEffect.createRuntimeShaderEffect(uiShader, "content").asComposeRenderEffect()
        }
    }

    val onShutter: () -> Unit = {
        when {
            captureMode == CaptureMode.PHOTO -> controller.takePhoto()
            recording -> {
                controller.stopRecording()
                recordingStart.value = null
            }
            else -> {
                controller.startRecording()
                recordingStart.value = System.currentTimeMillis()
                elapsedMillis = 0L
            }
        }
    }

    RoseLensTheme(mode = viewState.mode) {
        Box(modifier = Modifier.fillMaxSize()) {
            CameraPreview(
                modifier = Modifier.onSizeChanged { viewSize = it },
                renderEffect = renderEffect,
                analysis = controller.imageAnalysis,
            )

            // Tap anywhere on the camera image to name the colour there. Controls on
            // top consume their own taps, so only taps on bare camera image land here.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures { pos ->
                            val id = nextAskId.incrementAndGet()
                            val kind = askKind.value
                            speaker.stop()
                            ask.value = AskUi(id, kind, pos.x, pos.y)
                            controller.requestSample(
                                TapRequest(id, pos.x, pos.y, size.width, size.height, kind),
                            )
                        }
                    },
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { this.renderEffect = uiEffect },
            ) {
                ask.value?.let { TapMarker(it) }

                if (viewState.mode == ViewMode.COMPARISON) {
                    SplitDivider(
                        state = viewState,
                        viewSize = viewSize,
                        onChange = { viewState = it },
                    )
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .statusBarsPadding()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primary,
                        border = BorderStroke(2.dp, Plum),
                    ) {
                        Text(
                            text = "RoséLens",
                            color = Plum,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                    // What a tap on the camera asks, and whether the answer is spoken.
                    Text(
                        text = "Tap to name",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                    )
                    if (aiAvailable.value) {
                        SegmentedToggle(AskKind.entries, askKind.value, { it.label }) {
                            askKind.value = it
                            ask.value = null
                        }
                    }
                    SegmentedToggle(listOf(true, false), speakAnswers.value, { if (it) "Voice" else "Mute" }) {
                        speakAnswers.value = it
                        if (!it) speaker.stop()
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (recording) RecordingBadge(CaptureNaming.formatElapsed(elapsedMillis))
                    toast.value?.let { ToastPill(it) }
                    ask.value?.let {
                        AskCard(it, aiAvailable.value, onDismiss = {
                            speaker.stop()
                            ask.value = null
                        })
                    }
                }

                val landscape = viewSize.width > viewSize.height
                if (landscape) {
                    Row(
                        modifier = Modifier.align(Alignment.BottomEnd),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        CaptureBar(
                            captureMode = captureMode,
                            recording = recording,
                            onModeChange = { captureMode = it },
                            onShutter = onShutter,
                            panelVisible = panelVisible,
                            onTogglePanel = { panelVisible = !panelVisible },
                            landscape = true,
                            modifier = Modifier.navigationBarsPadding(),
                        )
                        if (panelVisible) {
                            ControlPanel(
                                state = viewState,
                                onChange = { viewState = it },
                                landscape = true,
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.align(Alignment.BottomCenter),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        CaptureBar(
                            captureMode = captureMode,
                            recording = recording,
                            onModeChange = { captureMode = it },
                            onShutter = onShutter,
                            panelVisible = panelVisible,
                            onTogglePanel = { panelVisible = !panelVisible },
                            landscape = false,
                            // The panel pads for the navigation bar itself; without it the bar must.
                            modifier = if (panelVisible) Modifier else Modifier.navigationBarsPadding(),
                        )
                        if (panelVisible) {
                            ControlPanel(
                                state = viewState,
                                onChange = { viewState = it },
                                landscape = false,
                            )
                        }
                    }
                }
            }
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
        Text(
            text = CAMERA_DISCLOSURE,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = 12.dp).widthIn(max = 480.dp),
        )
        Button(
            onClick = onRequest,
            modifier = Modifier.padding(top = 16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = BrandPink, contentColor = Plum),
            border = BorderStroke(2.dp, Plum),
        ) {
            Text("Allow camera")
        }
        AboutButton()
    }
}
