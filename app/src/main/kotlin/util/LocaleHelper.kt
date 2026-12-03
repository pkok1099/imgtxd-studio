package com.onlasdan.studio.util

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

enum class AppLanguage(val tag: String) {
    SYSTEM(""),
    INDONESIAN("id"),
    ENGLISH("en");

    companion object {
        fun fromName(name: String?): AppLanguage {
            return entries.firstOrNull { it.name == name } ?: SYSTEM
        }
    }
}

object LocaleHelper {
    private const val PREF_NAME = "imgtxd_locale"
    private const val KEY_LANG = "app_language"

    fun getSavedLanguage(context: Context): AppLanguage {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return AppLanguage.fromName(prefs.getString(KEY_LANG, AppLanguage.SYSTEM.name))
    }

    fun saveLanguageSync(context: Context, language: AppLanguage) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANG, language.name)
            .commit()
    }

    fun wrapContext(base: Context): Context {
        val language = getSavedLanguage(base)
        if (language == AppLanguage.SYSTEM || language.tag.isEmpty()) {
            return base
        }
        val locale = Locale.forLanguageTag(language.tag)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }
}
