package com.example.drivingassistant.ui.theme

import androidx.compose.ui.graphics.Color

/*
 * Chữ trên nền phải đạt tương phản ≥ 4,5:1, icon và viền ô nhập ≥ 3:1 (Material Design / WCAG AA).
 * Đổi màu ở đây thì tính lại tương phản với Day50, Day100, trắng và Night700–900.
 */

// Màu thương hiệu (xanh dương kiểu bảng đồng hồ ô tô)
val BrandBlue = Color(0xFF1265D4)
val BrandBlueLight = Color(0xFF7FB2FF)

// Nền tối dùng cho ban đêm và màn hình lái xe
val Night900 = Color(0xFF0B0F14)
val Night800 = Color(0xFF141A22)
val Night700 = Color(0xFF1D2530)
val Night600 = Color(0xFF2A3441)

// Nền sáng dùng ban ngày
val Day50 = Color(0xFFF4F6FA)
val Day100 = Color(0xFFE8ECF3)

// Màu trạng thái trên nền tối (màn lái xe) hoặc làm nền nút, banner.
// Chữ và icon ở các màn khác dùng ColorScheme.good / attention / error, xem Theme.kt
val StatusGood = Color(0xFF2EBD59)
val StatusAttention = Color(0xFFFFB020)
val StatusDanger = Color(0xFFE1292F)

// Màu trạng thái của chữ và icon trên nền sáng
val GoodOnLight = Color(0xFF1E7939)
val AttentionOnLight = Color(0xFF8E5B00)
val DangerOnLight = Color(0xFFC21C21)

// Chữ báo lỗi trên nền tối
val DangerOnDark = Color(0xFFEA696E)

// Màu đèn giao thông
val LightRed = Color(0xFFFF3B30)
val LightYellow = Color(0xFFFFCC00)
val LightGreen = Color(0xFF34C759)
