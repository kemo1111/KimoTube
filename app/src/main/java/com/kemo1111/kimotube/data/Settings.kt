package com.kemo1111.kimotube.data

import android.content.Context
import android.content.SharedPreferences

/** Tiny preference store: the quality the user picked last time. */
object Settings {
    private const val FILE = "kimotube"
    private const val KEY_QUALITY = "preferred_quality"
    const val QUALITY_AUTO = "auto"
    const val QUALITY_AUDIO = "audio"

    const val THEME_DARK = "dark"
    const val THEME_LIGHT = "light"
    const val THEME_SYSTEM = "system"

    const val KEY_SEARCH_FILTER = "search_filter"
    const val KEY_SEARCH_SORT = "search_sort"
    const val KEY_LANGUAGE = "content_language"
    const val KEY_COUNTRY = "content_country"

    private lateinit var prefs: SharedPreferences

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    }

    var themeMode: String
        get() = prefsOrNull()?.getString("theme_mode", THEME_DARK) ?: THEME_DARK
        set(value) {
            prefsOrNull()?.edit()?.putString("theme_mode", value)?.apply()
        }

    var searchContentFilter: String
        get() = prefsOrNull()?.getString(KEY_SEARCH_FILTER, "all") ?: "all"
        set(value) {
            prefsOrNull()?.edit()?.putString(KEY_SEARCH_FILTER, value)?.apply()
        }

    var searchSort: String
        get() = prefsOrNull()?.getString(KEY_SEARCH_SORT, "relevance") ?: "relevance"
        set(value) {
            prefsOrNull()?.edit()?.putString(KEY_SEARCH_SORT, value)?.apply()
        }

    var contentLanguage: String
        get() = prefsOrNull()?.getString(KEY_LANGUAGE, "") ?: ""
        set(value) {
            prefsOrNull()?.edit()?.putString(KEY_LANGUAGE, value)?.apply()
        }

    var contentCountry: String
        get() = prefsOrNull()?.getString(KEY_COUNTRY, "") ?: ""
        set(value) {
            prefsOrNull()?.edit()?.putString(KEY_COUNTRY, value)?.apply()
        }

    private fun prefsOrNull(): SharedPreferences? = if (::prefs.isInitialized) prefs else null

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
