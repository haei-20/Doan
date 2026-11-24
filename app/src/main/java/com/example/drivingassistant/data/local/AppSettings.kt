package com.example.drivingassistant.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.drivingassistant.collision.CameraGeometry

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
    private const val KEY_CAMERA_HEIGHT_M = "camera_height_m"
    private const val KEY_HORIZON_OFFSET_PX = "horizon_offset_px"
    private const val KEY_HORIZON_LANDSCAPE = "horizon_landscape"
    private const val KEY_BUMPER_OFFSET_M = "bumper_offset_m"

    // Khoảng cách ngang camera (điện thoại gắn kính lái) → mũi xe của xe con, ước lượng;
    // người dùng nên đo lại cho xe của mình
    const val DEFAULT_BUMPER_OFFSET_M = 2.0
    const val MAX_BUMPER_OFFSET_M = 5.0

    private var prefs: SharedPreferences? = null

    // Tiêu cự camera (pixel) đã hiệu chỉnh để ước lượng khoảng cách d = f × H / h.
    // null: chưa hiệu chỉnh, app dùng giá trị mặc định và ghi rõ "chưa hiệu chỉnh"
    var calibratedFocalPx by mutableStateOf<Double?>(null)
        private set

    // Chiều cao camera và đường chân trời đã hiệu chỉnh, để đo chiều cao thật của từng
    // đối tượng thay H trung bình của lớp. null: chưa hiệu chỉnh, dùng H của lớp
    var cameraGeometry by mutableStateOf<CameraGeometry?>(null)
        private set

    // Khoảng cách ngang từ camera tới mũi xe (m). Cảnh báo và HUD tính khoảng cách, TTC
    // tới mũi xe = khoảng cách từ camera − giá trị này
    var bumperOffsetMeters by mutableStateOf(DEFAULT_BUMPER_OFFSET_M)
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

        bumperOffsetMeters =
            preferences.getFloat(KEY_BUMPER_OFFSET_M, DEFAULT_BUMPER_OFFSET_M.toFloat())
                .toDouble()
                .coerceIn(0.0, MAX_BUMPER_OFFSET_M)

        cameraGeometry =
            if (
                preferences.contains(KEY_CAMERA_HEIGHT_M) &&
                preferences.contains(KEY_HORIZON_OFFSET_PX) &&
                preferences.contains(KEY_HORIZON_LANDSCAPE)
            ) {
                CameraGeometry(
                    cameraHeightMeters = preferences.getFloat(KEY_CAMERA_HEIGHT_M, 0f).toDouble(),
                    horizonOffsetPx = preferences.getFloat(KEY_HORIZON_OFFSET_PX, 0f).toDouble(),
                    landscape = preferences.getBoolean(KEY_HORIZON_LANDSCAPE, false)
                )
            } else {
                null
            }
    }

    /** value = null: xoá hiệu chỉnh vị trí camera, quay về H trung bình của lớp. */
    fun updateCameraGeometry(value: CameraGeometry?) {
        cameraGeometry = value

        prefs?.edit()?.apply {
            if (value == null) {
                remove(KEY_CAMERA_HEIGHT_M)
                remove(KEY_HORIZON_OFFSET_PX)
                remove(KEY_HORIZON_LANDSCAPE)
            } else {
                putFloat(KEY_CAMERA_HEIGHT_M, value.cameraHeightMeters.toFloat())
                putFloat(KEY_HORIZON_OFFSET_PX, value.horizonOffsetPx.toFloat())
                putBoolean(KEY_HORIZON_LANDSCAPE, value.landscape)
            }
        }?.apply()
    }

    fun updateBumperOffsetMeters(value: Double) {
        require(value in 0.0..MAX_BUMPER_OFFSET_M) {
            "Khoảng cách camera tới mũi xe phải trong [0, $MAX_BUMPER_OFFSET_M] m"
        }

        bumperOffsetMeters = value
        prefs?.edit()?.putFloat(KEY_BUMPER_OFFSET_M, value.toFloat())?.apply()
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
