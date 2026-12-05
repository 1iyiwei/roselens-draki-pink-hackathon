package com.roselens.core

import kotlin.math.pow

/**
 * CPU reference for the camera-view pipeline. The AGSL shader in the app mirrors
 * these steps per pixel, so changes here must be reflected there.
 *
 * Pipeline: sRGB -> linear -> (simulate | daltonize) -> sRGB -> adjust.
 */
object VisionMath {

    /**
     * Daltonization transfer: how much of the color error (original minus simulated)
     * is pushed into the channels the viewer can still perceive. Standard
     * error-redistribution matrix (Fidaner et al. style).
     */
    private val ERROR_TO_VISIBLE = Mat3.of(
        0.0, 0.0, 0.0,
        0.7, 1.0, 0.0,
        0.7, 0.0, 1.0,
    )

    fun srgbToLinear(c: Double): Double =
        if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)

    fun linearToSrgb(c: Double): Double {
        val x = c.coerceIn(0.0, 1.0)
        return if (x <= 0.0031308) 12.92 * x else 1.055 * x.pow(1.0 / 2.4) - 0.055
    }

    fun toLinear(c: Rgb): Rgb = c.map(::srgbToLinear)

    fun toSrgb(c: Rgb): Rgb = c.map(::linearToSrgb)

    /** Simulated appearance of an sRGB color for the given deficiency. Output is sRGB, clamped. */
    fun simulate(srgb: Rgb, deficiency: VisionDeficiency): Rgb =
        toSrgb(deficiency.simulation.apply(toLinear(srgb)).clamp01())

    /**
     * Linear-RGB matrix that daltonizes: `corrected = x + D * (x - S x)`,
     * which collapses to `(I + D (I - S)) x`. Folding it into one matrix is what
     * lets the shader do the whole correction in a single multiply.
     */
    fun correctionMatrix(deficiency: VisionDeficiency): Mat3 {
        val s = deficiency.simulation
        return Mat3.IDENTITY + ERROR_TO_VISIBLE * (Mat3.IDENTITY - s)
    }

    /** Daltonized sRGB color, before user adjustments. Clamped to gamut. */
    fun daltonize(srgb: Rgb, deficiency: VisionDeficiency): Rgb =
        toSrgb(correctionMatrix(deficiency).apply(toLinear(srgb)).clamp01())

    /**
     * Saturation, then contrast around mid-gray, then brightness, all in sRGB.
     * Luma uses Rec. 709 weights on sRGB values, a perceptual approximation.
     */
    fun adjust(srgb: Rgb, settings: CorrectionSettings): Rgb {
        val luma = 0.2126 * srgb.r + 0.7152 * srgb.g + 0.0722 * srgb.b
        val sat = srgb.map { luma + settings.saturation * (it - luma) }
        val con = sat.map { (it - 0.5) * settings.contrast + 0.5 + settings.brightness }
        return con.clamp01()
    }

    /** Full correction: daltonize, then user adjustments. */
    fun correct(srgb: Rgb, deficiency: VisionDeficiency, settings: CorrectionSettings): Rgb =
        adjust(daltonize(srgb, deficiency), settings)
}
