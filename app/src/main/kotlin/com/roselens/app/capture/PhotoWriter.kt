package com.roselens.app.capture

import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.HardwareBuffer
import android.media.ImageReader
import com.roselens.core.MediaKind
import com.roselens.core.ViewState

/** Renders one frame through the shader at full frame resolution and saves it as a JPEG. */
class PhotoWriter(private val output: MediaStoreOutput) {

    /** Returns the saved file's display name. Must run on the thread that owns [frame]. */
    fun save(frame: Bitmap, rotationDegrees: Int, state: ViewState): String {
        val (w, h) = OffscreenRenderer.uprightSize(frame.width, frame.height, rotationDegrees)
        val rendered = renderToBitmap(frame, rotationDegrees, state, w, h)
        val entry = output.create(MediaKind.PHOTO, state)
        try {
            output.openOutputStream(entry).use { out ->
                check(rendered.compress(Bitmap.CompressFormat.JPEG, 95, out)) { "JPEG encode failed" }
            }
            entry.publish()
        } catch (t: Throwable) {
            entry.discard()
            throw t
        } finally {
            rendered.recycle()
        }
        return entry.displayName
    }

    /** Renders [frame] through the shader into a new bitmap at upright frame size. */
    fun renderToBitmap(
        frame: Bitmap,
        rotationDegrees: Int,
        state: ViewState,
        w: Int,
        h: Int,
    ): Bitmap {
        val reader = ImageReader.newInstance(
            w, h, PixelFormat.RGBA_8888, 2,
            HardwareBuffer.USAGE_GPU_COLOR_OUTPUT or HardwareBuffer.USAGE_CPU_READ_OFTEN,
        )
        try {
            OffscreenRenderer(reader.surface, w, h).use { it.render(frame, rotationDegrees, state) }

            // The buffer is queued by the time render() returns, but give the
            // consumer a few tries before giving up.
            var image = reader.acquireLatestImage()
            var tries = 0
            while (image == null && tries++ < 20) {
                Thread.sleep(10)
                image = reader.acquireLatestImage()
            }
            checkNotNull(image) { "Renderer produced no image" }
            image.use {
                val plane = it.planes[0]
                val pixelStride = plane.pixelStride
                val padded = Bitmap.createBitmap(plane.rowStride / pixelStride, h, Bitmap.Config.ARGB_8888)
                padded.copyPixelsFromBuffer(plane.buffer)
                if (padded.width == w) return padded
                return Bitmap.createBitmap(padded, 0, 0, w, h).also { padded.recycle() }
            }
        } finally {
            reader.close()
        }
    }
}
