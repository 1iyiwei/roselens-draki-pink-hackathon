package com.roselens.app.capture

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.HardwareRenderer
import android.graphics.Paint
import android.graphics.RenderNode
import android.view.Surface
import com.roselens.app.render.VisionShader
import com.roselens.core.ViewState
import kotlin.math.min

/**
 * Draws camera frames through [VisionShader] into any [Surface] (an ImageReader
 * for photos, a MediaRecorder input for video). Uses the same shader as the
 * live preview, so saved media matches what the user saw.
 *
 * Not thread-safe: create, render and close on one thread.
 */
class OffscreenRenderer(surface: Surface, val width: Int, val height: Int) : AutoCloseable {
    private val renderer = HardwareRenderer()
    private val node = RenderNode("roselens-capture")
    private val shader = VisionShader.createShader()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)

    init {
        node.setPosition(0, 0, width, height)
        renderer.setContentRoot(node)
        renderer.setSurface(surface)
        renderer.isOpaque = true
    }

    /**
     * Renders [frame], rotated clockwise by [rotationDegrees] so it is upright, and
     * scaled to fit the output without cropping.
     */
    fun render(frame: Bitmap, rotationDegrees: Int, state: ViewState) {
        VisionShader.configure(shader, state, width.toFloat(), height.toFloat())
        node.setRenderEffect(VisionShader.renderEffectFor(shader, state.mode))

        val quarterTurn = rotationDegrees % 180 != 0
        val shownW = if (quarterTurn) frame.height else frame.width
        val shownH = if (quarterTurn) frame.width else frame.height
        val scale = min(width.toFloat() / shownW, height.toFloat() / shownH)

        val canvas = node.beginRecording(width, height)
        try {
            canvas.drawColor(Color.BLACK)
            canvas.translate(width / 2f, height / 2f)
            canvas.rotate(rotationDegrees.toFloat())
            canvas.scale(scale, scale)
            canvas.drawBitmap(frame, -frame.width / 2f, -frame.height / 2f, paint)
        } finally {
            node.endRecording()
        }
        renderer.createRenderRequest().setWaitForPresent(true).syncAndDraw()
    }

    override fun close() {
        renderer.destroy()
        node.discardDisplayList()
    }

    companion object {
        /** Output size for a frame of [frameW] x [frameH] after rotation. */
        fun uprightSize(frameW: Int, frameH: Int, rotationDegrees: Int): Pair<Int, Int> =
            if (rotationDegrees % 180 != 0) frameH to frameW else frameW to frameH
    }
}
