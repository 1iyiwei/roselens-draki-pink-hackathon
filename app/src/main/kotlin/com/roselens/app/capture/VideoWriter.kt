package com.roselens.app.capture

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaRecorder
import android.os.ParcelFileDescriptor
import com.roselens.core.MediaKind
import com.roselens.core.ViewState

/**
 * Records processed frames to an MP4 (video only, no audio). The output size is
 * fixed when recording starts; later frames are scaled to fit it.
 *
 * Not thread-safe: use [start], [writeFrame] and [stop] from one thread.
 */
class VideoWriter(private val context: Context, private val output: MediaStoreOutput) {
    private var recorder: MediaRecorder? = null
    private var renderer: OffscreenRenderer? = null
    private var entry: MediaStoreOutput.Entry? = null
    private var descriptor: ParcelFileDescriptor? = null
    private var frames = 0

    val isRecording: Boolean get() = recorder != null

    /** [width] x [height] must already be upright and even. */
    fun start(width: Int, height: Int, state: ViewState) {
        check(!isRecording) { "Already recording" }
        val e = output.create(MediaKind.VIDEO, state)
        val fd = output.openForWrite(e)
        val r = MediaRecorder(context)
        try {
            r.setVideoSource(MediaRecorder.VideoSource.SURFACE)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setVideoEncoder(MediaRecorder.VideoEncoder.H264)
            r.setVideoSize(width, height)
            r.setVideoFrameRate(30)
            r.setVideoEncodingBitRate(10_000_000)
            r.setOutputFile(fd.fileDescriptor)
            r.prepare()
            renderer = OffscreenRenderer(r.surface, width, height)
            r.start()
        } catch (t: Throwable) {
            renderer?.close(); renderer = null
            runCatching { r.release() }
            runCatching { fd.close() }
            e.discard()
            throw t
        }
        recorder = r
        entry = e
        descriptor = fd
        frames = 0
    }

    fun writeFrame(frame: Bitmap, rotationDegrees: Int, state: ViewState) {
        val rend = renderer ?: return
        rend.render(frame, rotationDegrees, state)
        frames++
    }

    /** Finishes the file and returns its name, or null if nothing usable was recorded. */
    fun stop(): String? {
        val r = recorder ?: return null
        val e = entry
        var saved = frames > 0
        try {
            r.stop()
        } catch (_: RuntimeException) {
            saved = false // MediaRecorder throws if it never received a frame
        } finally {
            renderer?.close()
            runCatching { r.release() }
            runCatching { descriptor?.close() }
            recorder = null; renderer = null; descriptor = null; entry = null
        }
        return if (saved && e != null) {
            e.publish()
            e.displayName
        } else {
            e?.discard()
            null
        }
    }
}
