package com.roselens.app

import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.platform.app.InstrumentationRegistry
import com.roselens.app.capture.MediaStoreOutput
import com.roselens.app.capture.PhotoWriter
import com.roselens.core.CorrectionSettings
import com.roselens.core.FocusDeficiency
import com.roselens.core.Rgb
import com.roselens.core.ViewMode
import com.roselens.core.ViewState
import com.roselens.core.VisionDeficiency
import com.roselens.core.VisionMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Runs the real GPU shader on the device (through the same path as photos) and checks
 * it against the Kotlin reference and against the intended near/far focus behaviour.
 */
class ShaderRenderingTest {
    private val writer by lazy {
        PhotoWriter(MediaStoreOutput(InstrumentationRegistry.getInstrumentation().targetContext))
    }

    private fun render(frame: Bitmap, state: ViewState): Bitmap =
        writer.renderToBitmap(frame, 0, state, frame.width, frame.height)

    // ---- Colour: GPU matches the Kotlin reference ----------------------------

    private val swatches = listOf(
        Rgb(1.0, 0.0, 0.0), Rgb(0.0, 1.0, 0.0), Rgb(0.0, 0.0, 1.0), Rgb(1.0, 0.73, 1.0),
        Rgb(0.8, 0.3, 0.4), Rgb(0.3, 0.6, 0.3), Rgb(0.6, 0.4, 0.2), Rgb(0.2, 0.3, 0.7),
        Rgb(0.5, 0.5, 0.5), Rgb(0.9, 0.9, 0.2), Rgb(0.1, 0.1, 0.1), Rgb(0.95, 0.95, 0.95),
    )

    /** Frame of 24x24 solid swatches in a row, so each can be sampled at its center. */
    private fun swatchFrame(): Bitmap {
        val size = 24
        val bmp = Bitmap.createBitmap(size * swatches.size, size, Bitmap.Config.ARGB_8888)
        swatches.forEachIndexed { i, c ->
            val color = Color.rgb(
                (c.r * 255).roundToInt(), (c.g * 255).roundToInt(), (c.b * 255).roundToInt(),
            )
            for (x in 0 until size) for (y in 0 until size) bmp.setPixel(i * size + x, y, color)
        }
        return bmp
    }

    private fun assertMatches(out: Bitmap, expected: (Rgb) -> Rgb, label: String) {
        swatches.forEachIndexed { i, c ->
            val px = out.getPixel(i * 24 + 12, 12)
            val want = expected(c)
            val got = intArrayOf(Color.red(px), Color.green(px), Color.blue(px))
            val exp = intArrayOf(
                (want.r * 255).roundToInt(), (want.g * 255).roundToInt(), (want.b * 255).roundToInt(),
            )
            for (ch in 0..2) {
                assertTrue(
                    "$label swatch $i channel $ch: gpu=${got[ch]} cpu=${exp[ch]}",
                    abs(got[ch] - exp[ch]) <= 3,
                )
            }
        }
    }

    @Test
    fun simulationMatchesReferenceForEveryType() {
        for (d in VisionDeficiency.entries) for (sev in listOf(1.0, 0.6)) {
            val state = ViewState(mode = ViewMode.SIMULATION, deficiency = d, colorSeverity = sev)
            assertMatches(render(swatchFrame(), state), { VisionMath.simulate(it, d, sev) }, "${d.label}@$sev simulate")
        }
    }

    @Test
    fun correctionMatchesReferenceForEveryType() {
        val settings = CorrectionSettings(contrast = 1.1, brightness = 0.02, saturation = 1.2, strength = 0.9)
        for (d in VisionDeficiency.entries) {
            val state = ViewState(mode = ViewMode.CORRECTION, deficiency = d, colorSeverity = 0.8, settings = settings)
            assertMatches(
                render(swatchFrame(), state),
                { VisionMath.correct(it, d, 0.8, settings) },
                "${d.label} correct",
            )
        }
    }

    @Test
    fun normalModeLeavesColorsAlone() {
        assertMatches(render(swatchFrame(), ViewState()), { it }, "normal")
    }

    // ---- Focus: blur lands on the right part of the frame --------------------

    /** Fine black and white checkerboard; its local contrast drops wherever it is blurred. */
    private fun checkerboard(w: Int = 240, h: Int = 480, cell: Int = 3): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        for (y in 0 until h) for (x in 0 until w) {
            val white = ((x / cell) + (y / cell)) % 2 == 0
            bmp.setPixel(x, y, if (white) Color.WHITE else Color.BLACK)
        }
        return bmp
    }

    /** Mean absolute horizontal gradient of the green channel over rows [y0, y1). */
    private fun sharpness(bmp: Bitmap, y0: Int, y1: Int): Double {
        var sum = 0.0
        var n = 0
        for (y in y0 until y1) for (x in 8 until bmp.width - 9) {
            sum += abs(Color.green(bmp.getPixel(x + 1, y)) - Color.green(bmp.getPixel(x, y)))
            n++
        }
        return sum / n
    }

    private fun bands(bmp: Bitmap): Pair<Double, Double> {
        val h = bmp.height
        val top = sharpness(bmp, (h * 0.02).toInt(), (h * 0.12).toInt())      // far
        val bottom = sharpness(bmp, (h * 0.88).toInt(), (h * 0.98).toInt())   // near
        return top to bottom
    }

    private fun focusState(f: FocusDeficiency, severity: Double = 1.0) =
        ViewState(mode = ViewMode.SIMULATION, focus = f, focusSeverity = severity)

    @Test
    fun unblurredCheckerboardIsSharpEverywhere() {
        val (top, bottom) = bands(render(checkerboard(), ViewState()))
        assertTrue("top=$top", top > 30)
        assertTrue("bottom=$bottom", bottom > 30)
    }

    @Test
    fun hyperopiaBlursNearThingsAtTheBottomMoreThanFarThingsAtTheTop() {
        val (top, bottom) = bands(render(checkerboard(), focusState(FocusDeficiency.HYPEROPIA)))
        assertTrue("near (bottom) should be blurrier: top=$top bottom=$bottom", top > bottom * 2)
    }

    @Test
    fun presbyopiaBlursNearThingsAndLeavesTheDistanceSharp() {
        val sharp = bands(render(checkerboard(), ViewState())).first
        val (top, bottom) = bands(render(checkerboard(), focusState(FocusDeficiency.PRESBYOPIA)))
        assertTrue("distance should stay sharp: top=$top sharp=$sharp", top > sharp * 0.9)
        assertTrue("near should blur: bottom=$bottom", bottom < sharp * 0.4)
    }

    @Test
    fun myopiaBlursFarThingsAtTheTopAndLeavesNearThingsSharp() {
        val sharp = bands(render(checkerboard(), ViewState())).first
        val (top, bottom) = bands(render(checkerboard(), focusState(FocusDeficiency.MYOPIA)))
        assertTrue("near should stay sharp: bottom=$bottom sharp=$sharp", bottom > sharp * 0.9)
        assertTrue("far should blur: top=$top", top < sharp * 0.4)
    }

    @Test
    fun zeroSeverityMeansNoBlur() {
        val sharp = bands(render(checkerboard(), ViewState()))
        val none = bands(render(checkerboard(), focusState(FocusDeficiency.HYPEROPIA, 0.0)))
        assertEquals(sharp.first, none.first, 3.0)
        assertEquals(sharp.second, none.second, 3.0)
    }

    @Test
    fun correctionSharpensABlurredFrame() {
        // A softly blurred version of the checkerboard, as the camera might deliver.
        val soft = render(checkerboard(), focusState(FocusDeficiency.PRESBYOPIA, 0.3))
        val before = bands(soft).second
        val corrected = render(soft, ViewState(mode = ViewMode.CORRECTION, focus = FocusDeficiency.PRESBYOPIA))
        val after = bands(corrected).second
        assertTrue("before=$before after=$after", after > before)
    }
}
