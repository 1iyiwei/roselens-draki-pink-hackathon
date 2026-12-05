package com.roselens.app.capture

import android.content.Context
import android.util.Size
import androidx.camera.core.AspectRatio
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import com.roselens.core.ViewState
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * Turns camera frames into photos and videos. Frames arrive from CameraX on a
 * background thread; most are dropped, and only frames wanted for a capture
 * are converted and rendered through the shader.
 */
class CaptureController(context: Context, private val listener: Listener) {
    private val appContext = context.applicationContext

    interface Listener {
        /** Called on the capture thread. */
        fun onSaved(displayName: String)
        fun onError(message: String)
        /** A tap requested with [requestSample] was read from a frame. */
        fun onSample(sample: TapSample) {}
    }

    private val executor: ExecutorService = Executors.newSingleThreadExecutor()
    private val output = MediaStoreOutput(appContext)
    private val photos = PhotoWriter(output)
    private val video = VideoWriter(appContext, output)

    private val photoRequested = AtomicBoolean(false)
    private val startRequested = AtomicBoolean(false)
    private val sampleRequest = AtomicReference<TapRequest?>(null)

    @Volatile
    private var latestState = ViewState()

    val imageAnalysis: ImageAnalysis = ImageAnalysis.Builder()
        .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
        .setResolutionSelector(
            ResolutionSelector.Builder()
                .setAspectRatioStrategy(
                    AspectRatioStrategy(AspectRatio.RATIO_16_9, AspectRatioStrategy.FALLBACK_RULE_AUTO),
                )
                .setResolutionStrategy(
                    ResolutionStrategy(Size(1920, 1080), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER),
                )
                .build(),
        )
        .build()
        .also { it.setAnalyzer(executor, ::onFrame) }

    /** Keep the capture path in sync with the mode and settings on screen. */
    fun updateState(state: ViewState) {
        latestState = state
    }

    /** Match frame orientation to the display. Call when the screen rotates. */
    fun setDisplayRotation(rotation: Int) {
        imageAnalysis.targetRotation = rotation
    }

    fun takePhoto() {
        photoRequested.set(true)
    }

    /** Read the colour at a tap on the preview from the next frame. Replaces any pending tap. */
    fun requestSample(request: TapRequest) {
        sampleRequest.set(request)
    }

    fun startRecording() {
        startRequested.set(true)
    }

    /**
     * Runs on the capture thread rather than waiting for the next frame, so it still
     * finalizes the file when the camera has already stopped delivering frames.
     */
    fun stopRecording() {
        startRequested.set(false)
        if (!executor.isShutdown) executor.execute { finishRecording() }
    }

    fun release() {
        imageAnalysis.clearAnalyzer()
        stopRecording()
        executor.shutdown() // queued tasks, including the finalize above, still run
    }

    private fun onFrame(proxy: ImageProxy) {
        try {
            val state = latestState
            val wantPhoto = photoRequested.getAndSet(false)
            val wantStart = startRequested.getAndSet(false)
            val wantSample = sampleRequest.getAndSet(null)

            if (!wantPhoto && !wantStart && wantSample == null && !video.isRecording) return

            val rotation = proxy.imageInfo.rotationDegrees
            val bitmap = proxy.toBitmap()
            try {
                if (wantSample != null) {
                    runCatching { TapSampler.sample(bitmap, rotation, wantSample) }
                        .onSuccess(listener::onSample)
                        .onFailure { listener.onError("Could not read the color: ${it.message}") }
                }
                if (wantPhoto) {
                    runCatching { photos.save(bitmap, rotation, state) }
                        .onSuccess(listener::onSaved)
                        .onFailure { listener.onError("Photo failed: ${it.message}") }
                }
                if (wantStart && !video.isRecording) {
                    val (w, h) = OffscreenRenderer.uprightSize(bitmap.width, bitmap.height, rotation)
                    runCatching { video.start(w and 1.inv(), h and 1.inv(), state) }
                        .onFailure { listener.onError("Recording failed: ${it.message}") }
                }
                if (video.isRecording) {
                    runCatching { video.writeFrame(bitmap, rotation, state) }
                        .onFailure {
                            finishRecording()
                            listener.onError("Recording stopped: ${it.message}")
                        }
                }
            } finally {
                bitmap.recycle()
            }
        } finally {
            proxy.close()
        }
    }

    private fun finishRecording() {
        if (!video.isRecording) return
        val name = video.stop()
        if (name != null) listener.onSaved(name) else listener.onError("Recording was too short to save")
    }
}
