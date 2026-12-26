package com.roselens.app

import android.content.Context
import com.roselens.core.ViewPreferences

/** Keeps [ViewPreferences] in the app's private storage on the phone. */
class PreferenceStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("view", Context.MODE_PRIVATE)

    fun load(): ViewPreferences = ViewPreferences.decode(prefs.all)

    fun save(value: ViewPreferences) {
        val editor = prefs.edit()
        value.encode().forEach { (key, text) -> editor.putString(key, text) }
        editor.apply()
    }
}
