package com.roselens.core

import kotlin.math.cbrt
import kotlin.math.sqrt

/** Perceptual colour difference, used to check that correction actually helps. */
object ColorMetrics {
    /** About one just-noticeable difference in CIE76 delta E. */
    const val JUST_NOTICEABLE_DELTA_E = 2.3

    private val XYZ_FROM_LINEAR_RGB = Mat3.of(
        0.4124564, 0.3575761, 0.1804375,
        0.2126729, 0.7151522, 0.0721750,
        0.0193339, 0.1191920, 0.9503041,
    )
    private const val WHITE_X = 0.95047
    private const val WHITE_Y = 1.0
    private const val WHITE_Z = 1.08883

    /** CIE L*a*b* (D65) of an sRGB colour. */
    fun lab(srgb: Rgb): Triple<Double, Double, Double> {
        val xyz = XYZ_FROM_LINEAR_RGB.apply(VisionMath.toLinear(srgb))
        val fx = labF(xyz.r / WHITE_X)
        val fy = labF(xyz.g / WHITE_Y)
        val fz = labF(xyz.b / WHITE_Z)
        return Triple(116 * fy - 16, 500 * (fx - fy), 200 * (fy - fz))
    }

    /** CIE76 delta E between two sRGB colours. */
    fun deltaE76(a: Rgb, b: Rgb): Double {
        val (l1, a1, b1) = lab(a)
        val (l2, a2, b2) = lab(b)
        return sqrt((l1 - l2) * (l1 - l2) + (a1 - a2) * (a1 - a2) + (b1 - b2) * (b1 - b2))
    }

    private fun labF(t: Double): Double =
        if (t > 216.0 / 24389.0) cbrt(t) else (24389.0 / 27.0 * t + 16.0) / 116.0
}
