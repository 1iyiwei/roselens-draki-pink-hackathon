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

/** "Deuteranomaly 60%", or null when no color condition is selected. */
val ViewState.colorLabel: String?
    get() = deficiency?.displayName(colorSeverity)

/** "Hyperopia", or null when no focus condition is selected. */
val ViewState.focusLabel: String?
    get() = focus?.label

/** Plain-language description of the selected color condition, if any. */
val ViewState.colorDescription: String?
    get() = deficiency?.description(colorSeverity)

/** Plain-language description of the selected focus condition, if any, with the near/far caveat. */
val ViewState.focusDescription: String?
    get() = focus?.let { "${it.description} $NEAR_FAR_NOTE" }

/** True when at least one condition is selected. */
val ViewState.hasCondition: Boolean
    get() = deficiency != null || focus != null

/** Every selected condition, e.g. "Deuteranomaly 60% + Hyperopia". */
val ViewState.conditionLabel: String
    get() = listOfNotNull(colorLabel, focusLabel).joinToString(" + ").ifEmpty { "No condition selected" }

/** File-name-safe tag of the selected conditions, e.g. "deuteranomaly60_hyperopia"; empty if none. */
val ViewState.conditionTag: String
    get() = listOfNotNull(deficiency?.tag(colorSeverity), focus?.label?.lowercase()).joinToString("_")

/**
 * Everything the camera view needs to render one frame.
 *
 * A colour condition and a focus condition are independent and can be combined: the
 * simulation blurs first (optics) and then recolours (retina). Either can be null.
 *
 * [splitPosition] is the comparison divider, 0 = far left, 1 = far right.
 * [colorSeverity] 1.0 is the complete form (e.g. deuteranopia), lower values the
 * partial form (deuteranomaly). [focusSeverity] scales the focus blur.
 */
data class ViewState(
    val mode: ViewMode = ViewMode.NORMAL,
    /** Colour vision condition, or null for normal colour vision. */
    val deficiency: VisionDeficiency? = VisionDeficiency.DEUTAN,
    val colorSeverity: Double = 1.0,
    /** Focus condition, or null for normal focus. */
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
