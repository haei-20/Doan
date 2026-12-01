package com.example.drivingassistant.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = BrandBlueLight,
    onPrimary = Night900,
    primaryContainer = Color(0xFF173A66),
    onPrimaryContainer = Color(0xFFD6E4FF),
    secondary = Color(0xFF9FB3C8),
    background = Night900,
    onBackground = Color(0xFFE6EBF2),
    surface = Night800,
    onSurface = Color(0xFFE6EBF2),
    surfaceVariant = Night700,
    onSurfaceVariant = Color(0xFFA9B4C2),
    surfaceContainer = Night800,
    surfaceContainerHigh = Night700,
    outline = Night600,
    outlineVariant = Night600,
    error = StatusDanger
)

private val LightColorScheme = lightColorScheme(
    primary = BrandBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E4FF),
    onPrimaryContainer = Color(0xFF0B2A52),
    secondary = Color(0xFF51637A),
    background = Day50,
    onBackground = Color(0xFF111827),
    surface = Color.White,
    onSurface = Color(0xFF111827),
    surfaceVariant = Day100,
    onSurfaceVariant = Color(0xFF5B6678),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Day100,
    outline = Color(0xFFD5DBE5),
    outlineVariant = Color(0xFFE3E7EE),
    error = StatusDanger
)

/**
 * Không dùng màu động (dynamic color) của Android 12+
 * để giao diện giống nhau trên mọi điện thoại / màn hình ô tô.
 */
@Composable
fun DrivingAssistantTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = Typography,
        content = content
    )
}
