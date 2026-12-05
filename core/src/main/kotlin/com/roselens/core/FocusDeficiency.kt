package com.roselens.core

/**
 * Focus (optical) conditions. A camera frame has no depth, so near and far are
 * estimated from vertical position (see [FocusMath.farness]): the bottom of the
 * frame counts as near, the top as far.
 *
 * [maxBlurFraction] is the blur radius at severity 1 and full weight, as a fraction
 * of view width, so the look is the same on any screen resolution.
 * [nearWeight] and [farWeight] scale that blur for near and far parts of the view.
 */
enum class FocusDeficiency(
    val label: String,
    val description: String,
    val maxBlurFraction: Double,
    val nearWeight: Double,
    val farWeight: Double,
) {
    /** Nearsighted: close things are sharp, distance blurs. */
    MYOPIA(
        "Myopia",
        "Nearsighted. Close things stay sharp while faraway things look blurry.",
        0.030, nearWeight = 0.0, farWeight = 1.0,
    ),

    /** Farsighted: close things blur most; distance is clearer but not perfect. */
    HYPEROPIA(
        "Hyperopia",
        "Farsighted. Close-up things look blurry and can strain the eyes, while faraway things stay clearer.",
        0.022, nearWeight = 1.0, farWeight = 0.25,
    ),

    /** Age-related loss of near focus: close things blur, distance stays sharp. */
    PRESBYOPIA(
        "Presbyopia",
        "Age-related. Close-up things like text and phones go soft, while the distance stays sharp.",
        0.015, nearWeight = 1.0, farWeight = 0.0,
    ),
}

/** Blur and sharpen sizes shared by every frontend. */
object FocusMath {
    /** Unsharp-mask strength used by Correction for focus conditions. */
    const val SHARPEN_AMOUNT = 0.8

    /** Radius of the blur that the unsharp mask subtracts, as a fraction of view width. */
    const val SHARPEN_RADIUS_FRACTION = 0.003

    /** The depth estimate is 0 (near) at and below this height, measured up from the bottom. */
    const val NEAR_UNTIL = 0.25

    /** The depth estimate is 1 (far) at and above this height, measured up from the bottom. */
    const val FAR_FROM = 0.85

    /**
     * Depth estimate for a pixel at [yFraction] from the top (0 = top, 1 = bottom):
     * 0 = near, 1 = far, with a smooth transition in between.
     */
    fun farness(yFraction: Double): Double {
        val heightFromBottom = 1.0 - yFraction.coerceIn(0.0, 1.0)
        val t = ((heightFromBottom - NEAR_UNTIL) / (FAR_FROM - NEAR_UNTIL)).coerceIn(0.0, 1.0)
        return t * t * (3.0 - 2.0 * t)
    }

    /** Blur radius for near parts of the view (farness 0). */
    fun nearRadiusPx(widthPx: Double, deficiency: FocusDeficiency, severity: Double): Double =
        radiusPx(widthPx, deficiency, severity, deficiency.nearWeight)

    /** Blur radius for far parts of the view (farness 1). */
    fun farRadiusPx(widthPx: Double, deficiency: FocusDeficiency, severity: Double): Double =
        radiusPx(widthPx, deficiency, severity, deficiency.farWeight)

    /** Blur radius at a given depth estimate. */
    fun blurRadiusPx(widthPx: Double, deficiency: FocusDeficiency, severity: Double, farness: Double): Double {
        require(farness in 0.0..1.0) { "farness $farness outside [0, 1]" }
        val near = nearRadiusPx(widthPx, deficiency, severity)
        val far = farRadiusPx(widthPx, deficiency, severity)
        return near + (far - near) * farness
    }

    fun sharpenRadiusPx(widthPx: Double): Double {
        require(widthPx >= 0.0) { "widthPx $widthPx must not be negative" }
        return widthPx * SHARPEN_RADIUS_FRACTION
    }

    private fun radiusPx(widthPx: Double, d: FocusDeficiency, severity: Double, weight: Double): Double {
        require(widthPx >= 0.0) { "widthPx $widthPx must not be negative" }
        require(severity in 0.0..1.0) { "severity $severity outside [0, 1]" }
        return widthPx * d.maxBlurFraction * severity * weight
    }
}
