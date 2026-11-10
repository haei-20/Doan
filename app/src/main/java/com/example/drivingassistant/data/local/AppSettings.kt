package com.example.drivingassistant.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

/**
 * Cài đặt của người dùng, lưu trong SharedPreferences.
 * Các giá trị là Compose state nên giao diện tự cập nhật khi đổi.
 */
object AppSettings {

    private const val PREFS_NAME = "app_settings"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_VOICE_ALERTS = "voice_alerts"
    private const val KEY_SHOW_DETECTIONS = "show_detections"
    private const val KEY_FOCAL_LENGTH_PX = "focal_length_px"

    private var prefs: SharedPreferences? = null

    // Tiêu cự camera (pixel) đã hiệu chỉnh để ước lượng khoảng cách d = f × H / h.
    // null: chưa hiệu chỉnh, app dùng giá trị mặc định và ghi rõ "chưa hiệu chỉnh"
    var calibratedFocalPx by mutableStateOf<Double?>(null)
        private set

    var themeMode by mutableStateOf(ThemeMode.SYSTEM)
        private set

    // Đọc tên biển báo và cảnh báo bằng giọng nói
    var voiceAlerts by mutableStateOf(true)
        private set

    // Vẽ khung quanh biển báo / đèn nhận diện được trên camera
    var showDetections by mutableStateOf(true)
        private set

    fun init(context: Context) {
        if (prefs != null) {
            return
        }

        val preferences =
            context.applicationContext.getSharedPreferences(
                PREFS_NAME,
                Context.MODE_PRIVATE
            )

        prefs = preferences

        themeMode =
            ThemeMode.entries.firstOrNull {
                it.name == preferences.getString(KEY_THEME_MODE, null)
            } ?: ThemeMode.SYSTEM

        voiceAlerts = preferences.getBoolean(KEY_VOICE_ALERTS, true)
        showDetections = preferences.getBoolean(KEY_SHOW_DETECTIONS, true)

        calibratedFocalPx =
            if (preferences.contains(KEY_FOCAL_LENGTH_PX)) {
                preferences.getFloat(KEY_FOCAL_LENGTH_PX, 0f).toDouble()
            } else {
                null
            }
    }

    /** value = null: xoá hiệu chỉnh, quay về tiêu cự mặc định. */
    fun updateCalibratedFocalPx(value: Double?) {
        require(value == null || value > 0.0) { "Tiêu cự phải lớn hơn 0" }

        calibratedFocalPx = value

        prefs?.edit()?.apply {
            if (value == null) {
                remove(KEY_FOCAL_LENGTH_PX)
            } else {
                putFloat(KEY_FOCAL_LENGTH_PX, value.toFloat())
            }
        }?.apply()
    }

    fun updateThemeMode(value: ThemeMode) {
        themeMode = value
        prefs?.edit()?.putString(KEY_THEME_MODE, value.name)?.apply()
    }

    fun updateVoiceAlerts(value: Boolean) {
        voiceAlerts = value
        prefs?.edit()?.putBoolean(KEY_VOICE_ALERTS, value)?.apply()
    }

    fun updateShowDetections(value: Boolean) {
        showDetections = value
        prefs?.edit()?.putBoolean(KEY_SHOW_DETECTIONS, value)?.apply()
    }
}
