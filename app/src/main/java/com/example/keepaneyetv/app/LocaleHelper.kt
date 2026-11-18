package com.example.keepaneyetv.app

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.app.LocaleManagerCompat
import androidx.core.os.LocaleListCompat
import com.example.keepaneyetv.settings.AppLanguage

/** Per-app language (plan M3 task 8). */
object LocaleHelper {
    /** Locales for [AppCompatDelegate.setApplicationLocales]. SYSTEM = empty list. */
    fun locales(language: AppLanguage): LocaleListCompat = when (language) {
        AppLanguage.SYSTEM -> LocaleListCompat.getEmptyLocaleList()
        AppLanguage.EN -> LocaleListCompat.forLanguageTags("en")
        AppLanguage.CS -> LocaleListCompat.forLanguageTags("cs")
    }

    /**
     * A context with the chosen app language, for the overlay drawn from the service.
     * Below Android 13 AppCompat applies the language to AppCompat activities only.
     */
    fun wrap(context: Context): Context {
        val locales = AppCompatDelegate.getApplicationLocales()
        if (locales.isEmpty) return context
        val config = Configuration(context.resources.configuration)
        config.setLocales(LocaleList.forLanguageTags(locales.toLanguageTags()))
        return context.createConfigurationContext(config)
    }

    /**
     * Same, from the stored setting. The service uses this: the settings flow emits before
     * SettingsActivity calls setApplicationLocales, so getApplicationLocales() is still the old value then.
     * SYSTEM takes the device locales (LocaleManager on Android 13+), because the process configuration,
     * Resources.getSystem() included, may still hold the old app language.
     */
    fun wrap(context: Context, language: AppLanguage): Context {
        val locales = locales(language).takeUnless { it.isEmpty } ?: LocaleManagerCompat.getSystemLocales(context)
        val config = Configuration(context.resources.configuration)
        config.setLocales(LocaleList.forLanguageTags(locales.toLanguageTags()))
        return context.createConfigurationContext(config)
    }
}
