package com.example.drivingassistant.data.repository

import com.example.drivingassistant.data.local.AppSettings
import com.example.drivingassistant.data.local.DistanceMethod
import com.example.drivingassistant.data.local.ThemeMode
import kotlinx.coroutines.flow.StateFlow

/**
 * Cài đặt của người dùng (giao diện, giọng đọc, khung nhận diện, cách tính khoảng cách).
 * Dữ liệu nằm ở [AppSettings]; lớp này chỉ mở cho
 * ViewModel các StateFlow để lắng nghe và các hàm đổi giá trị.
 */
class SettingsRepository {

    val themeMode: StateFlow<ThemeMode> = AppSettings.themeModeFlow

    /** Đọc tên biển báo và cảnh báo bằng giọng nói. */
    val voiceAlerts: StateFlow<Boolean> = AppSettings.voiceAlertsFlow

    /** Vẽ khung quanh biển báo / đèn nhận diện được trên camera. */
    val showDetections: StateFlow<Boolean> = AppSettings.showDetectionsFlow

    val distanceMethod: StateFlow<DistanceMethod> = AppSettings.distanceMethodFlow

    fun updateThemeMode(value: ThemeMode) = AppSettings.updateThemeMode(value)

    fun updateVoiceAlerts(value: Boolean) = AppSettings.updateVoiceAlerts(value)

    fun updateShowDetections(value: Boolean) = AppSettings.updateShowDetections(value)

    fun updateDistanceMethod(value: DistanceMethod) = AppSettings.updateDistanceMethod(value)
}
