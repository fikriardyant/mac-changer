package com.fikriardyant.macchanger.data

import android.content.Context
import java.util.Locale

/**
 * Per-app language selection. The code is stored synchronously in
 * SharedPreferences so MainActivity.attachBaseContext can read it before
 * the first frame. An empty code means "follow the system language"
 * (resource fallback then resolves to values/ English when the device
 * language has no translation).
 */
object AppLocaleStore {
    private const val PREFS_NAME = "app_settings"
    private const val KEY_LANGUAGE = "app_language"

    fun get(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LANGUAGE, "")
            .orEmpty()

    fun set(context: Context, code: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANGUAGE, code)
            .apply()
    }
}

object AppLocales {
    /** Language codes offered in Settings ("" = system default). */
    val supportedCodes = listOf("", "en", "id", "zh-CN", "es", "ja")

    fun localeFor(code: String): Locale? = when (code) {
        "" -> null
        "zh-CN" -> Locale.forLanguageTag("zh-CN")
        else -> Locale.forLanguageTag(code).takeIf { it.language.isNotEmpty() }
    }
}
