package com.example.drivingassistant.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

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
    outline = Color(0xFF5B718D),
    outlineVariant = Night600,
    error = DangerOnDark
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
    outline = Color(0xFF7387A9),
    outlineVariant = Color(0xFFE3E7EE),
    error = DangerOnLight
)

private val ColorScheme.isLight: Boolean
    get() = background.luminance() > 0.5f

/** Màu chữ, icon báo tốt; đủ tương phản ở cả nền sáng và nền tối. */
val ColorScheme.good: Color
    get() = if (isLight) GoodOnLight else StatusGood

/** Màu chữ, icon cần chú ý; mức nguy hiểm dùng [ColorScheme.error]. */
val ColorScheme.attention: Color
    get() = if (isLight) AttentionOnLight else StatusAttention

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
