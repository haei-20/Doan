package com.example.drivingassistant.ui.settings

import com.example.drivingassistant.data.local.DistanceMethod
import com.example.drivingassistant.data.local.ThemeMode
import com.example.drivingassistant.data.local.VehicleProfile

/**
 * Trạng thái màn Cài đặt (trừ thẻ Tài khoản, xem [AccountUiState]).
 *
 * activeVehicle: xe đang chọn ở Trang chủ, để báo xe đã hiệu chỉnh hay chưa khi chọn cách
 * đường chân trời; null khi chưa có xe.
 * deviceName: tên điện thoại này đang dùng; defaultDeviceName: tên lấy từ hệ thống.
 */
data class SettingsUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val voiceAlerts: Boolean = true,
    val showDetections: Boolean = true,
    val distanceMethod: DistanceMethod = DistanceMethod.CLASS_AVERAGE,
    val activeVehicle: VehicleProfile? = null,
    val deviceName: String = "",
    val defaultDeviceName: String = ""
)
