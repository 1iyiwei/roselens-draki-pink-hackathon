package com.roselens.core

/**
 * Focus (optical) conditions. A camera frame has no depth, so these are
 * approximations: the whole view is blurred instead of only near or far things.
 *
 * [maxBlurFraction] is the blur radius at severity 1, as a fraction of view
 * width, so the look is the same on any screen resolution.
 */
enum class FocusDeficiency(
    val label: String,
    val description: String,
    val maxBlurFraction: Double,
) {
    MYOPIA(
        "Myopia",
        "Nearsighted. Faraway things look blurry while close things stay sharp. Shown here as a soft blur over the whole view.",
        0.030,
    ),
    HYPEROPIA(
        "Hyperopia",
        "Farsighted. Close-up things look blurry and can strain the eyes, while distant things stay fairly clear. Shown here as a medium blur over the whole view.",
        0.022,
    ),
    PRESBYOPIA(
        "Presbyopia",
        "Age-related. Close-up things like text and phones go soft, and fine detail is lost. Shown here as a lighter blur over the whole view.",
        0.015,
    ),
}

/** Blur and sharpen sizes shared by every frontend. */
object FocusMath {
    /** Unsharp-mask strength used by Correction for focus conditions. */
    const val SHARPEN_AMOUNT = 0.8

    /** Radius of the blur that the unsharp mask subtracts, as a fraction of view width. */
    const val SHARPEN_RADIUS_FRACTION = 0.003

    fun blurRadiusPx(widthPx: Double, deficiency: FocusDeficiency, severity: Double): Double {
        require(widthPx >= 0.0) { "widthPx $widthPx must not be negative" }
        require(severity in 0.0..1.0) { "severity $severity outside [0, 1]" }
        return widthPx * deficiency.maxBlurFraction * severity
    }

    fun sharpenRadiusPx(widthPx: Double): Double {
        require(widthPx >= 0.0) { "widthPx $widthPx must not be negative" }
        return widthPx * SHARPEN_RADIUS_FRACTION
    }
}
