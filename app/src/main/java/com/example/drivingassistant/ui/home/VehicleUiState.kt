package com.example.drivingassistant.ui.home

import com.example.drivingassistant.data.local.VehicleProfile
import java.util.Locale

/** Trạng thái mục "Xe của tôi" ở Trang chủ. */
data class VehicleUiState(
    val vehicles: List<VehicleProfile> = emptyList(),
    val activeVehicleId: String? = null,
    /** Cách tính bằng đường chân trời: mỗi thẻ xe hiện trạng thái hiệu chỉnh. */
    val showCalibration: Boolean = false,
    /** Hộp thoại thêm/sửa xe; null là đang đóng. */
    val editor: VehicleEditorState? = null
)

/**
 * Hộp thoại thêm xe ([vehicle] = null) hoặc sửa xe [vehicle] (bản lúc mở hộp thoại).
 * [name], [bumperText] là chữ người dùng đang nhập.
 */
data class VehicleEditorState(
    val vehicle: VehicleProfile?,
    val name: String,
    val bumperText: String,
    val error: String? = null,
    /** Đang hỏi xác nhận xoá xe. */
    val confirmDelete: Boolean = false,
    /** Đang chờ máy chủ xoá xe. */
    val isDeleting: Boolean = false
)

private val VietnameseLocale = Locale.forLanguageTag("vi")

/** Số mét kiểu Việt Nam, bỏ số 0 thừa: 2.0 -> "2", 1.85 -> "1,85". */
internal fun metersText(value: Double): String =
    String.format(VietnameseLocale, "%.2f", value)
        .trimEnd('0')
        .trimEnd(',', '.')
