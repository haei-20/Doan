package com.example.drivingassistant.screen.driving

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.drivingassistant.collision.CollisionSceneState
import com.example.drivingassistant.collision.CollisionWarning
import com.example.drivingassistant.collision.CollisionWarnings
import com.example.drivingassistant.collision.DistanceMethod
import com.example.drivingassistant.collision.VehicleFrame
import com.example.drivingassistant.data.local.AppSettings
import com.example.drivingassistant.data.repository.DeviceDrivingRepository
import com.example.drivingassistant.data.repository.DrivingRepository
import com.example.drivingassistant.detection.CameraVision
import com.example.drivingassistant.detection.Detection
import com.example.drivingassistant.detection.DetectionResult
import com.example.drivingassistant.detection.DrivingVision
import com.example.drivingassistant.detection.TrafficLightColor
import com.example.drivingassistant.detection.TrafficSceneState
import com.example.drivingassistant.detection.TrafficSignCatalog
import com.example.drivingassistant.model.GpsStatus
import com.example.drivingassistant.model.WarningSeverity
import com.example.drivingassistant.service.WarningNotifier
import com.example.drivingassistant.service.WarningPlayer
import com.example.drivingassistant.widget.CameraFrame
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.Executor

/** Cảnh báo đang hiện trên banner. */
data class ActiveAlert(
    val message: String,
    val severity: WarningSeverity
)

/** Những gì HUD hiển thị ở một thời điểm. */
data class DrivingHudState(
    val alert: ActiveAlert? = null,
    val lightColor: TrafficLightColor? = null,
    val signs: List<Detection> = emptyList(),
    val gpsStatus: GpsStatus = GpsStatus.GOOD,
    val detectionError: String? = null,
    val vehicleError: String? = null,
    // Chọn đo từng vật nhưng đang phải tính theo loại vật
    val distanceNotice: String? = null,
    val endTripError: String? = null,
    val isEndingTrip: Boolean = false
)

/**
 * detection: khung hình gần nhất của nhánh biển báo / đèn.
 * vehicleFrame, collision: khung hình gần nhất của nhánh va chạm; null = model xe chưa xử lý
 * khung nào (đang nạp hoặc không có model), khi đó không vẽ hộp xe.
 */
data class DrivingUiState(
    val hud: DrivingHudState = DrivingHudState(),
    val detection: DetectionResult? = null,
    val vehicleFrame: VehicleFrame? = null,
    val collision: CollisionSceneState? = null,
    val isTripEnded: Boolean = false
)

/**
 * Màn lái xe: nhận kết quả hai nhánh phân tích ảnh, phát và gửi cảnh báo, kết thúc chuyến.
 * Giữ model và giọng đọc, nên giao diện dựng lại (vd. xoay máy) không phải nạp lại model.
 */
class DrivingViewModel(
    private val repository: DrivingRepository,
    private val player: WarningPlayer,
    createVision: (DrivingVision.Listener) -> DrivingVision
) : ViewModel() {

    private val _uiState = MutableStateFlow(DrivingUiState())
    val uiState: StateFlow<DrivingUiState> = _uiState.asStateFlow()

    // Compose state, giao diện tự vẽ lại khi đổi
    val showDetections: Boolean
        get() = AppSettings.showDetections

    // Số cảnh báo đã phát trong hành trình này
    private var warningCount = 0

    private var hideAlertJob: Job? = null

    private val vision = createVision(
        object : DrivingVision.Listener {

            override fun onSigns(result: DetectionResult, state: TrafficSceneState) {
                _uiState.update {
                    it.copy(
                        detection = result,
                        hud = it.hud.copy(
                            lightColor = state.lightColor,
                            signs = state.currentSigns
                        )
                    )
                }

                announceNewSigns(state)
            }

            override fun onSignsError(message: String) {
                updateHud { it.copy(detectionError = message) }
            }

            override fun onVehicles(frame: VehicleFrame, state: CollisionSceneState) {
                _uiState.update {
                    it.copy(
                        vehicleFrame = frame,
                        collision = state,
                        hud = it.hud.copy(distanceNotice = distanceNotice(state))
                    )
                }

                val speedKmh = repository.gpsData.value.speedKmh

                CollisionWarnings.decide(state, speedKmh)?.let { playWarning(it) }
            }

            override fun onVehiclesError(message: String) {
                updateHud { it.copy(vehicleError = message) }
            }
        }
    )

    /** Camera gọi [onFrame] trên executor này. */
    val frameExecutor: Executor
        get() = vision.executor

    init {
        repository.startTracking()

        viewModelScope.launch {
            repository.gpsData.collect { gps ->
                updateHud { it.copy(gpsStatus = gps.status) }
            }
        }
    }

    fun onFrame(frame: CameraFrame) {
        vision.analyze(frame)
    }

    fun endTrip() {
        if (_uiState.value.hud.isEndingTrip) {
            return
        }

        viewModelScope.launch {
            updateHud { it.copy(isEndingTrip = true, endTripError = null) }

            try {
                repository.endTrip(warningCount)
                _uiState.update { it.copy(isTripEnded = true) }

            } catch (e: CancellationException) {
                throw e

            } catch (e: Exception) {
                updateHud { it.copy(endTripError = "Không thể kết thúc hành trình") }

            } finally {
                updateHud { it.copy(isEndingTrip = false) }
            }
        }
    }

    override fun onCleared() {
        // Rời màn lái xe vì bị đăng xuất (phiên hết hạn): kết thúc hành trình,
        // gửi lên máy chủ khi đăng nhập lại
        if (repository.isTripRunning && !repository.isLoggedIn) {
            repository.endTripLater(warningCount)
        }

        vision.close()
        player.release()
    }

    private fun playWarning(warning: CollisionWarning) {
        val played = announce(
            key = warning.key,
            message = warning.message,
            severity = warning.severity,
            cooldownMs = warning.cooldownMs
        )

        if (!played) {
            return
        }

        warningCount++
        showAlert(ActiveAlert(warning.message, warning.severity))

        viewModelScope.launch {
            repository.sendWarning(warning)
        }
    }

    /** Banner tự ẩn sau vài giây; cảnh báo mới thay banner cũ và hẹn giờ ẩn lại từ đầu. */
    private fun showAlert(alert: ActiveAlert) {
        hideAlertJob?.cancel()

        updateHud { it.copy(alert = alert) }

        hideAlertJob = viewModelScope.launch {
            delay(ALERT_VISIBLE_MS)
            updateHud { it.copy(alert = null) }
        }
    }

    /**
     * Đọc tên các biển báo vừa xuất hiện, nhiều biển thì đọc lần lượt.
     * Biển chưa có tên trong danh mục thì chỉ hiện thẻ, không đọc.
     */
    private fun announceNewSigns(state: TrafficSceneState) {
        state.newSigns.filter { TrafficSignCatalog.hasName(it.label) }.forEach { sign ->
            announce(
                key = "sign_${sign.label}",
                message = TrafficSignCatalog.displayName(sign.label),
                severity = WarningSeverity.ATTENTION,
                cooldownMs = SIGN_COOLDOWN_MS
            )
        }

        // Đọc màu đèn khi thấy đèn mới hoặc đèn chuyển màu. Cooldown theo từng màu để đèn
        // chập chờn (mất rồi thấy lại cùng màu) không bị đọc lặp
        state.newLightColor?.let { color ->
            announce(
                key = "light_${color.name}",
                message = TrafficSignCatalog.lightName(color),
                severity = WarningSeverity.ATTENTION,
                cooldownMs = LIGHT_COOLDOWN_MS
            )
        }
    }

    /** WarningPlayer tự chống lặp theo key + cooldown; false = vừa phát, bỏ qua. */
    private fun announce(
        key: String,
        message: String,
        severity: WarningSeverity,
        cooldownMs: Long
    ): Boolean {
        // Bật / tắt giọng đọc theo Cài đặt
        player.voiceEnabled = AppSettings.voiceAlerts

        return player.notifyWarning(
            warningKey = key,
            message = message,
            severity = severity,
            cooldownMs = cooldownMs
        )
    }

    /** Không âm thầm đổi cách tính: chọn đo từng vật mà không đo được thì nói rõ. */
    private fun distanceNotice(state: CollisionSceneState): String? =
        when {
            AppSettings.distanceMethod == DistanceMethod.CLASS_HEIGHT -> null
            state.geometryApplied -> null

            AppSettings.cameraGeometry == null ->
                "Xe chưa hiệu chỉnh, khoảng cách tính theo loại vật"

            else ->
                "Khung hình khác lúc hiệu chỉnh, khoảng cách tính theo loại vật"
        }

    private fun updateHud(change: (DrivingHudState) -> DrivingHudState) {
        _uiState.update { it.copy(hud = change(it.hud)) }
    }

    companion object {

        // Thời gian banner cảnh báo hiện trên màn hình
        private const val ALERT_VISIBLE_MS = 4_000L

        private const val SIGN_COOLDOWN_MS = 15_000L
        private const val LIGHT_COOLDOWN_MS = 10_000L

        /** Bản dùng thật: GPS, giọng đọc và hai model trên điện thoại. */
        fun create(context: Context): DrivingViewModel {
            val appContext = context.applicationContext
            val repository = DeviceDrivingRepository(appContext)

            return DrivingViewModel(
                repository = repository,
                player = WarningNotifier(appContext)
            ) { listener ->
                CameraVision(
                    context = appContext,
                    gps = { repository.gpsData.value },
                    cameraGeometry = { AppSettings.cameraGeometry },
                    bumperOffsetMeters = { AppSettings.bumperOffsetMeters },
                    listener = listener
                )
            }
        }
    }
}
