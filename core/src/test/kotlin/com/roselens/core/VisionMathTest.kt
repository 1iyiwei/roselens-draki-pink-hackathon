package com.roselens.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class VisionMathTest {
    private val eps = 1e-6

    private fun assertRgbEquals(expected: Rgb, actual: Rgb, tol: Double = eps) {
        assertEquals("r", expected.r, actual.r, tol)
        assertEquals("g", expected.g, actual.g, tol)
        assertEquals("b", expected.b, actual.b, tol)
    }

    private val samples = listOf(
        Rgb(1.0, 0.0, 0.0),
        Rgb(0.0, 1.0, 0.0),
        Rgb(0.0, 0.0, 1.0),
        Rgb(1.0, 0.41, 0.71), // hot pink
        Rgb(0.2, 0.6, 0.3),
        Rgb(0.0, 0.0, 0.0),
        Rgb(1.0, 1.0, 1.0),
    )

    // ---- sRGB transfer function --------------------------------------------

    @Test
    fun `srgb to linear and back is a round trip`() {
        var v = 0.0
        while (v <= 1.0) {
            assertEquals(v, VisionMath.linearToSrgb(VisionMath.srgbToLinear(v)), 1e-9)
            v += 0.01
        }
    }

    @Test
    fun `srgb midpoint decodes to known linear value`() {
        // sRGB 0.5 is about 0.214 linear.
        assertEquals(0.2140, VisionMath.srgbToLinear(0.5), 1e-3)
    }

    // ---- Simulation ----------------------------------------------------------

    @Test
    fun `simulation matrix rows sum to one so neutral gray is preserved`() {
        for (d in VisionDeficiency.entries) {
            for (row in 0..2) {
                val sum = (0..2).sumOf { d.simulation[row, it] }
                assertEquals("${d.label} row $row", 1.0, sum, 1e-5)
            }
        }
    }

    @Test
    fun `gray stays gray under every simulation`() {
        for (d in VisionDeficiency.entries) {
            for (g in listOf(0.0, 0.25, 0.5, 0.75, 1.0)) {
                assertRgbEquals(Rgb(g, g, g), VisionMath.simulate(Rgb(g, g, g), d), 1e-5)
            }
        }
    }

    @Test
    fun `protanopia simulation of pure red matches published matrix column`() {
        // Linear red (1,0,0) maps to the first matrix column, then encodes to sRGB.
        val expected = Rgb(
            VisionMath.linearToSrgb(0.152286),
            VisionMath.linearToSrgb(0.114503),
            VisionMath.linearToSrgb(-0.003882), // negative, clamps to 0
        )
        assertRgbEquals(expected.copy(b = 0.0), VisionMath.simulate(Rgb(1.0, 0.0, 0.0), VisionDeficiency.PROTANOPIA))
    }

    @Test
    fun `simulation output stays in gamut`() {
        for (d in VisionDeficiency.entries) for (c in samples) {
            val out = VisionMath.simulate(c, d)
            listOf(out.r, out.g, out.b).forEach { assertEquals(true, it in 0.0..1.0) }
        }
    }

    // ---- Daltonization -------------------------------------------------------

    @Test
    fun `correction matrix equals identity plus error redistribution`() {
        for (d in VisionDeficiency.entries) {
            val sample = Rgb(0.8, 0.3, 0.2)
            val lin = VisionMath.toLinear(sample)
            val sim = d.simulation.apply(lin)
            val err = Rgb(lin.r - sim.r, lin.g - sim.g, lin.b - sim.b)
            val expected = Rgb(
                lin.r,
                lin.g + 0.7 * err.r + err.g,
                lin.b + 0.7 * err.r + err.b,
            )
            assertRgbEquals(expected, VisionMath.correctionMatrix(d).apply(lin), 1e-9)
        }
    }

    @Test
    fun `correction leaves neutral gray unchanged`() {
        for (d in VisionDeficiency.entries) {
            assertRgbEquals(Rgb(0.5, 0.5, 0.5), VisionMath.daltonize(Rgb(0.5, 0.5, 0.5), d), 1e-5)
        }
    }

    @Test
    fun `correction output stays in gamut`() {
        for (d in VisionDeficiency.entries) for (c in samples) {
            val out = VisionMath.daltonize(c, d)
            listOf(out.r, out.g, out.b).forEach { assertEquals(true, it in 0.0..1.0) }
        }
    }

    @Test
    fun `correction differs from input for red green confusable colors`() {
        // Deuteranopia confuses reds and greens; daltonization must push the result
        // away from the raw input.
        val input = Rgb(0.8, 0.2, 0.2)
        val out = VisionMath.daltonize(input, VisionDeficiency.DEUTERANOPIA)
        assertEquals(true, kotlin.math.abs(out.g - input.g) > 0.01 || kotlin.math.abs(out.b - input.b) > 0.01)
    }

    // ---- Adjustments ---------------------------------------------------------

    @Test
    fun `default settings are identity`() {
        for (c in samples) {
            assertRgbEquals(c, VisionMath.adjust(c, CorrectionSettings.DEFAULT))
        }
    }

    @Test
    fun `zero saturation produces grayscale`() {
        val out = VisionMath.adjust(Rgb(0.9, 0.2, 0.4), CorrectionSettings(saturation = 0.0))
        assertEquals(out.r, out.g, eps)
        assertEquals(out.g, out.b, eps)
    }

    @Test
    fun `zero contrast collapses everything to mid gray`() {
        val out = VisionMath.adjust(Rgb(0.9, 0.2, 0.4), CorrectionSettings(contrast = 0.0))
        assertRgbEquals(Rgb(0.5, 0.5, 0.5), out)
    }

    @Test
    fun `brightness shifts and clamps`() {
        val up = VisionMath.adjust(Rgb(0.4, 0.4, 0.4), CorrectionSettings(brightness = 0.3))
        assertRgbEquals(Rgb(0.7, 0.7, 0.7), up)
        val clipped = VisionMath.adjust(Rgb(0.9, 0.9, 0.9), CorrectionSettings(brightness = 0.5))
        assertRgbEquals(Rgb(1.0, 1.0, 1.0), clipped)
    }

    @Test
    fun `full pipeline applies daltonization then adjustments`() {
        val s = CorrectionSettings(contrast = 1.2, brightness = 0.05, saturation = 1.5)
        val c = Rgb(0.6, 0.3, 0.3)
        val expected = VisionMath.adjust(VisionMath.daltonize(c, VisionDeficiency.PROTANOPIA), s)
        assertRgbEquals(expected, VisionMath.correct(c, VisionDeficiency.PROTANOPIA, s))
    }

    // ---- Validation ----------------------------------------------------------

    @Test
    fun `settings outside range are rejected`() {
        assertThrows(IllegalArgumentException::class.java) { CorrectionSettings(contrast = 3.0) }
        assertThrows(IllegalArgumentException::class.java) { CorrectionSettings(brightness = -0.6) }
        assertThrows(IllegalArgumentException::class.java) { CorrectionSettings(saturation = -0.1) }
    }

    @Test
    fun `split position outside zero to one is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { ViewState(splitPosition = 1.5) }
        assertEquals(0.0, ViewState(splitPosition = 0.0).splitPosition, 0.0)
    }

    @Test
    fun `view modes expose stable shader codes`() {
        assertEquals(listOf(0, 1, 2, 3), ViewMode.entries.map { it.shaderCode })
    }
}
