package com.roselens.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class Mat3Test {
    private val eps = 1e-9

    private fun assertRgbEquals(expected: Rgb, actual: Rgb) {
        assertEquals(expected.r, actual.r, eps)
        assertEquals(expected.g, actual.g, eps)
        assertEquals(expected.b, actual.b, eps)
    }

    @Test
    fun `identity leaves vectors unchanged`() {
        val c = Rgb(0.2, 0.5, 0.9)
        assertRgbEquals(c, Mat3.IDENTITY.apply(c))
    }

    @Test
    fun `multiplication composes transforms in order`() {
        val a = Mat3.of(
            1.0, 2.0, 0.0,
            0.0, 1.0, 0.0,
            3.0, 0.0, 1.0,
        )
        val b = Mat3.of(
            0.5, 0.0, 0.0,
            0.0, 2.0, 1.0,
            0.0, 0.0, 1.0,
        )
        val x = Rgb(0.3, 0.6, 0.1)
        assertRgbEquals(a.apply(b.apply(x)), (a * b).apply(x))
    }

    @Test
    fun `column-major floats match GLSL layout`() {
        val m = Mat3.of(
            1.0, 2.0, 3.0,
            4.0, 5.0, 6.0,
            7.0, 8.0, 9.0,
        )
        // Column-major: first column is (m[0,0], m[1,0], m[2,0]) = (1, 4, 7).
        assertEquals(listOf(1f, 4f, 7f, 2f, 5f, 8f, 3f, 6f, 9f), m.toColumnMajorFloats().toList())
    }

    @Test
    fun `scalar multiplication and lerp are element wise`() {
        val a = Mat3.of(1.0, 2.0, 3.0, 4.0, 5.0, 6.0, 7.0, 8.0, 9.0)
        val b = Mat3.IDENTITY
        assertEquals(10.0, (a * 2.0)[1, 1], 0.0)
        val mid = Mat3.lerp(a, b, 0.25)
        assertEquals(0.75 * 1.0 + 0.25 * 1.0, mid[0, 0], 1e-12)
        assertEquals(0.75 * 2.0, mid[0, 1], 1e-12)
        assertEquals(a[2, 2], Mat3.lerp(a, b, 0.0)[2, 2], 0.0)
        assertEquals(b[2, 2], Mat3.lerp(a, b, 1.0)[2, 2], 0.0)
    }

    @Test
    fun `wrong element count is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { Mat3.of(1.0, 2.0) }
    }
}
