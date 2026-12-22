package com.example.drivingassistant.data.local

import android.content.Context
import android.content.SharedPreferences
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

    // File riêng, loại khỏi sao lưu Android (res/xml): khôi phục sang điện thoại mới thì phải
    // có mã mới, nếu không hiệu chỉnh của máy cũ sẽ bị coi là của máy mới
    private const val DEVICE_PREFS_NAME = "device_identity"
    private const val KEY_DEVICE_ID = "device_id"

    // Theo tài khoản: thêm "_<mã người dùng>" vào sau khoá
    private const val KEY_ACCOUNT_VEHICLES = "account_vehicles"
    private const val KEY_ACCOUNT_ACTIVE_VEHICLE_ID = "account_active_vehicle_id"
    private const val KEY_ACCOUNT_UNSYNCED_VEHICLES = "account_unsynced_vehicles"

    // Bản cũ đã ghi, không còn dùng
    private const val LEGACY_KEY_DEVICE_NAME = "device_name"

    // Khoá của bản cũ (xe lưu chung cho máy, tiêu cự chung cho mọi xe); chỉ đọc để chuyển
    // vào tài khoản đăng nhập đầu tiên, xem [claimDeviceVehicles]
    private const val LEGACY_KEY_FOCAL_LENGTH_PX = "focal_length_px"
    private const val LEGACY_KEY_VEHICLES = "vehicles"
    private const val LEGACY_KEY_ACTIVE_VEHICLE_ID = "active_vehicle_id"

    // Khoá của bản cũ hơn nữa (1 bộ thông số chung, chưa có hồ sơ xe); chỉ đọc để chuyển sang hồ sơ xe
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

    // Tài khoản đang mở; null = chưa đăng nhập, khi đó không có xe nào
    private var accountId: Long? = null

    // Mã các xe đã sửa trên máy nhưng máy chủ chưa nhận
    private var unsyncedIds: Set<String> = emptySet()

    // Tiêu cự hiệu chỉnh của xe đang chọn, chỉ có khi máy không báo tiêu cự.
    // Thuộc cách đường chân trời, xem [drivingCalibratedFocalPx]
    val calibratedFocalPx: Double?
        get() = activeVehicle?.usableFocalPx

    // Các xe của tài khoản đang mở, mỗi xe một bộ thông số (chiều cao camera, mũi xe, đường
    // chân trời). Đây là bản lưu trên máy để lái được khi mất mạng; máy chủ giữ bản chính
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

    // Mã điện thoại này, app tạo 1 lần khi cài. Lưu kèm hiệu chỉnh để điện thoại khác cùng
    // tài khoản biết hiệu chỉnh đó không dùng được với camera của mình
    var deviceId: String = ""
        private set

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

        val devicePreferences =
            context.applicationContext.getSharedPreferences(
                DEVICE_PREFS_NAME,
                Context.MODE_PRIVATE
            )

        deviceId =
            devicePreferences.getString(KEY_DEVICE_ID, null)
                ?: UUID.randomUUID().toString().also {
                    devicePreferences.edit().putString(KEY_DEVICE_ID, it).apply()
                }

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

        preferences.edit()
            .remove(LEGACY_KEY_DEVICE_NAME)
            .remove(KEY_DEVICE_ID)
            .apply()

        migrateLegacySettings(preferences)
    }

    /**
     * Lưu kết quả hiệu chỉnh cho xe đang chọn: chiều cao camera, chiều cao xe mẫu đã nhập,
     * đường chân trời và tiêu cự tính ra (null = dùng tiêu cự máy báo). Chưa chọn xe thì
     * không có chỗ lưu, bỏ qua.
     */
    @Synchronized
    fun saveCalibration(
        cameraHeightMeters: Double,
        referenceHeightMeters: Double?,
        geometry: CameraGeometry,
        focalPx: Double?
    ) {
        require(focalPx == null || focalPx > 0.0) { "Tiêu cự phải lớn hơn 0" }

        val vehicle = activeVehicle ?: return

        replaceVehicle(
            vehicle.calibrated(
                cameraHeightMeters,
                referenceHeightMeters,
                geometry,
                focalPx,
                deviceId
            )
        )
    }

    /** Xoá đường chân trời và tiêu cự của xe đang chọn (giữ chiều cao đã nhập). */
    @Synchronized
    fun clearCalibration() {
        val vehicle = activeVehicle ?: return

        replaceVehicle(vehicle.withoutCalibration())
    }

    // ---------------- Tài khoản ----------------

    /**
     * Chuyển sang xe của tài khoản [userId]; null = đăng xuất, không còn xe nào.
     * [AuthSession] gọi khi đăng nhập, đăng xuất và lúc mở app.
     */
    @Synchronized
    fun openAccount(userId: Long?) {
        if (userId == accountId) {
            return
        }

        accountId = userId
        unsyncedIds = emptySet()
        _activeVehicleId.value = null
        _vehicles.value = emptyList()

        val preferences = prefs

        if (userId == null || preferences == null) {
            return
        }

        val loaded = vehiclesFromJson(preferences.getString("${KEY_ACCOUNT_VEHICLES}_$userId", null))

        unsyncedIds =
            preferences.getStringSet("${KEY_ACCOUNT_UNSYNCED_VEHICLES}_$userId", null)
                .orEmpty()
                .toSet()

        setVehicles(
            loaded,
            preferences.getString("${KEY_ACCOUNT_ACTIVE_VEHICLE_ID}_$userId", null)
        )

        claimDeviceVehicles(preferences)
    }

    /** Xoá bản lưu trên máy của tài khoản (khi xoá tài khoản). */
    @Synchronized
    fun forgetAccount(userId: Long) {
        prefs?.edit()
            ?.remove("${KEY_ACCOUNT_VEHICLES}_$userId")
            ?.remove("${KEY_ACCOUNT_ACTIVE_VEHICLE_ID}_$userId")
            ?.remove("${KEY_ACCOUNT_UNSYNCED_VEHICLES}_$userId")
            ?.apply()
    }

    /**
     * Bản cũ lưu xe chung cho máy, không gắn tài khoản: tài khoản đăng nhập đầu tiên sau khi
     * cập nhật nhận các xe đó (gửi lên máy chủ ở lần đồng bộ tới), tài khoản sau không thấy.
     */
    private fun claimDeviceVehicles(preferences: SharedPreferences) {
        val json = preferences.getString(LEGACY_KEY_VEHICLES, null) ?: return

        val focal =
            if (preferences.contains(LEGACY_KEY_FOCAL_LENGTH_PX)) {
                preferences.getFloat(LEGACY_KEY_FOCAL_LENGTH_PX, 0f).toDouble().takeIf { it > 0.0 }
            } else {
                null
            }

        val claimed =
            vehiclesFromJson(json)
                .filter { old -> vehicles.none { it.id == old.id } }
                .map { old ->
                    if (old.horizonOffsetPx == null) {
                        old
                    } else {
                        old.copy(calibratedFocalPx = focal, calibratedDeviceId = deviceId)
                    }
                }

        unsyncedIds = unsyncedIds + claimed.map { it.id }
        setVehicles(
            vehicles + claimed,
            activeVehicleId ?: preferences.getString(LEGACY_KEY_ACTIVE_VEHICLE_ID, null)
        )
        saveVehicles()

        preferences.edit()
            .remove(LEGACY_KEY_VEHICLES)
            .remove(LEGACY_KEY_ACTIVE_VEHICLE_ID)
            .remove(LEGACY_KEY_FOCAL_LENGTH_PX)
            .apply()
    }

    // ---------------- Đồng bộ với máy chủ ----------------
    // userId: tài khoản lúc bắt đầu gửi. Đổi tài khoản giữa chừng thì bỏ kết quả

    /** Các xe đã sửa trên máy, chờ gửi lên máy chủ. */
    @Synchronized
    fun unsyncedVehicles(userId: Long): List<VehicleProfile> =
        if (userId == accountId) vehicles.filter { it.id in unsyncedIds } else emptyList()

    /** Máy chủ đã nhận [sent]; xe bị sửa tiếp trong lúc gửi thì vẫn chờ gửi lại. */
    @Synchronized
    fun markSynced(userId: Long, sent: VehicleProfile) {
        if (userId != accountId || vehicles.firstOrNull { it.id == sent.id } != sent) {
            return
        }

        unsyncedIds = unsyncedIds - sent.id
        saveVehicles()
    }

    /** Thay xe [oldId] bằng [vehicle] (đổi mã hoặc tên theo yêu cầu của máy chủ), chờ gửi lại. */
    @Synchronized
    fun replaceUnsynced(userId: Long, oldId: String, vehicle: VehicleProfile) {
        if (userId != accountId) {
            return
        }

        unsyncedIds = unsyncedIds - oldId + vehicle.id
        setVehicles(
            vehicles.map { if (it.id == oldId) vehicle else it },
            if (activeVehicleId == oldId) vehicle.id else activeVehicleId
        )
        saveVehicles()
    }

    /**
     * Nhận danh sách xe của máy chủ. Xe đang chờ gửi giữ bản trên máy; xe không còn trên máy
     * chủ (đã xoá ở điện thoại khác) thì bỏ.
     */
    @Synchronized
    fun mergeServerVehicles(userId: Long, server: List<VehicleProfile>) {
        if (userId != accountId) {
            return
        }

        val waiting = vehicles.filter { it.id in unsyncedIds }.associateBy { it.id }
        val serverIds = server.map { it.id }.toSet()

        setVehicles(
            server.map { waiting[it.id] ?: it } + waiting.values.filter { it.id !in serverIds },
            activeVehicleId
        )
        saveVehicles()
    }

    /** Đổi danh sách xe; xe đang chọn không còn thì chọn xe đầu tiên. */
    private fun setVehicles(list: List<VehicleProfile>, activeId: String?) {
        _vehicles.value = list.map { it.forDevice(deviceId) }
        _activeVehicleId.value =
            activeId?.takeIf { id -> list.any { it.id == id } } ?: list.firstOrNull()?.id
    }

    // ---------------- Hồ sơ xe ----------------

    /** Thêm xe mới và chọn luôn xe đó. */
    @Synchronized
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

        unsyncedIds = unsyncedIds + vehicle.id
        _vehicles.value = vehicles + vehicle
        _activeVehicleId.value = vehicle.id
        saveVehicles()

        return vehicle
    }

    @Synchronized
    fun updateVehicle(
        id: String,
        name: String,
        bumperOffsetMeters: Double
    ) {
        val vehicle = vehicles.firstOrNull { it.id == id } ?: return

        replaceVehicle(vehicle.edited(name, bumperOffsetMeters))
    }

    /** Xoá xe khỏi máy; xoá đúng xe đang chọn thì chọn xe đầu tiên còn lại. */
    @Synchronized
    fun deleteVehicle(id: String) {
        unsyncedIds = unsyncedIds - id
        setVehicles(vehicles.filterNot { it.id == id }, activeVehicleId)
        saveVehicles()
    }

    @Synchronized
    fun selectVehicle(id: String) {
        if (vehicles.none { it.id == id }) {
            return
        }

        _activeVehicleId.value = id
        saveVehicles()
    }

    private fun replaceVehicle(vehicle: VehicleProfile) {
        unsyncedIds = unsyncedIds + vehicle.id
        _vehicles.value = vehicles.map { if (it.id == vehicle.id) vehicle else it }
        saveVehicles()
    }

    private fun vehiclesFromJson(json: String?): List<VehicleProfile> {
        if (json == null) {
            return emptyList()
        }

        return try {
            val array = JSONArray(json)

            (0 until array.length()).mapNotNull { index ->
                vehicleFromJson(array.getJSONObject(index))
            }
        } catch (e: Exception) {
            // Dữ liệu hỏng: bỏ qua thay vì làm app không mở được
            emptyList()
        }
    }

    /**
     * Bản đầu tiên lưu 1 bộ chiều cao camera, đường chân trời, mũi xe chung cho cả app:
     * chuyển bộ đó thành xe "Xe của tôi", chờ tài khoản đăng nhập nhận ([claimDeviceVehicles]).
     */
    private fun migrateLegacySettings(preferences: SharedPreferences) {
        val hasLegacy =
            preferences.contains(LEGACY_KEY_CAMERA_HEIGHT_M) ||
                    preferences.contains(LEGACY_KEY_BUMPER_OFFSET_M)

        if (hasLegacy && !preferences.contains(LEGACY_KEY_VEHICLES)) {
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

            preferences.edit()
                .putString(LEGACY_KEY_VEHICLES, JSONArray().put(vehicleToJson(vehicle)).toString())
                .apply()
        }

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
        val userId = accountId ?: return
        val array = JSONArray()

        vehicles.forEach { array.put(vehicleToJson(it)) }

        prefs?.edit()
            ?.putString("${KEY_ACCOUNT_VEHICLES}_$userId", array.toString())
            ?.putString("${KEY_ACCOUNT_ACTIVE_VEHICLE_ID}_$userId", activeVehicleId)
            ?.putStringSet("${KEY_ACCOUNT_UNSYNCED_VEHICLES}_$userId", unsyncedIds)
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
            vehicle.calibratedFocalPx?.let { put("calibrated_focal_px", it) }
            vehicle.calibratedDeviceId?.let { put("calibrated_device_id", it) }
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
                if (json.has("reference_height_m")) json.getDouble("reference_height_m") else null,
            calibratedFocalPx =
                if (json.has("calibrated_focal_px")) json.getDouble("calibrated_focal_px") else null,
            calibratedDeviceId =
                if (json.has("calibrated_device_id")) json.getString("calibrated_device_id") else null
        )
    }

    fun updateDistanceMethod(value: DistanceMethod) {
        _distanceMethod.value = value
        prefs?.edit()?.putString(KEY_DISTANCE_METHOD, value.name)?.apply()
    }

    fun updateThemeMode(value: ThemeMode) {
        _themeMode.value = value
        prefs?.edit()?.putString(KEY_THEME_MODE, value.name)?.apply()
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
