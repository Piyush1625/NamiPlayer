package com.namiplayer.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.namiplayer.app.data.model.AccentColorOption
import com.namiplayer.app.data.model.AppThemeMode

private fun obsidianColorScheme(accent: Color, softAccent: Color) = darkColorScheme(
    primary = accent,
    onPrimary = if (accent == Color(0xFFE5E7EB)) Color(0xFF0A0A0B) else Color.White,
    primaryContainer = accent.copy(alpha = 0.16f),
    onPrimaryContainer = softAccent,
    secondary = softAccent,
    onSecondary = Color(0xFF0A0A0B),
    secondaryContainer = Color(0xFF1E1E22),
    onSecondaryContainer = TextPrimary,
    tertiary = NamiGreen,
    onTertiary = Color.White,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianCard,
    surfaceContainerHigh = ObsidianPill,
    surfaceContainerHighest = Color(0xFF242428),
    outline = ObsidianBorder,
    outlineVariant = Color(0xFF1C1C20),
    error = NamiCoral,
    onError = Color.White
)

private fun pureBlackColorScheme(accent: Color, softAccent: Color) = darkColorScheme(
    primary = accent,
    onPrimary = if (accent == Color(0xFFE5E7EB)) Color(0xFF000000) else Color.White,
    primaryContainer = accent.copy(alpha = 0.16f),
    onPrimaryContainer = softAccent,
    secondary = softAccent,
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF161618),
    onSecondaryContainer = TextPrimary,
    tertiary = NamiGreen,
    onTertiary = Color.White,
    background = PureBlack,
    onBackground = TextPrimary,
    surface = Color(0xFF0B0B0D),
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFF131316),
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = PureBlack,
    surfaceContainerLow = Color(0xFF09090B),
    surfaceContainer = Color(0xFF131316),
    surfaceContainerHigh = Color(0xFF1A1A1E),
    surfaceContainerHighest = Color(0xFF212125),
    outline = Color(0xFF212125),
    outlineVariant = Color(0xFF161619),
    error = NamiCoral,
    onError = Color.White
)

private fun cleanLightColorScheme(accent: Color) = lightColorScheme(
    primary = if (accent == Color(0xFFE5E7EB)) Color(0xFF1F2937) else accent,
    onPrimary = Color.White,
    primaryContainer = accent.copy(alpha = 0.14f),
    onPrimaryContainer = Color(0xFF111215),
    secondary = accent,
    onSecondary = Color.White,
    background = Color(0xFFF7F8FA),
    onBackground = Color(0xFF121316),
    surface = Color.White,
    onSurface = Color(0xFF121316),
    surfaceVariant = Color(0xFFECEEF2),
    onSurfaceVariant = Color(0xFF5A5E68),
    outline = Color(0xFFD5D9E0),
    error = NamiCoral,
    onError = Color.White
)

@Composable
fun NamiPlayerTheme(
    themeMode: AppThemeMode = AppThemeMode.OBSIDIAN_DARK,
    accentOption: AccentColorOption = AccentColorOption.AZURE,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val accent = Color(accentOption.colorHex)
    val softAccent = Color(accentOption.softHex)

    val colorScheme = when (themeMode) {
        AppThemeMode.OBSIDIAN_DARK -> obsidianColorScheme(accent, softAccent)
        AppThemeMode.PURE_BLACK_OLED -> pureBlackColorScheme(accent, softAccent)
        AppThemeMode.LIGHT -> cleanLightColorScheme(accent)
        AppThemeMode.SYSTEM_DYNAMIC -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (systemDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                if (systemDark) obsidianColorScheme(accent, softAccent) else cleanLightColorScheme(accent)
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = NamiTypography,
        content = content
    )
}
