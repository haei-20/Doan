package com.example.drivingassistant.data.local

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.provider.Settings
import com.example.drivingassistant.collision.CameraGeometry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

/**
 * Cách ước lượng khoảng cách d = f × H / h, khác nhau ở chiều cao thật H của đối tượng.
 *
 * CLASS_AVERAGE (mặc định): H là chiều cao trung bình của loại xe / người, không cần hiệu chỉnh.
 * HORIZON: đo H riêng cho từng đối tượng nhờ đường chân trời và chiều cao camera; cần hiệu
 * chỉnh cho từng xe bằng 1 xe mẫu. Xe đang chọn chưa hiệu chỉnh thì tạm dùng CLASS_AVERAGE.
 */
enum class DistanceMethod {
    CLASS_AVERAGE,
    HORIZON
}

/**
 * Cài đặt của người dùng, lưu trong SharedPreferences.
 * Mỗi giá trị theo dõi được có một StateFlow (`xxxFlow`) để ViewModel lắng nghe, kèm getter đọc
 * giá trị hiện tại cho mã không phải giao diện (VehicleAnalyzer đọc ở mỗi khung hình, worker, test).
 */
object AppSettings {

    private const val PREFS_NAME = "app_settings"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_VOICE_ALERTS = "voice_alerts"
    private const val KEY_SHOW_DETECTIONS = "show_detections"
    private const val KEY_DISTANCE_METHOD = "distance_method"
    private const val KEY_FOCAL_LENGTH_PX = "focal_length_px"
    private const val KEY_VEHICLES = "vehicles"
    private const val KEY_ACTIVE_VEHICLE_ID = "active_vehicle_id"
    private const val KEY_DEVICE_ID = "device_id"
    private const val KEY_DEVICE_NAME = "device_name"

    // Giới hạn cột device_name trên máy chủ
    const val MAX_DEVICE_NAME_LENGTH = 40

    // Khoá của bản cũ (1 bộ thông số chung, chưa có hồ sơ xe); chỉ đọc để chuyển sang hồ sơ xe
    private const val LEGACY_KEY_CAMERA_HEIGHT_M = "camera_height_m"
    private const val LEGACY_KEY_HORIZON_OFFSET_PX = "horizon_offset_px"
    private const val LEGACY_KEY_HORIZON_LANDSCAPE = "horizon_landscape"
    private const val LEGACY_KEY_BUMPER_OFFSET_M = "bumper_offset_m"

    private const val LEGACY_VEHICLE_NAME = "Xe của tôi"

    const val DEFAULT_BUMPER_OFFSET_M = VehicleProfile.DEFAULT_BUMPER_OFFSET_M
    const val MAX_BUMPER_OFFSET_M = VehicleProfile.MAX_BUMPER_OFFSET_M

    private var prefs: SharedPreferences? = null

    // Cách tính khoảng cách người dùng chọn trong Cài đặt
    private val _distanceMethod = MutableStateFlow<DistanceMethod>(DistanceMethod.CLASS_AVERAGE)
    val distanceMethodFlow: StateFlow<DistanceMethod> = _distanceMethod.asStateFlow()
    val distanceMethod: DistanceMethod
        get() = _distanceMethod.value

    // Tiêu cự camera (pixel) hiệu chỉnh bằng xe mẫu, chỉ cần khi máy không báo tiêu cự.
    // null: chưa hiệu chỉnh. Thuộc cách đường chân trời, xem [drivingCalibratedFocalPx]
    private val _calibratedFocalPx = MutableStateFlow<Double?>(null)
    val calibratedFocalPxFlow: StateFlow<Double?> = _calibratedFocalPx.asStateFlow()
    val calibratedFocalPx: Double?
        get() = _calibratedFocalPx.value

    // Các xe của người dùng, mỗi xe một bộ thông số (chiều cao camera, mũi xe, đường chân trời)
    private val _vehicles = MutableStateFlow<List<VehicleProfile>>(emptyList())
    val vehiclesFlow: StateFlow<List<VehicleProfile>> = _vehicles.asStateFlow()
    val vehicles: List<VehicleProfile>
        get() = _vehicles.value

    // Xe đang chọn ở Trang chủ; màn lái xe và màn hiệu chỉnh dùng thông số của xe này
    private val _activeVehicleId = MutableStateFlow<String?>(null)
    val activeVehicleIdFlow: StateFlow<String?> = _activeVehicleId.asStateFlow()
    val activeVehicleId: String?
        get() = _activeVehicleId.value

    val activeVehicle: VehicleProfile?
        get() = vehicles.firstOrNull { it.id == activeVehicleId }

    // Chiều cao camera và đường chân trời đã hiệu chỉnh của xe đang chọn (không phụ thuộc
    // cách tính đang chọn; màn Hiệu chỉnh dùng để xem ngay kết quả)
    val cameraGeometry: CameraGeometry?
        get() = activeVehicle?.cameraGeometry

    // Đang chọn cách đường chân trời nhưng xe đang chọn chưa hiệu chỉnh: khi lái tạm dùng
    // chiều cao trung bình theo loại xe
    val horizonNeedsCalibration: Boolean
        get() = distanceMethod == DistanceMethod.HORIZON && activeVehicle?.isCalibrated != true

    // Vị trí camera dùng khi lái: chỉ khi chọn cách đường chân trời; null = H trung bình
    val drivingGeometry: CameraGeometry?
        get() = if (distanceMethod == DistanceMethod.HORIZON) cameraGeometry else null

    // Tiêu cự hiệu chỉnh dùng khi lái: cũng thuộc cách đường chân trời, cách mặc định không
    // cần hiệu chỉnh gì (máy không báo tiêu cự thì ước lượng)
    val drivingCalibratedFocalPx: Double?
        get() = if (distanceMethod == DistanceMethod.HORIZON) calibratedFocalPx else null

    // Khoảng cách ngang từ camera tới mũi xe đang chọn (m). Cảnh báo và HUD tính khoảng
    // cách, TTC tới mũi xe = khoảng cách từ camera − giá trị này
    val bumperOffsetMeters: Double
        get() = activeVehicle?.bumperOffsetMeters ?: DEFAULT_BUMPER_OFFSET_M

    // Mã điện thoại này, app tạo 1 lần khi cài. Gửi kèm hành trình để Lịch sử biết xe
    // không có trong máy là xe của máy khác (cùng tài khoản) hay xe đã xoá trên máy này
    var deviceId: String = ""
        private set

    // Tên máy lấy từ hệ thống (tên trong "Thông tin điện thoại", không có thì hãng + mã máy)
    var defaultDeviceName: String = ""
        private set

    // Tên người dùng tự đặt; null = dùng [defaultDeviceName]
    private var customDeviceName: String? = null

    // Tên điện thoại này, hiện kèm tên xe trong Lịch sử khi xem trên máy khác;
    // luôn bằng customDeviceName ?: defaultDeviceName (cập nhật cùng lúc đổi tên)
    private val _deviceName = MutableStateFlow("")
    val deviceNameFlow: StateFlow<String> = _deviceName.asStateFlow()
    val deviceName: String
        get() = _deviceName.value

    private val _themeMode = MutableStateFlow<ThemeMode>(ThemeMode.SYSTEM)
    val themeModeFlow: StateFlow<ThemeMode> = _themeMode.asStateFlow()
    val themeMode: ThemeMode
        get() = _themeMode.value

    // Đọc tên biển báo và cảnh báo bằng giọng nói
    private val _voiceAlerts = MutableStateFlow<Boolean>(true)
    val voiceAlertsFlow: StateFlow<Boolean> = _voiceAlerts.asStateFlow()
    val voiceAlerts: Boolean
        get() = _voiceAlerts.value

    // Vẽ khung quanh biển báo / đèn nhận diện được trên camera
    private val _showDetections = MutableStateFlow<Boolean>(true)
    val showDetectionsFlow: StateFlow<Boolean> = _showDetections.asStateFlow()
    val showDetections: Boolean
        get() = _showDetections.value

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

        deviceId =
            preferences.getString(KEY_DEVICE_ID, null)
                ?: UUID.randomUUID().toString().also {
                    preferences.edit().putString(KEY_DEVICE_ID, it).apply()
                }

        defaultDeviceName = systemDeviceName(context)
        customDeviceName = preferences.getString(KEY_DEVICE_NAME, null)
        _deviceName.value = customDeviceName ?: defaultDeviceName

        _themeMode.value =
            ThemeMode.entries.firstOrNull {
                it.name == preferences.getString(KEY_THEME_MODE, null)
            } ?: ThemeMode.SYSTEM

        _voiceAlerts.value = preferences.getBoolean(KEY_VOICE_ALERTS, true)
        _showDetections.value = preferences.getBoolean(KEY_SHOW_DETECTIONS, true)

        _distanceMethod.value =
            DistanceMethod.entries.firstOrNull {
                it.name == preferences.getString(KEY_DISTANCE_METHOD, null)
            } ?: DistanceMethod.CLASS_AVERAGE

        _calibratedFocalPx.value =
            if (preferences.contains(KEY_FOCAL_LENGTH_PX)) {
                preferences.getFloat(KEY_FOCAL_LENGTH_PX, 0f).toDouble()
            } else {
                null
            }

        loadVehicles(preferences)
    }


    /**
     * Lưu kết quả hiệu chỉnh cho xe đang chọn: chiều cao camera, chiều cao xe mẫu đã nhập
     * và đường chân trời tính ra. Chưa chọn xe thì không có chỗ lưu, bỏ qua.
     */
    fun saveCalibration(
        cameraHeightMeters: Double,
        referenceHeightMeters: Double?,
        geometry: CameraGeometry
    ) {
        val vehicle = activeVehicle ?: return

        replaceVehicle(vehicle.calibrated(cameraHeightMeters, referenceHeightMeters, geometry))
    }

    /** Xoá đường chân trời của xe đang chọn (giữ chiều cao đã nhập để hiệu chỉnh lại). */
    fun clearCalibration() {
        val vehicle = activeVehicle ?: return

        replaceVehicle(vehicle.withoutCalibration())
    }

    // ---------------- Hồ sơ xe ----------------

    /** Thêm xe mới và chọn luôn xe đó. */
    fun addVehicle(
        name: String,
        bumperOffsetMeters: Double
    ): VehicleProfile {
        val vehicle = VehicleProfile(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            cameraHeightMeters = null,
            bumperOffsetMeters = bumperOffsetMeters
        )

        _vehicles.value = vehicles + vehicle
        _activeVehicleId.value = vehicle.id
        saveVehicles()

        return vehicle
    }

    fun updateVehicle(
        id: String,
        name: String,
        bumperOffsetMeters: Double
    ) {
        val vehicle = vehicles.firstOrNull { it.id == id } ?: return

        replaceVehicle(vehicle.edited(name, bumperOffsetMeters))
    }

    /** Xoá xe; xoá đúng xe đang chọn thì chọn xe đầu tiên còn lại. */
    fun deleteVehicle(id: String) {
        _vehicles.value = vehicles.filterNot { it.id == id }

        if (activeVehicleId == id) {
            _activeVehicleId.value = vehicles.firstOrNull()?.id
        }

        saveVehicles()
    }

    fun selectVehicle(id: String) {
        if (vehicles.none { it.id == id }) {
            return
        }

        _activeVehicleId.value = id
        saveVehicles()
    }

    private fun replaceVehicle(vehicle: VehicleProfile) {
        _vehicles.value = vehicles.map { if (it.id == vehicle.id) vehicle else it }
        saveVehicles()
    }

    private fun loadVehicles(preferences: SharedPreferences) {
        val json = preferences.getString(KEY_VEHICLES, null)

        if (json == null) {
            migrateLegacySettings(preferences)
            return
        }

        _vehicles.value =
            try {
                val array = JSONArray(json)

                (0 until array.length()).mapNotNull { index ->
                    vehicleFromJson(array.getJSONObject(index))
                }
            } catch (e: Exception) {
                // Dữ liệu hỏng: bỏ qua thay vì làm app không mở được
                emptyList()
            }

        _activeVehicleId.value =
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

            _vehicles.value = listOf(vehicle)
            _activeVehicleId.value = vehicle.id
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
            vehicle.referenceHeightMeters?.let { put("reference_height_m", it) }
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
                if (json.has("horizon_landscape")) json.getBoolean("horizon_landscape") else null,
            referenceHeightMeters =
                if (json.has("reference_height_m")) json.getDouble("reference_height_m") else null
        )
    }

    /** value = null: xoá hiệu chỉnh, quay về tiêu cự mặc định. */
    fun updateCalibratedFocalPx(value: Double?) {
        require(value == null || value > 0.0) { "Tiêu cự phải lớn hơn 0" }

        _calibratedFocalPx.value = value

        prefs?.edit()?.apply {
            if (value == null) {
                remove(KEY_FOCAL_LENGTH_PX)
            } else {
                putFloat(KEY_FOCAL_LENGTH_PX, value.toFloat())
            }
        }?.apply()
    }

    fun updateDistanceMethod(value: DistanceMethod) {
        _distanceMethod.value = value
        prefs?.edit()?.putString(KEY_DISTANCE_METHOD, value.name)?.apply()
    }

    fun updateThemeMode(value: ThemeMode) {
        _themeMode.value = value
        prefs?.edit()?.putString(KEY_THEME_MODE, value.name)?.apply()
    }

    /** Đặt tên điện thoại này; để trống = quay về tên mặc định của hệ thống. */
    fun updateDeviceName(name: String) {
        val trimmed = name.trim().take(MAX_DEVICE_NAME_LENGTH)

        customDeviceName = trimmed.takeIf { it.isNotEmpty() && it != defaultDeviceName }
        _deviceName.value = customDeviceName ?: defaultDeviceName

        val editor = prefs?.edit() ?: return

        if (customDeviceName == null) {
            editor.remove(KEY_DEVICE_NAME)
        } else {
            editor.putString(KEY_DEVICE_NAME, customDeviceName)
        }

        editor.apply()
    }

    private fun systemDeviceName(context: Context): String {
        val userVisibleName =
            try {
                Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)
            } catch (e: Exception) {
                null
            }

        val name =
            userVisibleName?.trim()?.takeIf { it.isNotEmpty() }
                ?: run {
                    val manufacturer = Build.MANUFACTURER.orEmpty().trim()
                    val model = Build.MODEL.orEmpty().trim()

                    if (model.startsWith(manufacturer, ignoreCase = true)) {
                        model
                    } else {
                        "$manufacturer $model".trim()
                    }
                        .replaceFirstChar { it.uppercase() }
                        .ifEmpty { "Điện thoại" }
                }

        return name.take(MAX_DEVICE_NAME_LENGTH)
    }

    fun updateVoiceAlerts(value: Boolean) {
        _voiceAlerts.value = value
        prefs?.edit()?.putBoolean(KEY_VOICE_ALERTS, value)?.apply()
    }

    fun updateShowDetections(value: Boolean) {
        _showDetections.value = value
        prefs?.edit()?.putBoolean(KEY_SHOW_DETECTIONS, value)?.apply()
    }
}
