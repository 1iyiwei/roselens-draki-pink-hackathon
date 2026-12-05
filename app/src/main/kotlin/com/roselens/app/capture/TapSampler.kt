package com.roselens.app.capture

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import com.roselens.core.AskKind
import com.roselens.core.ColorNames
import com.roselens.core.Rgb
import com.roselens.core.ViewMapping
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** A tap on the preview, in view pixels, waiting for the next camera frame. */
data class TapRequest(
    val id: Long,
    val x: Float,
    val y: Float,
    val viewW: Int,
    val viewH: Int,
    val kind: AskKind = AskKind.COLOR,
)

/** What the tapped spot looks like in the unfiltered frame, plus a marked crop for the model. */
class TapSample(val id: Long, val color: Rgb, val jpeg: ByteArray, val kind: AskKind)

/**
 * Reads the camera frame (before any vision filter) at a tap: the average colour of a
 * small patch, and a square crop around it with the spot ringed for the vision model.
 */
object TapSampler {
    /** Crop side as a fraction of the frame's short edge: enough context to name the object. */
    private const val CROP_FRACTION = 0.6
    /** Colour asks need little resolution; object asks may need to read small print. */
    private const val COLOR_MODEL_SIZE = 512
    private const val OBJECT_MODEL_SIZE = 1024
    private const val PATCH_FRACTION = 0.012

    fun sample(frame: Bitmap, rotationDegrees: Int, req: TapRequest): TapSample {
        val upright = if (rotationDegrees % 360 == 0) {
            frame
        } else {
            Bitmap.createBitmap(
                frame, 0, 0, frame.width, frame.height,
                Matrix().apply { postRotate(rotationDegrees.toFloat()) }, false,
            )
        }
        try {
            val w = upright.width
            val h = upright.height
            val (fx, fy) = ViewMapping.fillCenter(
                req.viewW.toDouble(), req.viewH.toDouble(), w.toDouble(), h.toDouble(),
                req.x.toDouble(), req.y.toDouble(),
            )
            val cx = fx.roundToInt()
            val cy = fy.roundToInt()

            // Average a small patch, read straight from the frame.
            val r = max(2, (min(w, h) * PATCH_FRACTION).roundToInt())
            val px0 = (cx - r).coerceAtLeast(0)
            val py0 = (cy - r).coerceAtLeast(0)
            val pw = (cx + r).coerceAtMost(w - 1) - px0 + 1
            val ph = (cy + r).coerceAtMost(h - 1) - py0 + 1
            val patch = IntArray(pw * ph)
            upright.getPixels(patch, 0, pw, px0, py0, pw, ph)
            val color = ColorNames.averagePatch(patch, pw, ph, cx - px0, cy - py0, r)

            // Square crop around the tap, shifted inward at the edges, scaled for the model.
            val side = (min(w, h) * CROP_FRACTION).roundToInt()
            val x0 = (cx - side / 2).coerceIn(0, w - side)
            val y0 = (cy - side / 2).coerceIn(0, h - side)
            val modelSize = if (req.kind == AskKind.OBJECT) OBJECT_MODEL_SIZE else COLOR_MODEL_SIZE
            val scale = min(1f, modelSize.toFloat() / side)
            val crop = Bitmap.createBitmap(
                upright, x0, y0, side, side, Matrix().apply { postScale(scale, scale) }, true,
            ).copy(Bitmap.Config.ARGB_8888, true)
            try {
                drawMarker(crop, (cx - x0) * scale, (cy - y0) * scale)
                val out = ByteArrayOutputStream()
                check(crop.compress(Bitmap.CompressFormat.JPEG, 85, out)) { "JPEG encode failed" }
                return TapSample(req.id, color, out.toByteArray(), req.kind)
            } finally {
                crop.recycle()
            }
        } finally {
            if (upright !== frame) upright.recycle()
        }
    }

    /** A black ring with a white ring inside: neutral, visible on any background. */
    private fun drawMarker(bitmap: Bitmap, x: Float, y: Float) {
        val canvas = Canvas(bitmap)
        val radius = bitmap.width * 0.05f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        paint.color = android.graphics.Color.BLACK
        paint.strokeWidth = 5f
        canvas.drawCircle(x, y, radius + 3f, paint)
        paint.color = android.graphics.Color.WHITE
        paint.strokeWidth = 2.5f
        canvas.drawCircle(x, y, radius, paint)
    }
}
