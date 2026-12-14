package com.panafixed.gh5.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

enum class ThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System")
}

@Immutable
data class SemanticColors(
    val ready: Color,
    val warning: Color,
    val recording: Color,
    val demoContainer: Color,
    val onDemoContainer: Color,
    val viewfinderHudBg: Color,
    val viewfinderTarget: Color
)

// Real Tesla mobile app inspired pure black & matte graphite palette
private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF3E8BFF),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF152942),
    onPrimaryContainer = Color(0xFFD6E6FF),
    secondary = Color(0xFF9EA3AD),
    onSecondary = Color(0xFF121316),
    secondaryContainer = Color(0xFF1E2025),
    onSecondaryContainer = Color(0xFFECEEF2),
    tertiary = Color(0xFFA799FF),
    onTertiary = Color(0xFF1E1447),
    tertiaryContainer = Color(0xFF231E3D),
    onTertiaryContainer = Color(0xFFE4DEFF),
    error = Color(0xFFFF453A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFF3A1212),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF5F6F8),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFF5F6F8),
    surfaceDim = Color(0xFF000000),
    surfaceBright = Color(0xFF24262B),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0C0D0F),
    surfaceContainer = Color(0xFF141518),
    surfaceContainerHigh = Color(0xFF1C1E22),
    surfaceContainerHighest = Color(0xFF26282E),
    surfaceVariant = Color(0xFF1C1E22),
    onSurfaceVariant = Color(0xFF8E929B),
    outline = Color(0xFF565A64),
    outlineVariant = Color(0xFF1F2126),
    inverseSurface = Color(0xFFF5F6F8),
    inverseOnSurface = Color(0xFF0A0B0D),
    inversePrimary = Color(0xFF0066CC),
    surfaceTint = Color(0xFF3E8BFF),
    scrim = Color(0xFF000000)
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF0066CC),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD6E9FF),
    onPrimaryContainer = Color(0xFF001C3B),
    secondary = Color(0xFF4D5562),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEBEDF0),
    onSecondaryContainer = Color(0xFF14161A),
    tertiary = Color(0xFF564799),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE9E4FF),
    onTertiaryContainer = Color(0xFF1C1347),
    error = Color(0xFFD92D20),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE4E2),
    onErrorContainer = Color(0xFF4A0A06),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF111317),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111317),
    surfaceDim = Color(0xFFECEEF2),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F7F9),
    surfaceContainer = Color(0xFFF0F2F5),
    surfaceContainerHigh = Color(0xFFE6E9EE),
    surfaceContainerHighest = Color(0xFFDCE0E7),
    surfaceVariant = Color(0xFFE8EBF0),
    onSurfaceVariant = Color(0xFF5C6270),
    outline = Color(0xFF8B92A1),
    outlineVariant = Color(0xFFE2E5EC),
    inverseSurface = Color(0xFF141518),
    inverseOnSurface = Color(0xFFF5F6F8),
    inversePrimary = Color(0xFF3E8BFF),
    surfaceTint = Color(0xFF0066CC),
    scrim = Color(0xFF000000)
)

private val DarkSemantic = SemanticColors(
    ready = Color(0xFF30D158),
    warning = Color(0xFFFF9F0A),
    recording = Color(0xFFFF453A),
    demoContainer = Color(0xFF231E3D),
    onDemoContainer = Color(0xFFD8D0FF),
    viewfinderHudBg = Color(0xB8000000),
    viewfinderTarget = Color(0xFF3E8BFF)
)

private val LightSemantic = SemanticColors(
    ready = Color(0xFF12803A),
    warning = Color(0xFFB54708),
    recording = Color(0xFFD92D20),
    demoContainer = Color(0xFFE9E4FF),
    onDemoContainer = Color(0xFF1C1347),
    viewfinderHudBg = Color(0xB8000000),
    viewfinderTarget = Color(0xFF3E8BFF)
)

private val PanaTypography = Typography(
    headlineSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.4).sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.3).sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.1).sp
    ),
    titleSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp
    ),
    bodySmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.1.sp
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.3.sp
    )
)

val LocalSemanticColors = staticCompositionLocalOf { DarkSemantic }

@Composable
fun PanaFixedTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colors = if (isDark) DarkColorScheme else LightColorScheme
    val semantic = if (isDark) DarkSemantic else LightSemantic

    CompositionLocalProvider(LocalSemanticColors provides semantic) {
        MaterialTheme(
            colorScheme = colors,
            typography = PanaTypography,
            content = content
        )
    }
}
