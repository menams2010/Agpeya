package com.mina.agpeya.data

import android.content.Context
import android.content.res.Configuration
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

val PrayerLanguage.locale: Locale
    get() = Locale.forLanguageTag(if (this == PrayerLanguage.ARABIC) "ar" else "en")

fun savedAppLanguage(context: Context): PrayerLanguage =
    when (context.getSharedPreferences("app_locale", Context.MODE_PRIVATE).getString("language", null)) {
        "ENGLISH" -> PrayerLanguage.ENGLISH
        else -> PrayerLanguage.ARABIC
    }

// Synchronous locale cache lets Activity and notification contexts start in the
// saved language before DataStore's asynchronous settings flow is available.
suspend fun cacheAppLanguage(context: Context, language: PrayerLanguage) = withContext(Dispatchers.IO) {
    val preferences = context.getSharedPreferences("app_locale", Context.MODE_PRIVATE)
    if (preferences.getString("language", null) != language.name) {
        // The KTX edit does not say whether the commit succeeded.
        @Suppress("UseKtx")
        check(preferences.edit().putString("language", language.name).commit()) {
            "Unable to persist application locale"
        }
    }
}

fun localizedContext(context: Context): Context =
    contextForLanguage(context, savedAppLanguage(context))

fun contextForLanguage(context: Context, language: PrayerLanguage): Context {
    val configuration = Configuration(context.resources.configuration)
    configuration.setLocale(language.locale)
    configuration.setLayoutDirection(language.locale)
    return context.createConfigurationContext(configuration)
}
