package com.example.detectorulcreeps

import android.content.Context
import androidx.annotation.StringRes

const val MIN_THRESHOLD = 0.3f
const val MAX_THRESHOLD = 0.8f
const val DEFAULT_THRESHOLD = 0.5f

/** Limitează pragul la intervalul permis (valorile greșite din preferințe nu strică fuziunea). */
fun clampThreshold(value: Float): Float =
    if (value.isNaN()) DEFAULT_THRESHOLD else value.coerceIn(MIN_THRESHOLD, MAX_THRESHOLD)

/** Aspectul aplicației: urmează telefonul (implicit) sau este fixat pe luminos ori întunecat. */
enum class ThemeMode(@StringRes val labelRes: Int, @StringRes val descriptionRes: Int) {
    SYSTEM(R.string.theme_system, R.string.theme_system_desc),
    LIGHT(R.string.theme_light, R.string.theme_light_desc),
    DARK(R.string.theme_dark, R.string.theme_dark_desc),
}

/** Alegerea salvată, sau [ThemeMode.SYSTEM] dacă lipsește sau nu mai există. */
fun themeModeFromName(name: String?): ThemeMode = ThemeMode.entries.firstOrNull { it.name == name } ?: ThemeMode.SYSTEM

/** Setările aplicației, păstrate în SharedPreferences. */
class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("setari", Context.MODE_PRIVATE)

    var themeMode: ThemeMode
        get() = themeModeFromName(prefs.getString(THEME_MODE, null))
        set(value) = prefs.edit().putString(THEME_MODE, value.name).apply()

    var language: AppLanguage
        get() = languageFromName(prefs.getString(LANGUAGE, null))
        set(value) = prefs.edit().putString(LANGUAGE, value.name).apply()

    var vibrationEnabled: Boolean
        get() = prefs.getBoolean(VIBRATION, true)
        set(value) = prefs.edit().putBoolean(VIBRATION, value).apply()

    /** Modul de colectare a datelor pentru rețeaua neuronală: butoane de salvare pe ecranul optic. */
    var collectDataset: Boolean
        get() = prefs.getBoolean(COLLECT_DATASET, false)
        set(value) = prefs.edit().putBoolean(COLLECT_DATASET, value).apply()

    /** Pragul de la care un modul semnalează (folosit de fuziune). */
    var threshold: Float
        get() = clampThreshold(prefs.getFloat(THRESHOLD, DEFAULT_THRESHOLD))
        set(value) = prefs.edit().putFloat(THRESHOLD, clampThreshold(value)).apply()

    private companion object {
        const val VIBRATION = "vibratie"
        const val THRESHOLD = "prag"
        const val THEME_MODE = "tema"
        const val LANGUAGE = "limba"
        const val COLLECT_DATASET = "colectare_date"
    }
}
