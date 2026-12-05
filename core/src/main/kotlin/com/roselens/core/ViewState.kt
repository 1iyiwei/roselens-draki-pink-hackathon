package com.roselens.core

/** Camera-view modes. The shader code is the value the GPU side switches on. */
enum class ViewMode(val shaderCode: Int, val tag: String) {
    NORMAL(0, "normal"),
    SIMULATION(1, "simulation"),
    CORRECTION(2, "correction"),
    COMPARISON(3, "comparison"),
}

/**
 * Post-correction adjustments, applied in sRGB space after daltonization.
 * Defaults are identity: contrast 1, brightness 0, saturation 1.
 */
data class CorrectionSettings(
    val contrast: Double = 1.0,
    val brightness: Double = 0.0,
    val saturation: Double = 1.0,
    /** How much of the lost colour information is redistributed; 1 = full daltonization. */
    val strength: Double = 1.0,
) {
    init {
        require(contrast in CONTRAST_RANGE) { "contrast $contrast outside $CONTRAST_RANGE" }
        require(brightness in BRIGHTNESS_RANGE) { "brightness $brightness outside $BRIGHTNESS_RANGE" }
        require(saturation in SATURATION_RANGE) { "saturation $saturation outside $SATURATION_RANGE" }
        require(strength in STRENGTH_RANGE) { "strength $strength outside $STRENGTH_RANGE" }
    }

    companion object {
        val CONTRAST_RANGE = 0.0..2.0
        val BRIGHTNESS_RANGE = -0.5..0.5
        val SATURATION_RANGE = 0.0..2.0
        val STRENGTH_RANGE = 0.0..2.0
        val DEFAULT = CorrectionSettings()
    }
}

/** Shown with every focus condition, because the approximation needs explaining. */
const val NEAR_FAR_NOTE =
    "The camera has no depth sensor, so near and far are estimated from position: the bottom of the view counts as near, the top as far."

/** Name of whichever condition is currently selected, e.g. "Deuteranomaly 60%". */
val ViewState.conditionLabel: String
    get() = focus?.label ?: deficiency.displayName(colorSeverity)

/** File-name-safe tag of the selected condition. */
val ViewState.conditionTag: String
    get() = focus?.label?.lowercase() ?: deficiency.tag(colorSeverity)

/** Plain-language description of whichever condition is currently selected. */
val ViewState.conditionDescription: String
    get() = focus?.let { "${it.description} $NEAR_FAR_NOTE" } ?: deficiency.description(colorSeverity)

/** The severity the on-screen slider currently controls. */
val ViewState.activeSeverity: Double
    get() = if (focus != null) focusSeverity else colorSeverity

/**
 * Everything the camera view needs to render one frame.
 * [splitPosition] is the comparison divider, 0 = far left, 1 = far right.
 * [colorSeverity] 1.0 is the complete form (e.g. deuteranopia), lower values the
 * partial form (deuteranomaly). [focusSeverity] scales the focus blur.
 */
data class ViewState(
    val mode: ViewMode = ViewMode.NORMAL,
    val deficiency: VisionDeficiency = VisionDeficiency.DEUTAN,
    val colorSeverity: Double = 1.0,
    /** When non-null, a focus condition is shown instead of [deficiency]. */
    val focus: FocusDeficiency? = null,
    val focusSeverity: Double = 0.5,
    val settings: CorrectionSettings = CorrectionSettings.DEFAULT,
    val splitPosition: Double = 0.5,
) {
    init {
        require(splitPosition in 0.0..1.0) { "splitPosition $splitPosition outside [0, 1]" }
        require(colorSeverity in 0.0..1.0) { "colorSeverity $colorSeverity outside [0, 1]" }
        require(focusSeverity in 0.0..1.0) { "focusSeverity $focusSeverity outside [0, 1]" }
    }
}
