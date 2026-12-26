package com.roselens.core

import org.junit.Assert.assertEquals
import org.junit.Test

class ViewPreferencesTest {
    private val custom = ViewPreferences(
        ViewState(
            deficiency = VisionDeficiency.TRITAN,
            colorSeverity = 0.35,
            focus = FocusDeficiency.MYOPIA,
            focusSeverity = 0.8,
            settings = CorrectionSettings(contrast = 1.3, brightness = -0.2, saturation = 0.7, strength = 1.6),
            splitPosition = 0.25,
        ),
        speakAnswers = false,
    )

    @Test
    fun `every remembered value survives a round trip`() {
        assertEquals(custom, ViewPreferences.decode(custom.encode()))
    }

    @Test
    fun `switched-off conditions stay off`() {
        val none = ViewPreferences(ViewState(deficiency = null, focus = null))
        assertEquals(none, ViewPreferences.decode(none.encode()))
    }

    @Test
    fun `the app always reopens in normal mode`() {
        val simulating = custom.copy(state = custom.state.copy(mode = ViewMode.SIMULATION))
        assertEquals(custom, ViewPreferences.decode(simulating.encode()))
    }

    @Test
    fun `first launch gives the defaults`() {
        assertEquals(ViewPreferences(), ViewPreferences.decode(emptyMap<String, String>()))
    }

    @Test
    fun `bad values fall back or clamp instead of crashing`() {
        val keys = ViewPreferences().encode().keys
        for (bad in listOf("", "garbage", "NaN", "Infinity")) {
            assertEquals(ViewPreferences(), ViewPreferences.decode(keys.associateWith { bad }))
        }
        assertEquals(ViewPreferences(), ViewPreferences.decode(keys.associateWith { 7 }))
        assertEquals(2.0, ViewPreferences.decode(mapOf("contrast" to "99")).state.settings.contrast, 0.0)
        assertEquals(0.0, ViewPreferences.decode(mapOf("colorSeverity" to "-3")).state.colorSeverity, 0.0)
    }
}
