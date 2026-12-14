package com.kemo1111.kimotube.data

import android.content.Context
import android.content.SharedPreferences

/** Tiny preference store: the quality the user picked last time. */
object Settings {
    private const val FILE = "kimotube"
    private const val KEY_QUALITY = "preferred_quality"
    const val QUALITY_AUTO = "auto"
    const val QUALITY_AUDIO = "audio"

    private lateinit var prefs: SharedPreferences

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    }

    var preferredQuality: String
        get() = if (::prefs.isInitialized) {
            prefs.getString(KEY_QUALITY, QUALITY_AUTO) ?: QUALITY_AUTO
        } else {
            QUALITY_AUTO
        }
        set(value) {
            if (::prefs.isInitialized) {
                prefs.edit().putString(KEY_QUALITY, value).apply()
            }
        }
}
