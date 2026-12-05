package com.roselens.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusMathTest {
    @Test
    fun `blur radius scales with width and severity`() {
        assertEquals(32.4, FocusMath.blurRadiusPx(1080.0, FocusDeficiency.MYOPIA, 1.0), 1e-9)
        assertEquals(16.2, FocusMath.blurRadiusPx(1080.0, FocusDeficiency.MYOPIA, 0.5), 1e-9)
        assertEquals(0.0, FocusMath.blurRadiusPx(1080.0, FocusDeficiency.MYOPIA, 0.0), 0.0)
    }

    @Test
    fun `myopia blurs more than presbyopia at the same severity`() {
        val m = FocusMath.blurRadiusPx(1080.0, FocusDeficiency.MYOPIA, 0.5)
        val p = FocusMath.blurRadiusPx(1080.0, FocusDeficiency.PRESBYOPIA, 0.5)
        assertTrue(m > p)
    }

    @Test
    fun `blur strength is ordered myopia then hyperopia then presbyopia`() {
        fun r(d: FocusDeficiency) = FocusMath.blurRadiusPx(1080.0, d, 0.5)
        assertTrue(r(FocusDeficiency.MYOPIA) > r(FocusDeficiency.HYPEROPIA))
        assertTrue(r(FocusDeficiency.HYPEROPIA) > r(FocusDeficiency.PRESBYOPIA))
    }

    @Test
    fun `sharpen radius is smaller than the weakest simulated blur`() {
        val sharpen = FocusMath.sharpenRadiusPx(1080.0)
        assertTrue(sharpen < FocusMath.blurRadiusPx(1080.0, FocusDeficiency.PRESBYOPIA, 0.5))
    }

    @Test
    fun `invalid inputs are rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            FocusMath.blurRadiusPx(1080.0, FocusDeficiency.MYOPIA, 1.5)
        }
        assertThrows(IllegalArgumentException::class.java) {
            FocusMath.blurRadiusPx(-1.0, FocusDeficiency.MYOPIA, 0.5)
        }
        assertThrows(IllegalArgumentException::class.java) { ViewState(severity = -0.1) }
    }

    @Test
    fun `every condition has a plain-language description`() {
        for (d in VisionDeficiency.entries) assertTrue(d.label, d.description.length > 20)
        for (f in FocusDeficiency.entries) assertTrue(f.label, f.description.length > 20)
    }

    @Test
    fun `condition description follows the active condition`() {
        val color = ViewState(deficiency = VisionDeficiency.PROTANOPIA)
        assertEquals(VisionDeficiency.PROTANOPIA.description, color.conditionDescription)
        val focus = color.copy(focus = FocusDeficiency.MYOPIA)
        assertEquals(FocusDeficiency.MYOPIA.description, focus.conditionDescription)
        assertNotEquals(color.conditionDescription, focus.conditionDescription)
    }
}
