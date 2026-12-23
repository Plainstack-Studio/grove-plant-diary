package com.grove.plantcare.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.grove.plantcare.data.prefs.ThemeMode

private val LightColors = lightColorScheme(
    primary = GroveGreen,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD7EBDD),
    onPrimaryContainer = Color(0xFF123526),
    secondary = GroveSage,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE4EFE8),
    onSecondaryContainer = Color(0xFF1C3328),
    tertiary = Color(0xFF6B5B3A),
    background = GroveCream,
    onBackground = GroveInk,
    surface = Color(0xFFFBF9F5),
    onSurface = GroveInk,
    surfaceVariant = Color(0xFFE8E4DB),
    onSurfaceVariant = Color(0xFF4A554F),
    outline = GroveOutlineLight,
    error = GroveDanger,
)

private val DarkColors = darkColorScheme(
    primary = GroveGreenDark,
    onPrimary = Color(0xFF0E241A),
    primaryContainer = Color(0xFF234433),
    onPrimaryContainer = Color(0xFFD5EDE0),
    secondary = Color(0xFFA9C7B5),
    onSecondary = Color(0xFF13241C),
    secondaryContainer = Color(0xFF2A3831),
    onSecondaryContainer = Color(0xFFD7E6DC),
    tertiary = Color(0xFFD2C2A0),
    background = GroveSlate,
    onBackground = Color(0xFFE7EEE9),
    surface = GroveSurfaceDark,
    onSurface = Color(0xFFE7EEE9),
    surfaceVariant = GroveCardDark,
    onSurfaceVariant = Color(0xFFB7C3BC),
    outline = GroveOutlineDark,
    error = Color(0xFFE08A8A),
)

@Composable
fun GroveTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        typography = GroveTypography,
        content = content,
    )
}
