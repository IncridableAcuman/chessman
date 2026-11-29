package com.chessman.core.locale

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import java.util.Locale

/**
 * Applies the persisted in-app language before the activity inflates its resources.
 *
 * The chosen tag is mirrored into a small `SharedPreferences` file so it can be read
 * synchronously from [android.content.Context.attachBaseContext] on every Android version.
 * The DataStore-backed `AppSettingsRepository` remains the single source of truth for the UI;
 * this mirror only exists because resource resolution happens before DataStore can be read.
 */
object AppLocaleController {

    private const val PREFS_NAME = "chessman_locale"
    private const val KEY_LANGUAGE_TAG = "language_tag"

    fun storedLanguageTag(context: Context): String? =
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LANGUAGE_TAG, null)
            ?.takeIf { it.isNotBlank() }

    fun persistLanguageTag(context: Context, tag: String) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANGUAGE_TAG, tag)
            .apply()
    }

    /**
     * Returns a context configured with the stored locale, or the original context when
     * no explicit language has been selected yet.
     */
    fun wrap(base: Context): Context {
        val tag = storedLanguageTag(base) ?: return base
        val locale = Locale.forLanguageTag(tag)
        if (locale.language.isBlank()) return base
        LocaleList.setDefault(LocaleList(locale))
        Locale.setDefault(locale)
        val configuration = Configuration(base.resources.configuration)
        configuration.setLocale(locale)
        configuration.setLocales(LocaleList(locale))
        return base.createConfigurationContext(configuration)
    }
}
