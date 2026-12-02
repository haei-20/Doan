package com.example.drivingassistant.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/*
 * Bảng màu lấy từ biển báo đường bộ (QCVN 41). Màu mang đúng nghĩa như ngoài đường:
 * - Đỏ biển cấm: chỉ dùng cho mức DANGER.
 * - Vàng biển nguy hiểm: chỉ dùng cho mức ATTENTION.
 * - Xanh biển hiệu lệnh: nút bấm chính, mục đang chọn.
 * Không dùng các màu này để trang trí.
 */
val SignRed = Color(0xFFD7191C)
val SignYellow = Color(0xFFFFC72C)
val SignBlue = Color(0xFF0B5CAD)
val SignBlueLight = Color(0xFF8DB8EC)
val SignGreen = Color(0xFF2EA44F)

// Viền và chữ trên biển: nền trắng, viền đỏ, chữ mực
val SignWhite = Color(0xFFFFFFFF)
val SignInk = Color(0xFF1E2328)

// Màu nhựa đường (nền tối, màn lái xe) và vạch kẻ đường (nền sáng)
val Asphalt = Color(0xFF3A4046)
val Marking = Color(0xFFF2F4F5)

// Tên cũ, giữ để các màn hình dùng chung một bảng màu
val BrandBlue = SignBlue
val BrandBlueLight = SignBlueLight

val Night900 = Color(0xFF16191C)
val Night800 = Color(0xFF202428)
val Night700 = Color(0xFF2A2F34)
val Night600 = Asphalt

val Day50 = Marking
val Day100 = Color(0xFFE5E8EB)

// Màu trạng thái: dùng cho icon, vạch màu, nền. Chữ dùng các hàm *Text() bên dưới
val StatusGood = SignGreen
val StatusAttention = SignYellow
val StatusDanger = SignRed

// Đèn giao thông
val LightRed = SignRed
val LightYellow = SignYellow
val LightGreen = SignGreen

// Màn lái xe: nền tối đặc phía sau chữ trên camera, viền trắng
val HudScrim = Color(0xE6202428)
val HudBorder = Color(0x59FFFFFF)

// Khung xe bình thường (không cảnh báo) trên camera
val VehicleNeutral = Color(0xFFDDE3E8)

/*
 * Chữ màu trạng thái phải đạt tương phản 4.5:1.
 * Vàng và xanh lá tươi không đọc được trên nền sáng, nên nền sáng dùng sắc đậm.
 */
@Composable
@ReadOnlyComposable
private fun isDarkSurface(): Boolean =
    MaterialTheme.colorScheme.background.luminance() < 0.5f

@Composable
@ReadOnlyComposable
fun attentionText(): Color =
    if (isDarkSurface()) SignYellow else Color(0xFF805300)

@Composable
@ReadOnlyComposable
fun goodText(): Color =
    if (isDarkSurface()) Color(0xFF5FD07E) else Color(0xFF1B7136)

@Composable
@ReadOnlyComposable
fun dangerText(): Color =
    if (isDarkSurface()) Color(0xFFFF7B7D) else Color(0xFFB3141A)
