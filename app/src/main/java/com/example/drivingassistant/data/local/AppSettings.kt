package com.example.drivingassistant.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.drivingassistant.collision.CameraGeometry
import com.example.drivingassistant.collision.DistanceMethod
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
    private const val KEY_DISTANCE_METHOD = "distance_method"
    // Tiêu cự hiệu chỉnh của bản cũ; chỉ dùng để xoá giá trị cũ
    private const val LEGACY_KEY_FOCAL_LENGTH_PX = "focal_length_px"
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

    // Các xe của người dùng, mỗi xe một bộ thông số (mũi xe, hiệu chỉnh camera)
    var vehicles by mutableStateOf<List<VehicleProfile>>(emptyList())
        private set

    // Xe đang chọn ở Trang chủ; màn lái xe và màn Hiệu chỉnh dùng thông số của xe này
    var activeVehicleId by mutableStateOf<String?>(null)
        private set

    val activeVehicle: VehicleProfile?
        get() = vehicles.firstOrNull { it.id == activeVehicleId }

    // Khoảng cách ngang từ camera tới mũi xe đang chọn (m). Cảnh báo và HUD tính khoảng
    // cách, TTC tới mũi xe = khoảng cách từ camera − giá trị này
    val bumperOffsetMeters: Double
        get() = activeVehicle?.bumperOffsetMeters ?: DEFAULT_BUMPER_OFFSET_M

    // Cách tính khoảng cách
    var distanceMethod by mutableStateOf(DistanceMethod.DEFAULT)
        private set

    // Vị trí camera dùng khi lái. null: đang chọn cách theo loại vật, hoặc xe đang chọn
    // chưa hiệu chỉnh nên vẫn phải tính theo loại vật
    val cameraGeometry: CameraGeometry?
        get() = when (distanceMethod) {
            DistanceMethod.CLASS_HEIGHT -> null
            DistanceMethod.OBJECT_HEIGHT -> activeVehicle?.cameraGeometry
        }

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

        distanceMethod =
            DistanceMethod.fromName(preferences.getString(KEY_DISTANCE_METHOD, null))

        // Tiêu cự giờ lấy từ thông số camera của máy, bỏ giá trị hiệu chỉnh cũ
        if (preferences.contains(LEGACY_KEY_FOCAL_LENGTH_PX)) {
            preferences.edit().remove(LEGACY_KEY_FOCAL_LENGTH_PX).apply()
        }

        loadVehicles(preferences)
    }


    // ---------------- Hồ sơ xe ----------------

    /** Thêm xe mới và chọn luôn xe đó. */
    fun addVehicle(
        name: String,
        bumperOffsetMeters: Double,
        cameraHeightMeters: Double? = null,
        referenceHeightMeters: Double? = null
    ): VehicleProfile {
        val vehicle = VehicleProfile(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            bumperOffsetMeters = bumperOffsetMeters,
            cameraHeightMeters = cameraHeightMeters,
            referenceHeightMeters = referenceHeightMeters
        )

        vehicles = vehicles + vehicle
        activeVehicleId = vehicle.id
        saveVehicles()

        return vehicle
    }

    fun updateVehicle(
        id: String,
        name: String,
        bumperOffsetMeters: Double,
        cameraHeightMeters: Double?,
        referenceHeightMeters: Double?
    ) {
        val vehicle = vehicles.firstOrNull { it.id == id } ?: return

        replaceVehicle(
            vehicle.edited(name, bumperOffsetMeters, cameraHeightMeters, referenceHeightMeters)
        )
    }

    /**
     * Lưu kết quả hiệu chỉnh cho xe đang chọn; null = xoá, xe đó quay về tính theo loại vật.
     * Chưa chọn xe thì không có chỗ lưu, bỏ qua.
     */
    fun updateCameraGeometry(value: CameraGeometry?) {
        val vehicle = activeVehicle ?: return

        replaceVehicle(vehicle.withGeometry(value))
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
     * Bản cũ lưu 1 bộ thông số chung cho cả app.
     * Lần đầu mở bản mới: chuyển bộ đó thành xe "Xe của tôi" để không mất thông số.
     */
    private fun migrateLegacySettings(preferences: SharedPreferences) {
        val hasLegacy =
            preferences.contains(LEGACY_KEY_CAMERA_HEIGHT_M) ||
                    preferences.contains(LEGACY_KEY_BUMPER_OFFSET_M)

        if (hasLegacy) {
            val vehicle = VehicleProfile(
                id = UUID.randomUUID().toString(),
                name = LEGACY_VEHICLE_NAME,
                bumperOffsetMeters =
                    preferences.getFloat(
                        LEGACY_KEY_BUMPER_OFFSET_M,
                        DEFAULT_BUMPER_OFFSET_M.toFloat()
                    )
                        .toDouble()
                        .coerceIn(0.0, MAX_BUMPER_OFFSET_M)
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
            put("bumper_offset_m", vehicle.bumperOffsetMeters)
            vehicle.cameraHeightMeters?.let { put("camera_height_m", it) }
            vehicle.referenceHeightMeters?.let { put("reference_height_m", it) }
            vehicle.horizonOffsetPx?.let { put("horizon_offset_px", it) }
            vehicle.horizonLandscape?.let { put("horizon_landscape", it) }
        }

    private fun vehicleFromJson(json: JSONObject): VehicleProfile? {
        val id = json.optString("id").takeIf { it.isNotBlank() } ?: return null

        return VehicleProfile(
            id = id,
            name = json.optString("name").ifBlank { LEGACY_VEHICLE_NAME },
            bumperOffsetMeters =
                json.optDouble("bumper_offset_m", DEFAULT_BUMPER_OFFSET_M)
                    .coerceIn(0.0, MAX_BUMPER_OFFSET_M),
            cameraHeightMeters =
                json.optDouble("camera_height_m")
                    .takeIf { it in VehicleProfile.CAMERA_HEIGHT_RANGE_M },
            referenceHeightMeters =
                json.optDouble("reference_height_m")
                    .takeIf { it in VehicleProfile.REFERENCE_HEIGHT_RANGE_M },
            horizonOffsetPx =
                json.optDouble("horizon_offset_px").takeIf { it.isFinite() },
            horizonLandscape =
                if (json.has("horizon_landscape")) json.optBoolean("horizon_landscape") else null
        )
    }

    fun updateDistanceMethod(value: DistanceMethod) {
        distanceMethod = value
        prefs?.edit()?.putString(KEY_DISTANCE_METHOD, value.name)?.apply()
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
