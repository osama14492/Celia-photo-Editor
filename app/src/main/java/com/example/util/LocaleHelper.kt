package com.example.util

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import java.util.Locale

enum class StudioLanguage(val tag: String?) {
    SYSTEM(null),
    ARABIC("ar"),
    ENGLISH("en")
}

object LocaleHelper {
    private const val PREFS_NAME = "celia_locale_prefs"
    private const val KEY_LANG = "selected_language"

    fun getSavedLanguage(context: Context): StudioLanguage {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_LANG, null)
        return StudioLanguage.entries.firstOrNull { it.name == raw } ?: StudioLanguage.SYSTEM
    }

    fun saveLanguageSync(context: Context, language: StudioLanguage) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANG, language.name)
            .commit()
    }

    fun resolveLocale(context: Context, language: StudioLanguage): Locale {
        return when (language) {
            StudioLanguage.ARABIC -> Locale("ar")
            StudioLanguage.ENGLISH -> Locale.ENGLISH
            StudioLanguage.SYSTEM -> {
                val sysLocales = context.resources.configuration.locales
                if (!sysLocales.isEmpty) sysLocales[0] else Locale.getDefault()
            }
        }
    }

    fun wrapContext(base: Context): Context {
        val saved = getSavedLanguage(base)
        if (saved == StudioLanguage.SYSTEM) return base
        val locale = resolveLocale(base, saved)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        }
        return base.createConfigurationContext(config)
    }

    fun switchLanguage(activity: Activity?, context: Context, language: StudioLanguage) {
        val previous = getSavedLanguage(context)
        if (previous == language) return
        saveLanguageSync(context, language)
        if (language != StudioLanguage.SYSTEM) {
            val locale = resolveLocale(context, language)
            Locale.setDefault(locale)
        }
        activity?.recreate()
    }
}
