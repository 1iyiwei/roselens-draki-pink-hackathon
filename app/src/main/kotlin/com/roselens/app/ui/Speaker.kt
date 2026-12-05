package com.roselens.app.ui

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Reads answers aloud with the phone's built-in voice (offline, no API). Speaking before
 * the engine is ready is a no-op rather than an error.
 */
class Speaker(context: Context) {
    @Volatile
    private var ready = false
    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { status ->
        if (status == TextToSpeech.SUCCESS) {
            tts.language = Locale.getDefault()
            ready = true
        }
    }

    /** Speaks [text], cutting off anything still being spoken. */
    fun say(text: String) {
        if (ready) tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "roselens-answer")
    }

    fun stop() {
        if (ready) tts.stop()
    }

    fun release() {
        ready = false
        tts.shutdown()
    }
}
