package com.roselens.core

/** Camera-view modes. The shader code is the value the GPU side switches on. */
enum class ViewMode(val shaderCode: Int) {
    NORMAL(0),
    SIMULATION(1),
    CORRECTION(2),
    COMPARISON(3),
}

/**
 * Post-correction adjustments, applied in sRGB space after daltonization.
 * Defaults are identity: contrast 1, brightness 0, saturation 1.
 */
data class CorrectionSettings(
    val contrast: Double = 1.0,
    val brightness: Double = 0.0,
    val saturation: Double = 1.0,
) {
    init {
        require(contrast in CONTRAST_RANGE) { "contrast $contrast outside $CONTRAST_RANGE" }
        require(brightness in BRIGHTNESS_RANGE) { "brightness $brightness outside $BRIGHTNESS_RANGE" }
        require(saturation in SATURATION_RANGE) { "saturation $saturation outside $SATURATION_RANGE" }
    }

    companion object {
        val CONTRAST_RANGE = 0.0..2.0
        val BRIGHTNESS_RANGE = -0.5..0.5
        val SATURATION_RANGE = 0.0..2.0
        val DEFAULT = CorrectionSettings()
    }
}

/**
 * Everything the camera view needs to render one frame.
 * [splitPosition] is the comparison divider, 0 = far left, 1 = far right.
 */
data class ViewState(
    val mode: ViewMode = ViewMode.NORMAL,
    val deficiency: VisionDeficiency = VisionDeficiency.DEUTERANOPIA,
    val settings: CorrectionSettings = CorrectionSettings.DEFAULT,
    val splitPosition: Double = 0.5,
) {
    init {
        require(splitPosition in 0.0..1.0) { "splitPosition $splitPosition outside [0, 1]" }
    }
}
