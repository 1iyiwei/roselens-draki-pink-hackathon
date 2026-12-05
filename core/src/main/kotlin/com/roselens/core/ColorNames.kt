package com.roselens.core

import com.roselens.core.ColorFamily.*

/** Basic colour terms, the level of naming that colour-blind people most often need. */
enum class ColorFamily(val label: String) {
    RED("red"), ORANGE("orange"), YELLOW("yellow"), GREEN("green"), BLUE("blue"),
    PURPLE("purple"), PINK("pink"), BROWN("brown"), GRAY("gray"), BLACK("black"), WHITE("white"),
}

/** A named colour: [name] for display, [family] for the basic colour term it belongs to. */
data class NamedColor(val name: String, val family: ColorFamily, val srgb: Rgb) {
    /** "Salmon (pink)"; the family is left out when the name already says it. */
    val label: String
        get() = if (name.lowercase().contains(family.label)) name else "$name (${family.label})"
}

/**
 * Offline colour naming: the nearest entry of a small everyday palette in CIE L*a*b*.
 * Instant and works without a network, so the app can show a name the moment the user
 * taps, before (or without) the vision model's answer.
 */
object ColorNames {
    private fun hex(h: Int) = Rgb(((h shr 16) and 0xFF) / 255.0, ((h shr 8) and 0xFF) / 255.0, (h and 0xFF) / 255.0)
    private fun c(name: String, family: ColorFamily, h: Int) = NamedColor(name, family, hex(h))

    val PALETTE: List<NamedColor> = run {
        listOf(
            c("Black", BLACK, 0x000000),
            c("Charcoal", GRAY, 0x36454F),
            c("Dark gray", GRAY, 0x555555),
            c("Gray", GRAY, 0x808080),
            c("Silver", GRAY, 0xC0C0C0),
            c("White", WHITE, 0xFFFFFF),
            c("Cream", WHITE, 0xFFFDD0),
            c("Beige", BROWN, 0xE8D8B8),
            c("Tan", BROWN, 0xD2B48C),
            c("Khaki", BROWN, 0xA89A6A),
            c("Brown", BROWN, 0x8B4513),
            c("Dark brown", BROWN, 0x4A2C17),
            c("Maroon", RED, 0x800000),
            c("Dark red", RED, 0xA00010),
            c("Red", RED, 0xE01A1A),
            c("Coral", ORANGE, 0xFF7F50),
            c("Salmon", PINK, 0xFA8072),
            c("Peach", ORANGE, 0xFFCBA4),
            c("Orange", ORANGE, 0xFF8000),
            c("Burnt orange", ORANGE, 0xCC5500),
            c("Gold", YELLOW, 0xFFD700),
            c("Mustard", YELLOW, 0xD4A017),
            c("Yellow", YELLOW, 0xFFF200),
            c("Pale yellow", YELLOW, 0xFFF59D),
            c("Olive", GREEN, 0x808000),
            c("Lime green", GREEN, 0x9ACD32),
            c("Bright green", GREEN, 0x00E000),
            c("Green", GREEN, 0x2E8B2E),
            c("Dark green", GREEN, 0x0B4D0B),
            c("Mint green", GREEN, 0xA8F0C0),
            c("Sage green", GREEN, 0x9CAF88),
            c("Teal", BLUE, 0x008080),
            c("Turquoise", BLUE, 0x40E0D0),
            c("Sky blue", BLUE, 0x87CEEB),
            c("Light blue", BLUE, 0xBFDDF0),
            c("Blue", BLUE, 0x1F4FE0),
            c("Navy blue", BLUE, 0x0B1A5C),
            c("Indigo", PURPLE, 0x4B0082),
            c("Purple", PURPLE, 0x7D2BA8),
            c("Lavender", PURPLE, 0xC8B4F0),
            c("Lilac", PURPLE, 0xC8A2C8),
            c("Plum", PURPLE, 0x6E2C5E),
            c("Magenta", PINK, 0xFF00FF),
            c("Hot pink", PINK, 0xFF4FA8),
            c("Pink", PINK, 0xFFB0C8),
            c("Bubblegum pink", PINK, 0xFFBAFF),
            c("Dusty rose", PINK, 0xC08081),
            c("Burgundy", RED, 0x6D1A36),
        )
    }

    private val paletteLab = PALETTE.map { ColorMetrics.lab(it.srgb) }

    /** The palette entry closest to [srgb]. */
    fun nearest(srgb: Rgb): NamedColor {
        val (l, a, b) = ColorMetrics.lab(srgb)
        var best = 0
        var bestD = Double.MAX_VALUE
        paletteLab.forEachIndexed { i, (l2, a2, b2) ->
            val d = (l - l2) * (l - l2) + (a - a2) * (a - a2) + (b - b2) * (b - b2)
            if (d < bestD) { bestD = d; best = i }
        }
        return PALETTE[best]
    }

    /**
     * Mean colour of a square patch of ARGB [pixels] (row-major, [width] wide) centred on
     * ([cx], [cy]) with the given [radius], clipped to the image. Averaged in linear
     * light, so it matches what blurring the patch would show.
     */
    fun averagePatch(pixels: IntArray, width: Int, height: Int, cx: Int, cy: Int, radius: Int): Rgb {
        require(width > 0 && height > 0 && pixels.size >= width * height) { "bad image size" }
        val x0 = (cx - radius).coerceIn(0, width - 1)
        val x1 = (cx + radius).coerceIn(0, width - 1)
        val y0 = (cy - radius).coerceIn(0, height - 1)
        val y1 = (cy + radius).coerceIn(0, height - 1)
        var r = 0.0; var g = 0.0; var b = 0.0; var n = 0
        for (y in y0..y1) for (x in x0..x1) {
            val p = pixels[y * width + x]
            r += VisionMath.srgbToLinear(((p shr 16) and 0xFF) / 255.0)
            g += VisionMath.srgbToLinear(((p shr 8) and 0xFF) / 255.0)
            b += VisionMath.srgbToLinear((p and 0xFF) / 255.0)
            n++
        }
        return VisionMath.toSrgb(Rgb(r / n, g / n, b / n))
    }

    /** "#FFBAFF" */
    fun hex(srgb: Rgb): String {
        fun ch(v: Double) = Math.round(v.coerceIn(0.0, 1.0) * 255).toInt()
        return "#%02X%02X%02X".format(ch(srgb.r), ch(srgb.g), ch(srgb.b))
    }
}

/**
 * Maps a tap on a view that shows a frame scaled to *fill* it (cropping the overflow,
 * centred, like PreviewView FILL_CENTER) to pixel coordinates in that frame.
 */
object ViewMapping {
    fun fillCenter(viewW: Double, viewH: Double, frameW: Double, frameH: Double, x: Double, y: Double): Pair<Double, Double> {
        val scale = maxOf(viewW / frameW, viewH / frameH)
        val fx = (x - viewW / 2) / scale + frameW / 2
        val fy = (y - viewH / 2) / scale + frameH / 2
        return fx.coerceIn(0.0, frameW - 1) to fy.coerceIn(0.0, frameH - 1)
    }
}
