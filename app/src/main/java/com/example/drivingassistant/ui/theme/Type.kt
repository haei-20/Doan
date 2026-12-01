package com.example.drivingassistant.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/*
 * Bộ cỡ chữ dùng chung cho toàn app.
 * Font mặc định của Android (Roboto) hiển thị đầy đủ dấu tiếng Việt.
 * lineHeight đủ rộng để dấu (ặ, ữ, ỗ...) không bị cắt.
 */

private val Base = TextStyle(
    fontFamily = FontFamily.Default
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
