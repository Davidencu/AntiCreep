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

/** Profilele de scanare experimentale. */
enum class ScanPreset(@StringRes val titleRes: Int, @StringRes val descRes: Int) {
    DEFAULT(R.string.exp_preset_default, R.string.exp_preset_default_desc),
    RELAXED_ALL(R.string.exp_preset_relaxed_all, R.string.exp_preset_relaxed_all_desc),
    RELAXED_GRID(R.string.exp_preset_relaxed_grid, R.string.exp_preset_relaxed_grid_desc),
    RELAXED_AREA(R.string.exp_preset_relaxed_area, R.string.exp_preset_relaxed_area_desc),
    CUSTOM(R.string.exp_preset_custom, R.string.exp_preset_custom_desc),
}

fun scanPresetFromName(name: String?): ScanPreset =
    ScanPreset.entries.firstOrNull { it.name == name } ?: ScanPreset.DEFAULT

/** Parametrii detectorului optic, cu valorile implicite hardcoded. */
data class ScanParams(
    val threshold: Int = 240,
    val step: Int = 2,
    val minCells: Int = 4,
    val maxAreaFraction: Float = 0.01f,
    val maxAspect: Float = 1.7f,
    val minFill: Float = 0.5f,
    val diffThreshold: Int = 80,
    val minOnBrightness: Int = 200,
    val maxOffBrightness: Int = 150,
    val minContrast: Int = 80,
)

/** Transformă un profil în parametri concreți; pentru CUSTOM, folosește [custom]. */
fun ScanPreset.toParams(custom: ScanParams): ScanParams = when (this) {
    ScanPreset.DEFAULT -> ScanParams()
    ScanPreset.RELAXED_ALL -> ScanParams(step = 1, minCells = 2, maxAreaFraction = 0.02f)
    ScanPreset.RELAXED_GRID -> ScanParams(step = 1, minCells = 3)
    ScanPreset.RELAXED_AREA -> ScanParams(maxAreaFraction = 0.02f)
    ScanPreset.CUSTOM -> custom
}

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

    // ── Parametrii experimentali de scanare ────────────────────────────────

    var experimentalEnabled: Boolean
        get() = prefs.getBoolean(EXP_ENABLED, false)
        set(value) = prefs.edit().putBoolean(EXP_ENABLED, value).apply()

    var scanPreset: ScanPreset
        get() = scanPresetFromName(prefs.getString(SCAN_PRESET, null))
        set(value) = prefs.edit().putString(SCAN_PRESET, value.name).apply()

    var customThreshold: Int
        get() = prefs.getInt(CUSTOM_THRESHOLD, 240)
        set(value) = prefs.edit().putInt(CUSTOM_THRESHOLD, value).apply()

    var customStep: Int
        get() = prefs.getInt(CUSTOM_STEP, 2)
        set(value) = prefs.edit().putInt(CUSTOM_STEP, value).apply()

    var customMinCells: Int
        get() = prefs.getInt(CUSTOM_MIN_CELLS, 4)
        set(value) = prefs.edit().putInt(CUSTOM_MIN_CELLS, value).apply()

    var customMaxAreaFraction: Float
        get() = prefs.getFloat(CUSTOM_MAX_AREA, 0.01f)
        set(value) = prefs.edit().putFloat(CUSTOM_MAX_AREA, value).apply()

    var customMaxAspect: Float
        get() = prefs.getFloat(CUSTOM_MAX_ASPECT, 1.7f)
        set(value) = prefs.edit().putFloat(CUSTOM_MAX_ASPECT, value).apply()

    var customMinFill: Float
        get() = prefs.getFloat(CUSTOM_MIN_FILL, 0.5f)
        set(value) = prefs.edit().putFloat(CUSTOM_MIN_FILL, value).apply()

    var customDiffThreshold: Int
        get() = prefs.getInt(CUSTOM_DIFF_THRESHOLD, 80)
        set(value) = prefs.edit().putInt(CUSTOM_DIFF_THRESHOLD, value).apply()

    var customMinOnBrightness: Int
        get() = prefs.getInt(CUSTOM_MIN_ON, 200)
        set(value) = prefs.edit().putInt(CUSTOM_MIN_ON, value).apply()

    var customMaxOffBrightness: Int
        get() = prefs.getInt(CUSTOM_MAX_OFF, 150)
        set(value) = prefs.edit().putInt(CUSTOM_MAX_OFF, value).apply()

    var customMinContrast: Int
        get() = prefs.getInt(CUSTOM_MIN_CONTRAST, 80)
        set(value) = prefs.edit().putInt(CUSTOM_MIN_CONTRAST, value).apply()

    /** Întoarce parametrii activi; dacă modul experimental este dezactivat, sunt valorile implicite. */
    fun scanParams(): ScanParams = scanPreset.toParams(
        ScanParams(
            threshold = customThreshold,
            step = customStep,
            minCells = customMinCells,
            maxAreaFraction = customMaxAreaFraction,
            maxAspect = customMaxAspect,
            minFill = customMinFill,
            diffThreshold = customDiffThreshold,
            minOnBrightness = customMinOnBrightness,
            maxOffBrightness = customMaxOffBrightness,
            minContrast = customMinContrast,
        )
    )

    private companion object {
        const val VIBRATION = "vibratie"
        const val THRESHOLD = "prag"
        const val THEME_MODE = "tema"
        const val LANGUAGE = "limba"
        const val COLLECT_DATASET = "colectare_date"
        const val EXP_ENABLED = "exp_enabled"
        const val SCAN_PRESET = "scan_preset"
        const val CUSTOM_THRESHOLD = "exp_threshold"
        const val CUSTOM_STEP = "exp_step"
        const val CUSTOM_MIN_CELLS = "exp_min_cells"
        const val CUSTOM_MAX_AREA = "exp_max_area"
        const val CUSTOM_MAX_ASPECT = "exp_max_aspect"
        const val CUSTOM_MIN_FILL = "exp_min_fill"
        const val CUSTOM_DIFF_THRESHOLD = "exp_diff_threshold"
        const val CUSTOM_MIN_ON = "exp_min_on"
        const val CUSTOM_MAX_OFF = "exp_max_off"
        const val CUSTOM_MIN_CONTRAST = "exp_min_contrast"
    }
}
