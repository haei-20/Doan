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
    primaryContainer = Color(0xFF0F3E73),
    onPrimaryContainer = Color(0xFFDCE8F7),
    secondary = Color(0xFFA9B3BC),
    background = Night900,
    onBackground = Color(0xFFE8ECEF),
    surface = Night800,
    onSurface = Color(0xFFE8ECEF),
    surfaceVariant = Night700,
    onSurfaceVariant = Color(0xFFAAB2BA),
    surfaceContainer = Night800,
    surfaceContainerHigh = Night700,
    outline = Night600,
    outlineVariant = Night600,
    error = StatusDanger
)

private val LightColorScheme = lightColorScheme(
    primary = BrandBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE8F7),
    onPrimaryContainer = Color(0xFF06325F),
    secondary = Color(0xFF545C64),
    background = Day50,
    onBackground = SignInk,
    surface = Color.White,
    onSurface = SignInk,
    surfaceVariant = Day100,
    onSurfaceVariant = Color(0xFF545C64),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Day100,
    outline = Color(0xFFCDD2D7),
    outlineVariant = Color(0xFFE0E4E7),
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
