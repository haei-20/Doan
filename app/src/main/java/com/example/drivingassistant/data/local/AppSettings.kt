package com.example.drivingassistant.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.drivingassistant.collision.CameraGeometry
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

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
    private const val KEY_DEVICE_FOCAL_PX = "device_focal_px"
    private const val KEY_VEHICLES = "vehicles"
    private const val KEY_ACTIVE_VEHICLE_ID = "active_vehicle_id"

    // Khoá của bản cũ (1 bộ thông số chung, chưa có hồ sơ xe); chỉ đọc để chuyển sang hồ sơ xe
    private const val LEGACY_KEY_CAMERA_HEIGHT_M = "camera_height_m"
    private const val LEGACY_KEY_HORIZON_OFFSET_PX = "horizon_offset_px"
    private const val LEGACY_KEY_HORIZON_LANDSCAPE = "horizon_landscape"
    private const val LEGACY_KEY_BUMPER_OFFSET_M = "bumper_offset_m"

    private const val LEGACY_VEHICLE_NAME = "Xe của tôi"

    const val DEFAULT_BUMPER_OFFSET_M = VehicleProfile.DEFAULT_BUMPER_OFFSET_M
    const val MAX_BUMPER_OFFSET_M = VehicleProfile.MAX_BUMPER_OFFSET_M

    private var prefs: SharedPreferences? = null

    // Tiêu cự camera (pixel) đã hiệu chỉnh để ước lượng khoảng cách d = f × H / h.
    // null: chưa hiệu chỉnh, app dùng giá trị mặc định và ghi rõ "chưa hiệu chỉnh"
    var calibratedFocalPx by mutableStateOf<Double?>(null)
        private set

    // Tiêu cự (pixel) tính từ thông số camera máy báo, ghi lại từ lần mở camera gần nhất
    // để màn Cài đặt hiện được khi không mở camera. Lúc chạy, khoảng cách dùng giá trị
    // của chính khung hình, không dùng giá trị lưu này. null: chưa đọc được hoặc máy không báo
    var deviceFocalPx by mutableStateOf<Double?>(null)
        private set

    // Các xe của người dùng, mỗi xe một bộ thông số (chiều cao camera, mũi xe, đường chân trời)
    var vehicles by mutableStateOf<List<VehicleProfile>>(emptyList())
        private set

    // Xe đang chọn ở Trang chủ; màn lái xe và màn hiệu chỉnh dùng thông số của xe này
    var activeVehicleId by mutableStateOf<String?>(null)
        private set

    val activeVehicle: VehicleProfile?
        get() = vehicles.firstOrNull { it.id == activeVehicleId }

    // Chiều cao camera và đường chân trời của xe đang chọn, để đo chiều cao thật của từng
    // đối tượng thay H trung bình của lớp. null: chưa hiệu chỉnh, dùng H của lớp
    val cameraGeometry: CameraGeometry?
        get() = activeVehicle?.cameraGeometry

    // Khoảng cách ngang từ camera tới mũi xe đang chọn (m). Cảnh báo và HUD tính khoảng
    // cách, TTC tới mũi xe = khoảng cách từ camera − giá trị này
    val bumperOffsetMeters: Double
        get() = activeVehicle?.bumperOffsetMeters ?: DEFAULT_BUMPER_OFFSET_M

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

        deviceFocalPx =
            if (preferences.contains(KEY_DEVICE_FOCAL_PX)) {
                preferences.getFloat(KEY_DEVICE_FOCAL_PX, 0f).toDouble()
            } else {
                null
            }

        loadVehicles(preferences)
    }

    /** Ghi tiêu cự máy báo; chỉ ghi khi đổi quá 0,5 px để không ghi mỗi khung hình. */
    fun updateDeviceFocalPx(value: Double) {
        if (value <= 0.0) {
            return
        }

        val current = deviceFocalPx

        if (current != null && kotlin.math.abs(current - value) < 0.5) {
            return
        }

        deviceFocalPx = value
        prefs?.edit()?.putFloat(KEY_DEVICE_FOCAL_PX, value.toFloat())?.apply()
    }

    /**
     * Lưu kết quả hiệu chỉnh vị trí camera cho xe đang chọn.
     * value = null: xoá đường chân trời của xe đó, quay về H trung bình của lớp.
     * Chưa chọn xe thì không có chỗ lưu, bỏ qua.
     */
    fun updateCameraGeometry(value: CameraGeometry?) {
        val vehicle = activeVehicle ?: return

        replaceVehicle(vehicle.withGeometry(value))
    }

    // ---------------- Hồ sơ xe ----------------

    /** Thêm xe mới và chọn luôn xe đó. */
    fun addVehicle(
        name: String,
        cameraHeightMeters: Double?,
        bumperOffsetMeters: Double
    ): VehicleProfile {
        val vehicle = VehicleProfile(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            cameraHeightMeters = cameraHeightMeters,
            bumperOffsetMeters = bumperOffsetMeters
        )

        vehicles = vehicles + vehicle
        activeVehicleId = vehicle.id
        saveVehicles()

        return vehicle
    }

    fun updateVehicle(
        id: String,
        name: String,
        cameraHeightMeters: Double?,
        bumperOffsetMeters: Double
    ) {
        val vehicle = vehicles.firstOrNull { it.id == id } ?: return

        replaceVehicle(vehicle.edited(name, cameraHeightMeters, bumperOffsetMeters))
    }

    /** Xoá xe; xoá đúng xe đang chọn thì chọn xe đầu tiên còn lại. */
    fun deleteVehicle(id: String) {
        vehicles = vehicles.filterNot { it.id == id }

        if (activeVehicleId == id) {
            activeVehicleId = vehicles.firstOrNull()?.id
        }

        saveVehicles()
    }

    fun selectVehicle(id: String) {
        if (vehicles.none { it.id == id }) {
            return
        }

        activeVehicleId = id
        saveVehicles()
    }

    private fun replaceVehicle(vehicle: VehicleProfile) {
        vehicles = vehicles.map { if (it.id == vehicle.id) vehicle else it }
        saveVehicles()
    }

    private fun loadVehicles(preferences: SharedPreferences) {
        val json = preferences.getString(KEY_VEHICLES, null)

        if (json == null) {
            migrateLegacySettings(preferences)
            return
        }

        vehicles =
            try {
                val array = JSONArray(json)

                (0 until array.length()).mapNotNull { index ->
                    vehicleFromJson(array.getJSONObject(index))
                }
            } catch (e: Exception) {
                // Dữ liệu hỏng: bỏ qua thay vì làm app không mở được
                emptyList()
            }

        activeVehicleId =
            preferences.getString(KEY_ACTIVE_VEHICLE_ID, null)
                ?.takeIf { id -> vehicles.any { it.id == id } }
                ?: vehicles.firstOrNull()?.id
    }

    /**
     * Bản cũ lưu 1 bộ chiều cao camera, đường chân trời, mũi xe chung cho cả app.
     * Lần đầu mở bản mới: chuyển bộ đó thành xe "Xe của tôi" để không mất hiệu chỉnh.
     */
    private fun migrateLegacySettings(preferences: SharedPreferences) {
        val hasLegacy =
            preferences.contains(LEGACY_KEY_CAMERA_HEIGHT_M) ||
                    preferences.contains(LEGACY_KEY_BUMPER_OFFSET_M)

        if (hasLegacy) {
            val hasHorizon =
                preferences.contains(LEGACY_KEY_HORIZON_OFFSET_PX) &&
                        preferences.contains(LEGACY_KEY_HORIZON_LANDSCAPE)

            val vehicle = VehicleProfile(
                id = UUID.randomUUID().toString(),
                name = LEGACY_VEHICLE_NAME,
                cameraHeightMeters =
                    if (preferences.contains(LEGACY_KEY_CAMERA_HEIGHT_M)) {
                        preferences.getFloat(LEGACY_KEY_CAMERA_HEIGHT_M, 0f).toDouble()
                            .takeIf { it > 0.0 }
                    } else {
                        null
                    },
                bumperOffsetMeters =
                    preferences.getFloat(
                        LEGACY_KEY_BUMPER_OFFSET_M,
                        DEFAULT_BUMPER_OFFSET_M.toFloat()
                    )
                        .toDouble()
                        .coerceIn(0.0, MAX_BUMPER_OFFSET_M),
                horizonOffsetPx =
                    if (hasHorizon) {
                        preferences.getFloat(LEGACY_KEY_HORIZON_OFFSET_PX, 0f).toDouble()
                    } else {
                        null
                    },
                horizonLandscape =
                    if (hasHorizon) {
                        preferences.getBoolean(LEGACY_KEY_HORIZON_LANDSCAPE, false)
                    } else {
                        null
                    }
            )

            vehicles = listOf(vehicle)
            activeVehicleId = vehicle.id
        }

        saveVehicles()

        preferences.edit()
            .remove(LEGACY_KEY_CAMERA_HEIGHT_M)
            .remove(LEGACY_KEY_HORIZON_OFFSET_PX)
            .remove(LEGACY_KEY_HORIZON_LANDSCAPE)
            .remove(LEGACY_KEY_BUMPER_OFFSET_M)
            .apply()
    }

    // Lưu bằng org.json (có sẵn trong Android) thay vì Gson: không phụ thuộc tên field,
    // nên R8 đổi tên lớp hay field cũng không làm hỏng dữ liệu đã lưu
    private fun saveVehicles() {
        val array = JSONArray()

        vehicles.forEach { array.put(vehicleToJson(it)) }

        prefs?.edit()
            ?.putString(KEY_VEHICLES, array.toString())
            ?.putString(KEY_ACTIVE_VEHICLE_ID, activeVehicleId)
            ?.apply()
    }

    private fun vehicleToJson(vehicle: VehicleProfile): JSONObject =
        JSONObject().apply {
            put("id", vehicle.id)
            put("name", vehicle.name)
            vehicle.cameraHeightMeters?.let { put("camera_height_m", it) }
            put("bumper_offset_m", vehicle.bumperOffsetMeters)
            vehicle.horizonOffsetPx?.let { put("horizon_offset_px", it) }
            vehicle.horizonLandscape?.let { put("horizon_landscape", it) }
        }

    private fun vehicleFromJson(json: JSONObject): VehicleProfile? {
        val id = json.optString("id").takeIf { it.isNotBlank() } ?: return null

        return VehicleProfile(
            id = id,
            name = json.optString("name").ifBlank { LEGACY_VEHICLE_NAME },
            cameraHeightMeters =
                if (json.has("camera_height_m")) json.getDouble("camera_height_m") else null,
            bumperOffsetMeters =
                json.optDouble("bumper_offset_m", DEFAULT_BUMPER_OFFSET_M)
                    .coerceIn(0.0, MAX_BUMPER_OFFSET_M),
            horizonOffsetPx =
                if (json.has("horizon_offset_px")) json.getDouble("horizon_offset_px") else null,
            horizonLandscape =
                if (json.has("horizon_landscape")) json.getBoolean("horizon_landscape") else null
        )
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
