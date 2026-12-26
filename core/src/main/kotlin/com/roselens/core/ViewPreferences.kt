package com.roselens.core

/**
 * The part of the screen worth remembering between launches, as plain strings so any
 * key-value store can hold it.
 *
 * [ViewState.mode] is deliberately left out: the app always opens on the plain camera, so
 * a strong simulation or an extreme adjustment never greets the user at launch.
 */
data class ViewPreferences(val state: ViewState = ViewState(), val speakAnswers: Boolean = true) {

    fun encode(): Map<String, String> = mapOf(
        DEFICIENCY to (state.deficiency?.name ?: NONE),
        COLOR_SEVERITY to state.colorSeverity.toString(),
        FOCUS to (state.focus?.name ?: NONE),
        FOCUS_SEVERITY to state.focusSeverity.toString(),
        CONTRAST to state.settings.contrast.toString(),
        BRIGHTNESS to state.settings.brightness.toString(),
        SATURATION to state.settings.saturation.toString(),
        STRENGTH to state.settings.strength.toString(),
        SPLIT to state.splitPosition.toString(),
        SPEAK to speakAnswers.toString(),
    )

    companion object {
        private const val NONE = "none"
        private const val DEFICIENCY = "deficiency"
        private const val COLOR_SEVERITY = "colorSeverity"
        private const val FOCUS = "focus"
        private const val FOCUS_SEVERITY = "focusSeverity"
        private const val CONTRAST = "contrast"
        private const val BRIGHTNESS = "brightness"
        private const val SATURATION = "saturation"
        private const val STRENGTH = "strength"
        private const val SPLIT = "splitPosition"
        private const val SPEAK = "speakAnswers"

        /**
         * Reads saved values. Anything missing or unreadable falls back to its default and
         * numbers are clamped, so data from another app version can never crash a launch.
         */
        fun decode(saved: Map<String, *>): ViewPreferences {
            val d = ViewState()
            fun text(key: String) = saved[key] as? String
            fun number(key: String, default: Double, range: ClosedFloatingPointRange<Double>) =
                text(key)?.toDoubleOrNull()?.takeIf { it.isFinite() }?.coerceIn(range) ?: default

            val deficiency = text(DEFICIENCY)
            val focus = text(FOCUS)
            return ViewPreferences(
                state = ViewState(
                    deficiency = if (deficiency == NONE) {
                        null
                    } else {
                        VisionDeficiency.entries.find { it.name == deficiency } ?: d.deficiency
                    },
                    colorSeverity = number(COLOR_SEVERITY, d.colorSeverity, 0.0..1.0),
                    focus = FocusDeficiency.entries.find { it.name == focus },
                    focusSeverity = number(FOCUS_SEVERITY, d.focusSeverity, 0.0..1.0),
                    settings = CorrectionSettings(
                        contrast = number(CONTRAST, d.settings.contrast, CorrectionSettings.CONTRAST_RANGE),
                        brightness = number(BRIGHTNESS, d.settings.brightness, CorrectionSettings.BRIGHTNESS_RANGE),
                        saturation = number(SATURATION, d.settings.saturation, CorrectionSettings.SATURATION_RANGE),
                        strength = number(STRENGTH, d.settings.strength, CorrectionSettings.STRENGTH_RANGE),
                    ),
                    splitPosition = number(SPLIT, d.splitPosition, 0.0..1.0),
                ),
                speakAnswers = text(SPEAK)?.toBooleanStrictOrNull() ?: true,
            )
        }
    }
}
