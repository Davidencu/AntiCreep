package com.example.detectorulcreeps

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/**
 * Limba aplicației: urmează telefonul ([SYSTEM]) sau este fixată de utilizator.
 * [nativeName] este numele limbii în limba ei și nu se traduce (așa o recunoaște oricine, chiar dacă aplicația
 * este într-o limbă pe care nu o înțelege). Pentru [SYSTEM] este null, iar ecranul arată un text tradus.
 */
enum class AppLanguage(val tag: String?, val nativeName: String?) {
    SYSTEM(null, null),
    ROMANIAN("ro", "Română"),
    ENGLISH("en", "English"),
    SPANISH("es", "Español"),
    GERMAN("de", "Deutsch"),
}

/** Alegerea salvată, sau [AppLanguage.SYSTEM] dacă lipsește sau nu mai există. */
fun languageFromName(name: String?): AppLanguage = AppLanguage.entries.firstOrNull { it.name == name } ?: AppLanguage.SYSTEM

/**
 * Contextul cu limba aleasă, pentru `attachBaseContext`. Pentru [AppLanguage.SYSTEM] rămâne limba telefonului.
 * Setează și limba implicită Java, ca formatarea numerelor și a datelor să se potrivească cu textele.
 */
fun Context.withAppLocale(language: AppLanguage): Context {
    val locale = language.tag?.let(Locale::forLanguageTag)
    if (locale == null) {
        Locale.setDefault(resources.configuration.locales[0])
        return this
    }
    Locale.setDefault(locale)
    val configuration = Configuration(resources.configuration)
    configuration.setLocale(locale)
    configuration.setLayoutDirection(locale)
    return createConfigurationContext(configuration)
}
