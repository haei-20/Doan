package com.example.drivingassistant.data.repository

import com.example.drivingassistant.data.local.AppSettings
import com.example.drivingassistant.data.local.DistanceMethod
import com.example.drivingassistant.data.local.ThemeMode
import kotlinx.coroutines.flow.StateFlow

/**
 * Cài đặt của người dùng (giao diện, giọng đọc, khung nhận diện, cách tính khoảng cách,
 * tên điện thoại, tiêu cự hiệu chỉnh). Dữ liệu nằm ở [AppSettings]; lớp này chỉ mở cho
 * ViewModel các StateFlow để lắng nghe và các hàm đổi giá trị.
 */
class SettingsRepository {

    val themeMode: StateFlow<ThemeMode> = AppSettings.themeModeFlow

    /** Đọc tên biển báo và cảnh báo bằng giọng nói. */
    val voiceAlerts: StateFlow<Boolean> = AppSettings.voiceAlertsFlow

    /** Vẽ khung quanh biển báo / đèn nhận diện được trên camera. */
    val showDetections: StateFlow<Boolean> = AppSettings.showDetectionsFlow

    val distanceMethod: StateFlow<DistanceMethod> = AppSettings.distanceMethodFlow

    /** Tên điện thoại này: tên người dùng đặt, không có thì [defaultDeviceName]. */
    val deviceName: StateFlow<String> = AppSettings.deviceNameFlow

    /** Tiêu cự camera (pixel) hiệu chỉnh bằng xe mẫu; null = chưa hiệu chỉnh. */
    val calibratedFocalPx: StateFlow<Double?> = AppSettings.calibratedFocalPxFlow

    /** Mã điện thoại này, app tạo 1 lần khi cài; gửi kèm hành trình. */
    val deviceId: String
        get() = AppSettings.deviceId

    /** Tên máy lấy từ hệ thống, dùng khi người dùng chưa đặt tên. */
    val defaultDeviceName: String
        get() = AppSettings.defaultDeviceName

    fun updateThemeMode(value: ThemeMode) = AppSettings.updateThemeMode(value)

    fun updateVoiceAlerts(value: Boolean) = AppSettings.updateVoiceAlerts(value)

    fun updateShowDetections(value: Boolean) = AppSettings.updateShowDetections(value)

    fun updateDistanceMethod(value: DistanceMethod) = AppSettings.updateDistanceMethod(value)

    /** Để trống = quay về [defaultDeviceName]; dài quá thì cắt còn [MAX_DEVICE_NAME_LENGTH]. */
    fun updateDeviceName(name: String) = AppSettings.updateDeviceName(name)

    /** value = null: xoá hiệu chỉnh. Ném IllegalArgumentException nếu value ≤ 0. */
    fun updateCalibratedFocalPx(value: Double?) = AppSettings.updateCalibratedFocalPx(value)

    companion object {
        /** Giới hạn cột device_name trên máy chủ. */
        const val MAX_DEVICE_NAME_LENGTH = AppSettings.MAX_DEVICE_NAME_LENGTH
    }
}
