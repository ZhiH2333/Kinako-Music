package com.example.music

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import java.util.Locale

object LocaleController {
    fun localeFor(tag: String): Locale? = when (tag) {
        "zh-CN" -> Locale.SIMPLIFIED_CHINESE
        "zh-TW" -> Locale.TRADITIONAL_CHINESE
        "zh-HK" -> Locale.forLanguageTag("zh-HK")
        "en" -> Locale.ENGLISH
        else -> null
    }

    fun wrap(context: Context, tag: String): Context {
        val locale = localeFor(tag) ?: return context
        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)
        return context.createConfigurationContext(config)
    }

    fun apply(activity: Activity, tag: String) {
        val locale = localeFor(tag) ?: Locale.getDefault()
        Locale.setDefault(locale)
        val config = Configuration(activity.resources.configuration)
        config.setLocale(locale)
        @Suppress("DEPRECATION")
        activity.resources.updateConfiguration(config, activity.resources.displayMetrics)
    }
}
