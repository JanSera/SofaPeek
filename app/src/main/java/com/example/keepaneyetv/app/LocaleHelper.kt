package com.example.keepaneyetv.app

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import androidx.appcompat.app.AppCompatDelegate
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
}
