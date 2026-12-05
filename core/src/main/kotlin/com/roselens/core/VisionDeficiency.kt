package com.roselens.core

import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Colour vision deficiencies, each covering a continuous severity range.
 *
 * Severity 1.0 is the complete form (protanopia, deuteranopia, tritanopia); lower
 * values are the partial forms (the "-anomaly" types), where the affected cone
 * type is shifted rather than missing. Monochromacy has no partial form here.
 *
 * Simulation matrices are Machado et al. (2009), interpolated linearly between the
 * published 0.1 steps. [errorShift] is the daltonization matrix described in
 * docs/algorithms.md.
 */
enum class VisionDeficiency(
    val label: String,
    val completeName: String,
    val partialName: String,
    val supportsSeverity: Boolean,
    private val plainWords: String,
    val errorShift: Mat3,
) {
    PROTAN(
        "Protan", "Protanopia", "Protanomaly", true,
        "Reds look darker and duller, and red and green are hard to tell apart.",
        ErrorShift.LOST_RED_OR_GREEN,
    ),
    DEUTAN(
        "Deutan", "Deuteranopia", "Deuteranomaly", true,
        "Greens and reds look alike, both turning a brownish yellow. This is the most common type; its partial form (deuteranomaly) affects about 5 in 100 men.",
        ErrorShift.LOST_RED_OR_GREEN,
    ),
    TRITAN(
        "Tritan", "Tritanopia", "Tritanomaly", true,
        "Blues look greener and yellows look pinker. Very rare, and equally common in men and women.",
        ErrorShift.LOST_BLUE,
    ),
    MONOCHROMACY(
        "Monochrome", "Monochromacy (achromatopsia)", "Monochromacy", false,
        "No color at all, only shades of gray. Very rare, about 1 in 30,000 people, and often comes with light sensitivity and reduced sharpness.",
        ErrorShift.CHROMA_TO_LUMINANCE,
    );

    /** Linear-RGB matrix giving what this viewer sees. [severity] is ignored for monochromacy. */
    fun simulation(severity: Double = 1.0): Mat3 {
        require(severity in 0.0..1.0) { "severity $severity outside [0, 1]" }
        val table = when (this) {
            PROTAN -> MachadoMatrices.PROTAN
            DEUTAN -> MachadoMatrices.DEUTAN
            TRITAN -> MachadoMatrices.TRITAN
            MONOCHROMACY -> return LUMINANCE_ONLY
        }
        val position = severity * MachadoMatrices.STEPS
        val lo = floor(position).toInt().coerceAtMost(MachadoMatrices.STEPS)
        val hi = (lo + 1).coerceAtMost(MachadoMatrices.STEPS)
        return Mat3.lerp(table[lo], table[hi], position - lo)
    }

    /** "Deuteranomaly 60%" below full severity, "Deuteranopia" at full severity. */
    fun displayName(severity: Double = 1.0): String = when {
        !supportsSeverity -> completeName
        severity <= 0.0 -> "Normal color vision"
        severity >= 1.0 -> completeName
        else -> "$partialName ${(severity * 100).roundToInt()}%"
    }

    /** File-name-safe version of [displayName]: `deuteranomaly60`, `deuteranopia`. */
    fun tag(severity: Double = 1.0): String = when {
        !supportsSeverity -> "monochromacy"
        severity <= 0.0 -> "normal"
        severity >= 1.0 -> completeName.lowercase()
        else -> "${partialName.lowercase()}${(severity * 100).roundToInt()}"
    }

    fun description(severity: Double = 1.0): String {
        val partial = supportsSeverity && severity in 0.0..<1.0
        return if (partial) "$plainWords At this severity colors are shifted and dulled rather than lost." else plainWords
    }

    companion object {
        /** Rec. 709 relative-luminance weights in linear RGB. */
        val LUMINANCE_WEIGHTS = doubleArrayOf(0.2126, 0.7152, 0.0722)

        /** Every output channel is the luminance: all colour reduced to gray. */
        val LUMINANCE_ONLY: Mat3 = Mat3.of(
            0.2126, 0.7152, 0.0722,
            0.2126, 0.7152, 0.0722,
            0.2126, 0.7152, 0.0722,
        )
    }
}

/** Daltonization error-shift matrices; see docs/algorithms.md for the reasoning. */
private object ErrorShift {
    /**
     * Protan and deutan: the red-green signal is lost. Rows for G and B keep their own
     * error; 70% of the red error is moved into G and B, which these viewers still see.
     * This is the widely used daltonization matrix, attributed to Fidaner, Lin & Ozguven (2005).
     */
    val LOST_RED_OR_GREEN: Mat3 = Mat3.of(
        0.0, 0.0, 0.0,
        0.7, 1.0, 0.0,
        0.7, 0.0, 1.0,
    )

    /**
     * Tritan: the blue-yellow signal is lost. Same construction mirrored onto blue:
     * R and G keep their own error and 70% of the blue error is moved into R and G.
     * Not a published constant; it follows the protan/deutan construction.
     */
    val LOST_BLUE: Mat3 = Mat3.of(
        1.0, 0.0, 0.7,
        0.0, 1.0, 0.7,
        0.0, 0.0, 0.0,
    )

    /**
     * Monochromacy: no chromatic signal survives, so colour difference is turned into
     * lightness difference. Every channel gets the same lightness shift
     * `0.5 r' - 0.5 g' + 0.3 b'`, where r', g', b' are the colour's offsets from gray:
     * red-ish colours get lighter, green-ish darker, blue-ish a little lighter.
     * Constants chosen so every sampled confusion pair clears one just-noticeable
     * difference; heuristic, not published.
     */
    val CHROMA_TO_LUMINANCE: Mat3 = Mat3.of(
        0.5, -0.5, 0.3,
        0.5, -0.5, 0.3,
        0.5, -0.5, 0.3,
    )
}
