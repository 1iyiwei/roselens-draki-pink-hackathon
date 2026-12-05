package com.roselens.core

import org.junit.Assert.assertEquals
import org.junit.Test

class ColorNamesTest {
    private fun rgb(h: Int) = Rgb(((h shr 16) and 0xFF) / 255.0, ((h shr 8) and 0xFF) / 255.0, (h and 0xFF) / 255.0)

    @Test
    fun `every palette entry names itself`() {
        ColorNames.PALETTE.forEach { assertEquals(it.name, ColorNames.nearest(it.srgb).name) }
    }

    @Test
    fun `palette names are unique`() {
        assertEquals(ColorNames.PALETTE.size, ColorNames.PALETTE.map { it.name }.toSet().size)
    }

    @Test
    fun `everyday colours land in the right family`() {
        val cases = mapOf(
            0xFF0000 to ColorFamily.RED,
            0xC81E1E to ColorFamily.RED,
            0x00FF00 to ColorFamily.GREEN,
            0x3C783C to ColorFamily.GREEN,
            0x0000FF to ColorFamily.BLUE,
            0x2850B4 to ColorFamily.BLUE,
            0xFFFF00 to ColorFamily.YELLOW,
            0xFF8C1A to ColorFamily.ORANGE,
            0xFFFFFF to ColorFamily.WHITE,
            0x000000 to ColorFamily.BLACK,
            0x7F7F7F to ColorFamily.GRAY,
            0x7A4A28 to ColorFamily.BROWN,
            0xFFBAFF to ColorFamily.PINK, // the sponsor pink
            0xFF69B4 to ColorFamily.PINK,
            0x6A2C9A to ColorFamily.PURPLE,
        )
        cases.forEach { (h, family) ->
            val got = ColorNames.nearest(rgb(h))
            assertEquals("#%06X -> ${got.name}".format(h), family, got.family)
        }
    }

    @Test
    fun `labels add the family only when the name lacks it`() {
        assertEquals("Hot pink", NamedColor("Hot pink", ColorFamily.PINK, Rgb(1.0, 0.4, 0.7)).label)
        assertEquals("Salmon (pink)", NamedColor("Salmon", ColorFamily.PINK, Rgb(1.0, 0.5, 0.45)).label)
    }

    @Test
    fun `hex formatting`() {
        assertEquals("#FFBAFF", ColorNames.hex(rgb(0xFFBAFF)))
        assertEquals("#000000", ColorNames.hex(Rgb(-0.1, 0.0, 0.0)))
    }

    @Test
    fun `patch average is taken in linear light and clipped to the image`() {
        // 4x1 image: black, white, black, white. A patch over all of it averages to
        // 50% linear light, which is about 188 in sRGB, not 128.
        val px = intArrayOf(0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0xFF000000.toInt(), 0xFFFFFFFF.toInt())
        val avg = ColorNames.averagePatch(px, 4, 1, cx = 1, cy = 0, radius = 5)
        assertEquals(188.0 / 255, avg.r, 1.0 / 255)
        // A single pixel patch returns that pixel.
        assertEquals(1.0, ColorNames.averagePatch(px, 4, 1, 1, 0, 0).g, 1e-9)
    }

    @Test
    fun `fill-center mapping`() {
        // A 1600x900 frame filling a 2400x1080 view: scale 1.5, top and bottom cropped.
        val (cx, cy) = ViewMapping.fillCenter(2400.0, 1080.0, 1600.0, 900.0, 1200.0, 540.0)
        assertEquals(800.0, cx, 1e-9); assertEquals(450.0, cy, 1e-9)
        val (lx, ty) = ViewMapping.fillCenter(2400.0, 1080.0, 1600.0, 900.0, 0.0, 0.0)
        assertEquals(0.0, lx, 1e-9); assertEquals(90.0, ty, 1e-9)
        // Outside the frame clamps to its edge.
        val (_, by) = ViewMapping.fillCenter(100.0, 1000.0, 100.0, 100.0, 50.0, 1000.0)
        assertEquals(99.0, by, 1e-9)
    }
}
