package com.example.drivingassistant.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.drivingassistant.R

/*
 * Bộ cỡ chữ dùng chung cho toàn app.
 * Barlow: họ chữ lấy cảm hứng từ chữ trên biển báo đường bộ, có đủ dấu tiếng Việt
 * (res/font, giấy phép SIL Open Font License).
 * lineHeight đủ rộng để dấu (ặ, ữ, ỗ...) không bị cắt.
 */

val Barlow = FontFamily(
    Font(R.font.barlow_regular, FontWeight.Normal),
    Font(R.font.barlow_medium, FontWeight.Medium),
    Font(R.font.barlow_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_bold, FontWeight.Bold)
)

// Bản hẹp ngang cho số trên HUD (tốc độ, TTC, khoảng cách): số to mà không che camera
val BarlowSemiCondensed = FontFamily(
    Font(R.font.barlow_semicondensed_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_semicondensed_bold, FontWeight.Bold)
)

private val Base = TextStyle(
    fontFamily = Barlow
)

val Typography = Typography(
    displaySmall = Base.copy(
        fontSize = 34.sp,
        lineHeight = 42.sp,
        fontWeight = FontWeight.Bold
    ),
    headlineMedium = Base.copy(
        fontSize = 26.sp,
        lineHeight = 34.sp,
        fontWeight = FontWeight.Bold
    ),
    headlineSmall = Base.copy(
        fontSize = 22.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.Bold
    ),
    titleLarge = Base.copy(
        fontSize = 20.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleMedium = Base.copy(
        fontSize = 16.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleSmall = Base.copy(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = Base.copy(
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    bodyMedium = Base.copy(
        fontSize = 14.sp,
        lineHeight = 21.sp
    ),
    bodySmall = Base.copy(
        fontSize = 12.sp,
        lineHeight = 18.sp
    ),
    labelLarge = Base.copy(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold
    ),
    labelMedium = Base.copy(
        fontSize = 12.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.Medium
    ),
    labelSmall = Base.copy(
        fontSize = 11.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    )
)
