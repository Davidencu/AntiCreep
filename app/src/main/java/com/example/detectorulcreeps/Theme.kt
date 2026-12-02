package com.example.detectorulcreeps

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * O stare cu înțeles (în regulă, atenție, pericol, neutru), cu trei culori care merg împreună:
 * [container] pentru fundal, [onContainer] pentru textul de pe el și [accent] pentru bare, chenare și pictograme.
 */
@Immutable
data class StatusColors(val container: Color, val onContainer: Color, val accent: Color) {
    /** Culoarea semnului desenat peste [accent]: negru pe un accent deschis, alb pe unul închis (cel mai bun contrast). */
    val onAccent: Color get() = if (accent.luminance() > 0.179f) Color.Black else Color.White
}

/** Culorile folosite peste tot pentru risc și stări, ca același înțeles să aibă aceeași culoare în toată aplicația. */
@Immutable
data class RiskColors(
    val low: StatusColors,
    val medium: StatusColors,
    val high: StatusColors,
    val neutral: StatusColors,
) {
    fun of(level: RiskLevel): StatusColors = when (level) {
        RiskLevel.LOW -> low
        RiskLevel.MEDIUM -> medium
        RiskLevel.HIGH -> high
    }
}

private val LightRiskColors = RiskColors(
    low = StatusColors(Color(0xFFD7F0DC), Color(0xFF0B3D1E), Color(0xFF2E9E57)),
    medium = StatusColors(Color(0xFFFFEDB8), Color(0xFF4A3500), Color(0xFFF2A900)),
    high = StatusColors(Color(0xFFFAD1D1), Color(0xFF5C0A0A), Color(0xFFD93025)),
    neutral = StatusColors(Color(0xFFE3E7EC), Color(0xFF263238), Color(0xFF78909C)),
)

private val DarkRiskColors = RiskColors(
    low = StatusColors(Color(0xFF16402A), Color(0xFFCDEFD6), Color(0xFF4CC380)),
    medium = StatusColors(Color(0xFF4A3B0A), Color(0xFFFFE9A8), Color(0xFFFFC233)),
    high = StatusColors(Color(0xFF5A1C1C), Color(0xFFFFD6D6), Color(0xFFFF6B5E)),
    neutral = StatusColors(Color(0xFF2C343B), Color(0xFFDDE3E8), Color(0xFF90A4AE)),
)

private val LightColors: ColorScheme = lightColorScheme(
    primary = Color(0xFF1F4E79),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD6E6F7),
    onPrimaryContainer = Color(0xFF0A2540),
    secondary = Color(0xFF00796B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCDEEE9),
    onSecondaryContainer = Color(0xFF00332D),
    tertiary = Color(0xFF8A5A00),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFF6F8FB),
    onBackground = Color(0xFF16202A),
    surface = Color(0xFFF6F8FB),
    onSurface = Color(0xFF16202A),
    surfaceVariant = Color(0xFFE3E9F0),
    onSurfaceVariant = Color(0xFF43505C),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF1F4F8),
    surfaceContainer = Color(0xFFEBEFF4),
    surfaceContainerHigh = Color(0xFFE5EAF0),
    surfaceContainerHighest = Color(0xFFDFE5EC),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFAD9D6),
    onErrorContainer = Color(0xFF410E0B),
    outline = Color(0xFF73808C),
    outlineVariant = Color(0xFFC3CCD5),
)

private val DarkColors: ColorScheme = darkColorScheme(
    primary = Color(0xFF8EC1F2),
    onPrimary = Color(0xFF0A2540),
    primaryContainer = Color(0xFF1F4466),
    onPrimaryContainer = Color(0xFFD6E6F7),
    secondary = Color(0xFF4DD0C0),
    onSecondary = Color(0xFF00332D),
    secondaryContainer = Color(0xFF124F48),
    onSecondaryContainer = Color(0xFFCDEEE9),
    tertiary = Color(0xFFFFC96B),
    onTertiary = Color(0xFF3F2A00),
    background = Color(0xFF0F151B),
    onBackground = Color(0xFFE4E9EE),
    surface = Color(0xFF0F151B),
    onSurface = Color(0xFFE4E9EE),
    surfaceVariant = Color(0xFF2A333C),
    onSurfaceVariant = Color(0xFFB5C0CA),
    surfaceContainerLowest = Color(0xFF0B1015),
    surfaceContainerLow = Color(0xFF161D24),
    surfaceContainer = Color(0xFF1A222A),
    surfaceContainerHigh = Color(0xFF212A33),
    surfaceContainerHighest = Color(0xFF28323C),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF5C1A17),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF87939E),
    outlineVariant = Color(0xFF3B4650),
)

/** Dacă tema aleasă este întunecată; pentru [ThemeMode.SYSTEM] se întreabă telefonul. */
@Composable
@ReadOnlyComposable
fun ThemeMode.isDark(): Boolean = when (this) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

private val LocalRiskColors = staticCompositionLocalOf { LightRiskColors }

/** Culorile de risc ale temei curente: `MaterialTheme.riskColors.high.accent`. */
val MaterialTheme.riskColors: RiskColors
    @Composable
    @ReadOnlyComposable
    get() = LocalRiskColors.current

/**
 * Tema aplicației, deschisă sau întunecată. Alegerea o face utilizatorul în Setări ([ThemeMode]); implicit urmează
 * telefonul. Varianta întunecată e utilă la scanarea optică, într-o cameră întunecată, unde un ecran alb orbește.
 */
@Composable
fun AntiCreepTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalRiskColors provides if (darkTheme) DarkRiskColors else LightRiskColors) {
        MaterialTheme(colorScheme = if (darkTheme) DarkColors else LightColors, content = content)
    }
}
