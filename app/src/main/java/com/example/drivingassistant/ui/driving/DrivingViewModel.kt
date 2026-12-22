package com.example.drivingassistant.ui.driving

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.drivingassistant.DrivingAssistantApplication
import com.example.drivingassistant.collision.CollisionSceneState
import com.example.drivingassistant.collision.CollisionWarning
import com.example.drivingassistant.collision.CollisionWarnings
import com.example.drivingassistant.collision.VehicleFrame
import com.example.drivingassistant.data.model.WarningSeverity
import com.example.drivingassistant.data.repository.AuthRepository
import com.example.drivingassistant.data.repository.SettingsRepository
import com.example.drivingassistant.detection.DetectionResult
import com.example.drivingassistant.detection.DrivingVision
import com.example.drivingassistant.detection.TrafficLightColor
import com.example.drivingassistant.detection.TrafficSceneState
import com.example.drivingassistant.detection.TrafficSignCatalog
import com.example.drivingassistant.di.createDrivingTrip
import com.example.drivingassistant.di.createDrivingVision
import com.example.drivingassistant.di.createWarningPlayer
import com.example.drivingassistant.service.WarningPlayer
import com.example.drivingassistant.detection.CameraFrame
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.Executor

/**
 * Màn lái xe: bắt đầu theo dõi GPS, nhận kết quả hai nhánh phân tích ảnh, đọc tên biển báo,
 * phát và gửi cảnh báo va chạm, kết thúc hành trình.
 *
 * Giữ hai model và giọng đọc suốt màn lái xe; đóng chúng trong [onCleared].
 * createVision: tạo hai nhánh phân tích ảnh, kết quả trả về listener trên luồng chính.
 */
class DrivingViewModel(
    private val trip: DrivingTrip,
    private val authRepository: AuthRepository,
    private val settingsRepository: SettingsRepository,
    private val player: WarningPlayer,
    createVision: (DrivingVision.Listener) -> DrivingVision
) : ViewModel() {

    init {
        // GPS + quãng đường nằm ở TripTracking (chạy kèm dịch vụ nền),
        // không mất khi giao diện dựng lại hay khi chuyển sang app khác
        trip.startTracking()
    }

    private val _uiState = MutableStateFlow(DrivingUiState(gpsStatus = trip.gpsData.value.status))
    val uiState: StateFlow<DrivingUiState> = _uiState.asStateFlow()

    /** Vẽ khung các biển báo / đèn / xe nhận diện được (tắt được trong Cài đặt). */
    val showDetections: StateFlow<Boolean> = settingsRepository.showDetections

    private val vision = createVision(
        object : DrivingVision.Listener {

            override fun onSigns(result: DetectionResult, state: TrafficSceneState) {
                _uiState.update { it.copy(detectionResult = result, sceneState = state) }

                announceNewSigns(state)
            }

            override fun onSignsError(message: String) {
                _uiState.update { it.copy(detectionError = message) }
            }

            override fun onVehicles(frame: VehicleFrame, state: CollisionSceneState) {
                _uiState.update {
                    it.copy(vehicleFrame = frame, collisionState = state, vehicleProcessed = true)
                }

                // Tối đa 1 cảnh báo nhánh va chạm mỗi khung hình
                val warning = CollisionWarnings.decide(state, trip.gpsData.value.speedKmh)

                if (warning != null) {
                    playWarning(warning)
                }
            }

            override fun onVehiclesError(message: String) {
                _uiState.update { it.copy(vehicleError = message) }
            }
        }
    )

    /** Camera gọi [onFrame] trên executor này. */
    val frameExecutor: Executor
        get() = vision.executor

    /** false = mọi model đang bận, camera bỏ khung hình này. */
    fun needsFrame(): Boolean = vision.needsFrame

    init {
        viewModelScope.launch {
            trip.gpsData.collect { gps ->
                _uiState.update { it.copy(gpsStatus = gps.status) }
            }
        }

        // Rời app quá 1 phút: hành trình đã tự kết thúc, quay lại thì sang màn Tổng kết
        viewModelScope.launch {
            trip.autoEnded.collect { ended ->
                if (ended) {
                    _uiState.update { it.copy(tripEnded = true) }
                }
            }
        }
    }

    /** Gọi trên [frameExecutor]. */
    fun onFrame(frame: CameraFrame) {
        vision.analyze(frame)
    }

    fun endTrip() {
        if (_uiState.value.isEndingTrip) {
            return
        }

        _uiState.update { it.copy(isEndingTrip = true, endTripError = null) }

        viewModelScope.launch {
            try {
                // Kết thúc trên máy trước (không cần mạng),
                // rồi thử gửi máy chủ; mất mạng thì tự gửi lại khi có mạng
                trip.finishTrip(trip.warningCount)

                _uiState.update { it.copy(tripEnded = true) }

            } catch (e: CancellationException) {
                throw e

            } catch (e: Exception) {
                _uiState.update { it.copy(endTripError = END_TRIP_ERROR) }

            } finally {
                _uiState.update { it.copy(isEndingTrip = false) }
            }
        }
    }

    /** Banner cảnh báo [id] đã hiện đủ lâu; ẩn nếu chưa bị cảnh báo mới thay. */
    fun onAlertTimeout(id: Long) {
        _uiState.update {
            if (it.activeAlert?.id == id) it.copy(activeAlert = null) else it
        }
    }

    /** Màn đã chuyển sang Tóm tắt sau khi kết thúc hành trình. */
    fun onNavigated() {
        _uiState.update { it.copy(tripEnded = false) }
    }

    override fun onCleared() {
        // Rời màn lái xe vì bị đăng xuất (phiên hết hạn): kết thúc hành trình,
        // gửi lên máy chủ khi đăng nhập lại
        if (trip.isTracking && !authRepository.isLoggedIn) {
            trip.finishTripLater(trip.warningCount)
        }

        vision.close()
        player.release()
    }

    private fun playWarning(warning: CollisionWarning) {
        val played =
            announce(
                key = warning.key,
                message = warning.message,
                severity = warning.severity,
                cooldownMs = warning.cooldownMs
            )

        if (!played) {
            return
        }

        trip.warningCount++

        // Hiện banner cảnh báo; id tăng dần để cùng 1 nội dung phát lại vẫn hẹn giờ ẩn từ đầu
        _uiState.update {
            it.copy(
                activeAlert = ActiveAlert(
                    id = (it.activeAlert?.id ?: 0L) + 1,
                    message = warning.message,
                    severity = warning.severity
                )
            )
        }

        viewModelScope.launch {
            // Tốc độ, vị trí lúc gửi
            val gps = trip.gpsData.value

            trip.sendWarning(
                warningType = warning.warningType,
                severity = warning.severity.name,
                message = warning.message,
                speedKmh = gps.speedKmh.toDouble(),
                latitude = gps.latitude,
                longitude = gps.longitude,
                details = warning.details
            )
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
                message = lightName(color),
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
        player.voiceEnabled = settingsRepository.voiceAlerts.value

        return player.notifyWarning(
            warningKey = key,
            message = message,
            severity = severity,
            cooldownMs = cooldownMs
        )
    }

    companion object {

        const val END_TRIP_ERROR = "Không thể kết thúc hành trình"

        private const val SIGN_COOLDOWN_MS = 15_000L
        private const val LIGHT_COOLDOWN_MS = 10_000L

        private fun lightName(color: TrafficLightColor): String =
            when (color) {
                TrafficLightColor.RED -> "Đèn đỏ"
                TrafficLightColor.YELLOW -> "Đèn vàng"
                TrafficLightColor.GREEN -> "Đèn xanh"
            }

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as DrivingAssistantApplication
                val container = app.container
                val trip = container.createDrivingTrip()

                DrivingViewModel(
                    trip = trip,
                    authRepository = container.authRepository,
                    settingsRepository = container.settingsRepository,
                    player = container.createWarningPlayer()
                ) { listener ->
                    container.createDrivingVision(
                        gps = { trip.gpsData.value },
                        listener = listener
                    )
                }
            }
        }
    }
}
