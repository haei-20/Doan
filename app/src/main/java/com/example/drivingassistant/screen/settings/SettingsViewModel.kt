package com.example.drivingassistant.screen.settings

import androidx.lifecycle.ViewModel
import com.example.drivingassistant.collision.DistanceMethod
import com.example.drivingassistant.data.local.AppSettings
import com.example.drivingassistant.data.local.CalibrationStatus
import com.example.drivingassistant.data.local.ThemeMode
import com.example.drivingassistant.data.local.VehicleProfile

class SettingsViewModel : ViewModel() {

    // Các giá trị dưới là Compose state, giao diện tự vẽ lại khi đổi
    val themeMode: ThemeMode
        get() = AppSettings.themeMode

    val voiceAlerts: Boolean
        get() = AppSettings.voiceAlerts

    val showDetections: Boolean
        get() = AppSettings.showDetections

    val distanceMethod: DistanceMethod
        get() = AppSettings.distanceMethod

    // Xe đang chọn, để báo xe này đã hiệu chỉnh hay chưa
    val vehicle: VehicleProfile?
        get() = AppSettings.activeVehicle

    fun updateThemeMode(value: ThemeMode) {
        AppSettings.updateThemeMode(value)
    }

    fun updateVoiceAlerts(value: Boolean) {
        AppSettings.updateVoiceAlerts(value)
    }

    fun updateShowDetections(value: Boolean) {
        AppSettings.updateShowDetections(value)
    }

    /** true: cách này cần hiệu chỉnh mà xe đang chọn chưa làm, hãy mở màn Hiệu chỉnh. */
    fun updateDistanceMethod(value: DistanceMethod): Boolean {
        AppSettings.updateDistanceMethod(value)

        return value == DistanceMethod.OBJECT_HEIGHT &&
                vehicle?.calibration == CalibrationStatus.NOT_CALIBRATED
    }
}
