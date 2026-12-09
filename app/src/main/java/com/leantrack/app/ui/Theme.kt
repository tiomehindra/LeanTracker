package com.leantrack.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkGreen = Color(0xFF1F4D3A)
private val MidGreen = Color(0xFF2E6B52)
private val OffWhite = Color(0xFFF7F6F1)
private val LightGray = Color(0xFFE9EAE6)
private val Sage = Color(0xFFB7C9A8)
private val Ink = Color(0xFF1B1F1D)

private val Light = lightColorScheme(
    primary = DarkGreen, onPrimary = Color.White,
    primaryContainer = Sage, onPrimaryContainer = Ink,
    secondary = MidGreen, onSecondary = Color.White,
    tertiary = Color(0xFF8A8F86),
    background = OffWhite, onBackground = Ink,
    surface = Color.White, onSurface = Ink,
    surfaceVariant = LightGray, onSurfaceVariant = Color(0xFF4A4F4B),
    outlineVariant = Color(0xFFD5D7D1),
    error = Color(0xFFB3261E)
)

private val Dark = darkColorScheme(
    primary = Sage, onPrimary = Ink,
    primaryContainer = DarkGreen, onPrimaryContainer = Color.White,
    secondary = Color(0xFF8FB39C),
    tertiary = Color(0xFF9AA095),
    background = Color(0xFF111512), onBackground = Color(0xFFEDEEE9),
    surface = Color(0xFF1A201C), onSurface = Color(0xFFEDEEE9),
    surfaceVariant = Color(0xFF2A312C), onSurfaceVariant = Color(0xFFC3C8C1),
    outlineVariant = Color(0xFF3A423C)
)

@Composable
fun LeanTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
}
