package com.roselens.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class VisionMathTest {
    private val eps = 1e-6

    private fun assertRgbEquals(expected: Rgb, actual: Rgb, tol: Double = eps) {
        assertEquals("r", expected.r, actual.r, tol)
        assertEquals("g", expected.g, actual.g, tol)
        assertEquals("b", expected.b, actual.b, tol)
    }

    private fun assertMatEquals(expected: Mat3, actual: Mat3, tol: Double = 1e-9) {
        for (r in 0..2) for (c in 0..2) assertEquals("[$r,$c]", expected[r, c], actual[r, c], tol)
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

    private val severities = listOf(0.0, 0.1, 0.35, 0.5, 0.75, 1.0)

    // ---- sRGB transfer function ---------------------------------------------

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
        assertEquals(0.2140, VisionMath.srgbToLinear(0.5), 1e-3) // sRGB 0.5 is about 0.214 linear
    }

    // ---- Simulation ----------------------------------------------------------

    @Test
    fun `severity zero is normal vision and one is the published dichromat matrix`() {
        for (d in listOf(VisionDeficiency.PROTAN, VisionDeficiency.DEUTAN, VisionDeficiency.TRITAN)) {
            assertMatEquals(Mat3.IDENTITY, d.simulation(0.0))
        }
        // First row of Machado's published severity-1.0 matrices.
        assertEquals(0.152286, VisionDeficiency.PROTAN.simulation(1.0)[0, 0], 1e-9)
        assertEquals(1.052583, VisionDeficiency.PROTAN.simulation(1.0)[0, 1], 1e-9)
        assertEquals(0.367322, VisionDeficiency.DEUTAN.simulation(1.0)[0, 0], 1e-9)
        assertEquals(1.255528, VisionDeficiency.TRITAN.simulation(1.0)[0, 0], 1e-9)
    }

    @Test
    fun `intermediate severity interpolates between published steps`() {
        for (d in listOf(VisionDeficiency.PROTAN, VisionDeficiency.DEUTAN, VisionDeficiency.TRITAN)) {
            val expected = Mat3.lerp(d.simulation(0.5), d.simulation(0.6), 0.5)
            assertMatEquals(expected, d.simulation(0.55))
        }
    }

    @Test
    fun `simulated change grows with severity`() {
        val red = Rgb(0.9, 0.2, 0.2)
        val green = Rgb(0.2, 0.7, 0.2)
        val blue = Rgb(0.1, 0.2, 0.9)
        for ((d, c) in listOf(
            VisionDeficiency.PROTAN to red,
            VisionDeficiency.DEUTAN to green,
            VisionDeficiency.TRITAN to blue,
        )) {
            var previous = -1.0
            for (i in 0..10) {
                val change = ColorMetrics.deltaE76(c, VisionMath.simulate(c, d, i / 10.0))
                assertTrue("${d.label} at ${i / 10.0}: $change < $previous", change >= previous - 1e-9)
                previous = change
            }
            assertTrue("${d.label} has no visible effect at full severity", previous > ColorMetrics.JUST_NOTICEABLE_DELTA_E)
        }
    }

    @Test
    fun `gray stays gray under every simulation at every severity`() {
        for (d in VisionDeficiency.entries) for (sev in severities) for (g in listOf(0.0, 0.25, 0.5, 0.75, 1.0)) {
            assertRgbEquals(Rgb(g, g, g), VisionMath.simulate(Rgb(g, g, g), d, sev), 1e-4)
        }
    }

    @Test
    fun `monochromacy produces equal channels equal to luminance`() {
        val c = Rgb(0.9, 0.2, 0.4)
        val out = VisionMath.simulate(c, VisionDeficiency.MONOCHROMACY)
        assertEquals(out.r, out.g, eps)
        assertEquals(out.g, out.b, eps)
        val lin = VisionMath.toLinear(c)
        val y = 0.2126 * lin.r + 0.7152 * lin.g + 0.0722 * lin.b
        assertEquals(VisionMath.linearToSrgb(y), out.r, 1e-9)
    }

    @Test
    fun `monochromacy ignores severity`() {
        assertMatEquals(
            VisionDeficiency.MONOCHROMACY.simulation(1.0),
            VisionDeficiency.MONOCHROMACY.simulation(0.2),
        )
    }

    @Test
    fun `protanopia simulation of pure red matches published matrix column`() {
        val expected = Rgb(
            VisionMath.linearToSrgb(0.152286),
            VisionMath.linearToSrgb(0.114503),
            0.0, // third entry is -0.003882, clamps to 0
        )
        assertRgbEquals(expected, VisionMath.simulate(Rgb(1.0, 0.0, 0.0), VisionDeficiency.PROTAN))
    }

    @Test
    fun `simulation output stays in gamut`() {
        for (d in VisionDeficiency.entries) for (sev in severities) for (c in samples) {
            val out = VisionMath.simulate(c, d, sev)
            listOf(out.r, out.g, out.b).forEach { assertTrue(it in 0.0..1.0) }
        }
    }

    @Test
    fun `severity outside zero to one is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { VisionDeficiency.PROTAN.simulation(1.2) }
        assertThrows(IllegalArgumentException::class.java) { VisionDeficiency.PROTAN.simulation(-0.1) }
    }

    // ---- Daltonization -------------------------------------------------------

    @Test
    fun `protan and deutan correction equals identity plus error redistribution`() {
        for (d in listOf(VisionDeficiency.PROTAN, VisionDeficiency.DEUTAN)) for (sev in severities) {
            val lin = VisionMath.toLinear(Rgb(0.8, 0.3, 0.2))
            val sim = d.simulation(sev).apply(lin)
            val err = Rgb(lin.r - sim.r, lin.g - sim.g, lin.b - sim.b)
            val expected = Rgb(
                lin.r,
                lin.g + 0.7 * err.r + err.g,
                lin.b + 0.7 * err.r + err.b,
            )
            assertRgbEquals(expected, VisionMath.correctionMatrix(d, sev).apply(lin), 1e-9)
        }
    }

    @Test
    fun `tritan correction moves the blue error into red and green`() {
        val lin = VisionMath.toLinear(Rgb(0.3, 0.4, 0.8))
        val sim = VisionDeficiency.TRITAN.simulation(1.0).apply(lin)
        val err = Rgb(lin.r - sim.r, lin.g - sim.g, lin.b - sim.b)
        val expected = Rgb(
            lin.r + err.r + 0.7 * err.b,
            lin.g + err.g + 0.7 * err.b,
            lin.b,
        )
        assertRgbEquals(expected, VisionMath.correctionMatrix(VisionDeficiency.TRITAN, 1.0).apply(lin), 1e-9)
    }

    @Test
    fun `zero strength or zero severity leaves colors untouched`() {
        for (d in VisionDeficiency.entries) {
            assertMatEquals(Mat3.IDENTITY, VisionMath.correctionMatrix(d, 1.0, 0.0))
        }
        for (d in listOf(VisionDeficiency.PROTAN, VisionDeficiency.DEUTAN, VisionDeficiency.TRITAN)) {
            assertMatEquals(Mat3.IDENTITY, VisionMath.correctionMatrix(d, 0.0, 1.0))
        }
    }

    @Test
    fun `strength scales the correction linearly`() {
        for (d in VisionDeficiency.entries) {
            val full = VisionMath.correctionMatrix(d, 1.0, 1.0) - Mat3.IDENTITY
            val half = VisionMath.correctionMatrix(d, 1.0, 0.5) - Mat3.IDENTITY
            assertMatEquals(full * 0.5, half)
        }
    }

    @Test
    fun `correction grows with severity`() {
        for (d in listOf(VisionDeficiency.PROTAN, VisionDeficiency.DEUTAN, VisionDeficiency.TRITAN)) {
            var previous = -1.0
            for (i in 0..10) {
                val m = VisionMath.correctionMatrix(d, i / 10.0) - Mat3.IDENTITY
                val size = (0..8).sumOf { k -> m[k / 3, k % 3] * m[k / 3, k % 3] }
                assertTrue("${d.label} at ${i / 10.0}", size >= previous - 1e-9)
                previous = size
            }
        }
    }

    @Test
    fun `correction leaves neutral gray unchanged`() {
        for (d in VisionDeficiency.entries) for (sev in severities) {
            assertRgbEquals(Rgb(0.5, 0.5, 0.5), VisionMath.daltonize(Rgb(0.5, 0.5, 0.5), d, sev), 1e-4)
        }
    }

    @Test
    fun `correction output stays in gamut`() {
        for (d in VisionDeficiency.entries) for (sev in severities) for (c in samples) {
            val out = VisionMath.daltonize(c, d, sev)
            listOf(out.r, out.g, out.b).forEach { assertTrue(it in 0.0..1.0) }
        }
    }

    // ---- Does correction actually help? --------------------------------------

    /** Direction v with S v = 0: colors differing by v look identical to the simulated viewer. */
    private fun confusionDirection(d: VisionDeficiency, s: Mat3): DoubleArray {
        if (d == VisionDeficiency.MONOCHROMACY) {
            // Zero-luminance direction (r up, g down, no b change).
            val w = VisionDeficiency.LUMINANCE_WEIGHTS
            return normalize(doubleArrayOf(w[1], -w[0], 0.0))
        }
        val rows = (0..2).map { doubleArrayOf(s[it, 0], s[it, 1], s[it, 2]) }
        val crosses = listOf(0 to 1, 0 to 2, 1 to 2).map { (i, j) -> cross(rows[i], rows[j]) }
        return normalize(crosses.maxBy { c -> c.sumOf { it * it } })
    }

    private fun cross(a: DoubleArray, b: DoubleArray) = doubleArrayOf(
        a[1] * b[2] - a[2] * b[1],
        a[2] * b[0] - a[0] * b[2],
        a[0] * b[1] - a[1] * b[0],
    )

    private fun normalize(v: DoubleArray): DoubleArray {
        val n = kotlin.math.sqrt(v.sumOf { it * it })
        return DoubleArray(3) { v[it] / n }
    }

    private val baseColors = listOf(
        Rgb(0.5, 0.5, 0.5), Rgb(0.8, 0.3, 0.4), Rgb(0.3, 0.6, 0.3), Rgb(0.6, 0.4, 0.2),
        Rgb(0.2, 0.3, 0.7), Rgb(0.7, 0.6, 0.2), Rgb(1.0, 0.4, 0.7), Rgb(0.4, 0.2, 0.5),
    )

    /** (before, after) perceived delta E between a color and its confusable partner, in the simulated view. */
    private fun confusionPairResults(d: VisionDeficiency): List<Pair<Double, Double>> {
        val s = d.simulation(1.0)
        val v = confusionDirection(d, s)
        val corr = VisionMath.correctionMatrix(d, 1.0, 1.0)
        val results = mutableListOf<Pair<Double, Double>>()
        for (base in baseColors) {
            val a = VisionMath.toLinear(base)
            // Largest step (up to 0.2) along +v or -v that keeps both colors in gamut.
            fun room(sign: Double): Double {
                var t = 0.2
                val av = doubleArrayOf(a.r, a.g, a.b)
                for (i in 0..2) {
                    val vi = v[i] * sign
                    if (vi > 1e-9) t = minOf(t, (1 - av[i]) / vi) else if (vi < -1e-9) t = minOf(t, av[i] / -vi)
                }
                return t
            }
            val sign = if (room(1.0) >= room(-1.0)) 1.0 else -1.0
            val t = room(sign)
            if (t < 0.05) continue
            val b = Rgb(a.r + sign * t * v[0], a.g + sign * t * v[1], a.b + sign * t * v[2])

            fun seen(x: Rgb) = VisionMath.toSrgb(s.apply(x).clamp01())
            val before = ColorMetrics.deltaE76(seen(a), seen(b))
            val ca = corr.apply(a).clamp01()
            val cb = corr.apply(b).clamp01()
            val after = ColorMetrics.deltaE76(seen(ca), seen(cb))
            results += before to after
        }
        return results
    }

    @Test
    fun `colors a protan viewer confuses become distinguishable after correction`() =
        assertConfusionsResolved(VisionDeficiency.PROTAN)

    @Test
    fun `colors a deutan viewer confuses become distinguishable after correction`() =
        assertConfusionsResolved(VisionDeficiency.DEUTAN)

    @Test
    fun `colors that look identical in grayscale become distinguishable after monochromacy correction`() =
        assertConfusionsResolved(VisionDeficiency.MONOCHROMACY)

    private fun assertConfusionsResolved(d: VisionDeficiency) {
        val results = confusionPairResults(d)
        assertTrue("only ${results.size} pairs fit in gamut", results.size >= 6)
        for ((before, after) in results) {
            assertTrue("${d.label}: pair already visible before correction ($before)", before < 0.01)
            assertTrue(
                "${d.label}: pair still below one just-noticeable difference after correction ($after)",
                after > ColorMetrics.JUST_NOTICEABLE_DELTA_E,
            )
        }
    }

    /**
     * Machado's tritanopia matrix is not rank 2, so these pairs are not exact confusions
     * even before correction. Correction should still make every pair easier to tell apart.
     */
    @Test
    fun `tritan correction increases the visible difference of hard to see pairs`() {
        val results = confusionPairResults(VisionDeficiency.TRITAN)
        assertTrue(results.size >= 6)
        for ((before, after) in results) assertTrue("before=$before after=$after", after > before)
    }

    // ---- Adjustments ---------------------------------------------------------

    @Test
    fun `default settings are identity`() {
        for (c in samples) assertRgbEquals(c, VisionMath.adjust(c, CorrectionSettings.DEFAULT))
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
        assertRgbEquals(Rgb(0.7, 0.7, 0.7), VisionMath.adjust(Rgb(0.4, 0.4, 0.4), CorrectionSettings(brightness = 0.3)))
        assertRgbEquals(Rgb(1.0, 1.0, 1.0), VisionMath.adjust(Rgb(0.9, 0.9, 0.9), CorrectionSettings(brightness = 0.5)))
    }

    @Test
    fun `full pipeline applies daltonization with the settings strength then adjustments`() {
        val s = CorrectionSettings(contrast = 1.2, brightness = 0.05, saturation = 1.5, strength = 0.8)
        val c = Rgb(0.6, 0.3, 0.3)
        val expected = VisionMath.adjust(VisionMath.daltonize(c, VisionDeficiency.PROTAN, 0.6, 0.8), s)
        assertRgbEquals(expected, VisionMath.correct(c, VisionDeficiency.PROTAN, 0.6, s))
    }

    // ---- Validation and naming ----------------------------------------------

    @Test
    fun `settings outside range are rejected`() {
        assertThrows(IllegalArgumentException::class.java) { CorrectionSettings(contrast = 3.0) }
        assertThrows(IllegalArgumentException::class.java) { CorrectionSettings(brightness = -0.6) }
        assertThrows(IllegalArgumentException::class.java) { CorrectionSettings(saturation = -0.1) }
        assertThrows(IllegalArgumentException::class.java) { CorrectionSettings(strength = 2.5) }
    }

    @Test
    fun `view state ranges are enforced`() {
        assertThrows(IllegalArgumentException::class.java) { ViewState(splitPosition = 1.5) }
        assertThrows(IllegalArgumentException::class.java) { ViewState(colorSeverity = 1.1) }
        assertThrows(IllegalArgumentException::class.java) { ViewState(focusSeverity = -0.1) }
        assertEquals(0.0, ViewState(splitPosition = 0.0).splitPosition, 0.0)
    }

    @Test
    fun `display names switch between anomaly and anopia`() {
        val d = VisionDeficiency.DEUTAN
        assertEquals("Deuteranopia", d.displayName(1.0))
        assertEquals("Deuteranomaly 60%", d.displayName(0.6))
        assertEquals("Normal color vision", d.displayName(0.0))
        assertEquals("deuteranomaly60", d.tag(0.6))
        assertEquals("deuteranopia", d.tag(1.0))
        assertTrue(VisionDeficiency.MONOCHROMACY.displayName(0.3).startsWith("Monochromacy"))
    }

    @Test
    fun `partial severity adds a note to the description`() {
        val d = VisionDeficiency.PROTAN
        assertTrue(d.description(0.5).contains("shifted and dulled"))
        assertTrue(!d.description(1.0).contains("shifted and dulled"))
        assertTrue(!VisionDeficiency.MONOCHROMACY.description(0.5).contains("shifted and dulled"))
    }

    @Test
    fun `view modes expose stable shader codes`() {
        assertEquals(listOf(0, 1, 2, 3), ViewMode.entries.map { it.shaderCode })
    }

    @Test
    fun `neutral gray row sums of every simulation matrix are one`() {
        for (d in VisionDeficiency.entries) for (sev in severities) {
            val m = d.simulation(sev)
            for (row in 0..2) assertTrue(abs((0..2).sumOf { m[row, it] } - 1.0) < 1e-5)
        }
    }
}
