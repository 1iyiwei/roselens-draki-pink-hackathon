package com.roselens.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusMathTest {
    private val w = 1080.0

    @Test
    fun `near and far radii scale with width severity and weight`() {
        assertEquals(0.0, FocusMath.nearRadiusPx(w, FocusDeficiency.MYOPIA, 1.0), 0.0)
        assertEquals(32.4, FocusMath.farRadiusPx(w, FocusDeficiency.MYOPIA, 1.0), 1e-9)
        assertEquals(23.76, FocusMath.nearRadiusPx(w, FocusDeficiency.HYPEROPIA, 1.0), 1e-9)
        assertEquals(5.94, FocusMath.farRadiusPx(w, FocusDeficiency.HYPEROPIA, 1.0), 1e-9)
        assertEquals(8.1, FocusMath.nearRadiusPx(w, FocusDeficiency.PRESBYOPIA, 0.5), 1e-9)
        assertEquals(0.0, FocusMath.farRadiusPx(w, FocusDeficiency.PRESBYOPIA, 1.0), 0.0)
        assertEquals(0.0, FocusMath.nearRadiusPx(w, FocusDeficiency.HYPEROPIA, 0.0), 0.0)
    }

    @Test
    fun `myopia blurs far things more than near things`() {
        val d = FocusDeficiency.MYOPIA
        assertTrue(FocusMath.farRadiusPx(w, d, 0.5) > FocusMath.nearRadiusPx(w, d, 0.5))
    }

    @Test
    fun `hyperopia and presbyopia blur near things more than far things`() {
        for (d in listOf(FocusDeficiency.HYPEROPIA, FocusDeficiency.PRESBYOPIA)) {
            assertTrue(d.label, FocusMath.nearRadiusPx(w, d, 0.5) > FocusMath.farRadiusPx(w, d, 0.5))
        }
    }

    @Test
    fun `presbyopia leaves the distance sharp but hyperopia does not quite`() {
        assertEquals(0.0, FocusMath.farRadiusPx(w, FocusDeficiency.PRESBYOPIA, 1.0), 0.0)
        assertTrue(FocusMath.farRadiusPx(w, FocusDeficiency.HYPEROPIA, 1.0) > 0.0)
    }

    @Test
    fun `near blur is ordered myopia lowest then presbyopia then hyperopia`() {
        fun near(d: FocusDeficiency) = FocusMath.nearRadiusPx(w, d, 0.5)
        assertTrue(near(FocusDeficiency.HYPEROPIA) > near(FocusDeficiency.PRESBYOPIA))
        assertTrue(near(FocusDeficiency.PRESBYOPIA) > near(FocusDeficiency.MYOPIA))
    }

    @Test
    fun `farness is zero at the bottom and one at the top`() {
        assertEquals(0.0, FocusMath.farness(1.0), 0.0)
        assertEquals(0.0, FocusMath.farness(0.75), 1e-12) // 25% up from the bottom
        assertEquals(1.0, FocusMath.farness(0.15), 1e-12) // 85% up from the bottom
        assertEquals(1.0, FocusMath.farness(0.0), 0.0)
        assertEquals(0.5, FocusMath.farness(0.45), 1e-12) // midpoint of the transition
    }

    @Test
    fun `farness never decreases moving up the frame`() {
        var previous = -1.0
        for (i in 100 downTo 0) {
            val f = FocusMath.farness(i / 100.0)
            assertTrue(f >= previous - 1e-12)
            previous = f
        }
    }

    @Test
    fun `blur radius blends from near to far`() {
        val d = FocusDeficiency.HYPEROPIA
        val near = FocusMath.nearRadiusPx(w, d, 0.8)
        val far = FocusMath.farRadiusPx(w, d, 0.8)
        assertEquals(near, FocusMath.blurRadiusPx(w, d, 0.8, 0.0), 1e-12)
        assertEquals(far, FocusMath.blurRadiusPx(w, d, 0.8, 1.0), 1e-12)
        assertEquals((near + far) / 2, FocusMath.blurRadiusPx(w, d, 0.8, 0.5), 1e-12)
    }

    @Test
    fun `sharpen radius is smaller than the weakest simulated blur`() {
        val sharpen = FocusMath.sharpenRadiusPx(w)
        assertTrue(sharpen < FocusMath.nearRadiusPx(w, FocusDeficiency.PRESBYOPIA, 0.5))
    }

    @Test
    fun `invalid inputs are rejected`() {
        assertThrows(IllegalArgumentException::class.java) { FocusMath.nearRadiusPx(w, FocusDeficiency.MYOPIA, 1.5) }
        assertThrows(IllegalArgumentException::class.java) { FocusMath.farRadiusPx(-1.0, FocusDeficiency.MYOPIA, 0.5) }
        assertThrows(IllegalArgumentException::class.java) { FocusMath.blurRadiusPx(w, FocusDeficiency.MYOPIA, 0.5, 1.5) }
    }

    @Test
    fun `every condition has a plain-language description`() {
        for (d in VisionDeficiency.entries) assertTrue(d.label, d.description(1.0).length > 20)
        for (f in FocusDeficiency.entries) assertTrue(f.label, f.description.length > 20)
    }

    @Test
    fun `focus descriptions explain the near and far estimate`() {
        val s = ViewState(focus = FocusDeficiency.HYPEROPIA)
        assertTrue(s.conditionDescription.contains(NEAR_FAR_NOTE))
        assertTrue(!ViewState().conditionDescription.contains(NEAR_FAR_NOTE))
    }

    @Test
    fun `condition label and description follow the active condition`() {
        val color = ViewState(deficiency = VisionDeficiency.PROTAN, colorSeverity = 0.4)
        assertEquals("Protanomaly 40%", color.conditionLabel)
        assertEquals(VisionDeficiency.PROTAN.description(0.4), color.conditionDescription)
        val focus = color.copy(focus = FocusDeficiency.MYOPIA)
        assertEquals("Myopia", focus.conditionLabel)
        assertNotEquals(color.conditionDescription, focus.conditionDescription)
    }

    @Test
    fun `active severity follows the active condition`() {
        val s = ViewState(colorSeverity = 0.7, focusSeverity = 0.2)
        assertEquals(0.7, s.activeSeverity, 0.0)
        assertEquals(0.2, s.copy(focus = FocusDeficiency.MYOPIA).activeSeverity, 0.0)
    }
}
