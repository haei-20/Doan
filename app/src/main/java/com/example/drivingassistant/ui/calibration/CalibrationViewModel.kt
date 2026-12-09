package com.example.drivingassistant.ui.calibration

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.drivingassistant.DrivingAssistantApplication
import com.example.drivingassistant.collision.BoxHeightAverager
import com.example.drivingassistant.collision.CameraGeometry
import com.example.drivingassistant.collision.CollisionSceneState
import com.example.drivingassistant.collision.DistanceEstimator
import com.example.drivingassistant.collision.HeightMeasurement
import com.example.drivingassistant.collision.VehicleFrame
import com.example.drivingassistant.collision.selectCalibrationTarget
import com.example.drivingassistant.data.local.VehicleProfile
import com.example.drivingassistant.data.repository.SettingsRepository
import com.example.drivingassistant.data.repository.VehicleRepository
import com.example.drivingassistant.detection.CalibrationVision
import com.example.drivingassistant.di.createCalibrationVision
import com.example.drivingassistant.detection.CameraFrame
import java.util.Locale
import java.util.concurrent.Executor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Hiệu chỉnh cho cách tính khoảng cách bằng đường chân trời
 * ([com.example.drivingassistant.data.local.DistanceMethod.HORIZON]), cho xe đang chọn.
 *
 * Người dùng nhập chiều cao camera (bắt buộc) và chiều cao xe mẫu (để trống thì dùng H
 * trung bình của loại xe), đỗ 1 ô tô phía trước rồi bấm Hiệu chỉnh. ViewModel lấy chiều cao
 * và đáy hộp của xe mẫu trung bình qua vài khung hình, tính đường chân trời ([CameraGeometry])
 * và lưu vào hồ sơ xe. Máy không báo tiêu cự thì dùng thêm khoảng cách đã đo tới xe mẫu để
 * suy ra f = d × h / H.
 *
 * createVision: tạo bộ phân tích ảnh (bản thật: model xe, xem [CalibrationVision]); ViewModel
 * giữ nó và đóng trong [onCleared].
 */
class CalibrationViewModel(
    private val vehicleRepository: VehicleRepository,
    private val settingsRepository: SettingsRepository,
    createVision: (CalibrationVision.Listener) -> CalibrationVision
) : ViewModel() {

    // Điền sẵn số đã dùng ở lần hiệu chỉnh trước của xe này
    private val _uiState = MutableStateFlow(
        vehicleRepository.activeVehicle.let { vehicle ->
            CalibrationUiState(
                cameraHeightText = vehicle?.cameraHeightMeters?.let { metersText(it) } ?: "",
                referenceHeightText = vehicle?.referenceHeightMeters?.let { metersText(it) } ?: "",
                vehicle = vehicle,
                savedFocalPx = settingsRepository.calibratedFocalPx.value
            )
        }
    )
    val uiState: StateFlow<CalibrationUiState> = _uiState.asStateFlow()

    // Chỉ dùng trên luồng chính (Listener được gọi trên luồng chính)
    private val averager = BoxHeightAverager()

    private val vision = createVision(
        object : CalibrationVision.Listener {

            override fun onVehicles(frame: VehicleFrame, state: CollisionSceneState) {
                _uiState.update { it.copy(vehicleFrame = frame, scene = state) }

                val target = selectCalibrationTarget(state)

                if (target != null) {
                    averager.add(target.trackId, target.box, frame.frameHeight)
                } else {
                    averager.reset()
                }
            }

            override fun onError(message: String) {
                _uiState.update { it.copy(modelError = message) }
            }
        }
    )

    init {
        // Xe đang chọn và hiệu chỉnh đã lưu đổi (kể cả do chính màn này lưu / xoá) thì vẽ lại
        viewModelScope.launch {
            combine(
                vehicleRepository.activeVehicleFlow,
                settingsRepository.calibratedFocalPx
            ) { vehicle, focal -> vehicle to focal }
                .collect { (vehicle, focal) ->
                    _uiState.update { it.copy(vehicle = vehicle, savedFocalPx = focal) }
                }
        }
    }

    /** Camera gọi [onFrame] trên executor này. */
    val frameExecutor: Executor
        get() = vision.executor

    /** Gọi từ luồng phân tích ảnh của camera, trả về ngay. */
    fun onFrame(frame: CameraFrame) {
        vision.analyze(frame)
    }

    fun onCameraHeightChange(value: String) {
        _uiState.update { it.copy(cameraHeightText = value, resultMessage = null) }
    }

    fun onReferenceHeightChange(value: String) {
        _uiState.update { it.copy(referenceHeightText = value, resultMessage = null) }
    }

    // Như trước: sửa khoảng cách không xoá thông báo kết quả
    fun onDistanceChange(value: String) {
        _uiState.update { it.copy(distanceText = value) }
    }

    fun calibrate() {
        val message = measureAndSave()

        _uiState.update { it.copy(resultMessage = message) }
    }

    /** Xoá tiêu cự và đường chân trời của xe đang chọn (giữ chiều cao đã nhập). */
    fun reset() {
        settingsRepository.updateCalibratedFocalPx(null)
        vehicleRepository.clearCalibration()

        _uiState.update {
            it.copy(
                resultMessage = CalibrationMessage(
                    "Đã xoá hiệu chỉnh. Khi lái sẽ dùng chiều cao trung bình cho tới " +
                            "khi hiệu chỉnh lại",
                    isError = false
                )
            )
        }
    }

    override fun onCleared() {
        vision.close()
    }

    private fun measureAndSave(): CalibrationMessage {
        val state = _uiState.value

        if (vehicleRepository.activeVehicle == null) {
            return failed(NO_VEHICLE_MESSAGE)
        }

        val cameraHeight = VehicleProfile.parseMeters(state.cameraHeightText)
        val referenceHeight = VehicleProfile.parseMeters(state.referenceHeightText)

        val inputError =
            VehicleProfile.validateCalibration(
                cameraHeightMeters = cameraHeight,
                referenceHeightMeters = referenceHeight,
                referenceHeightBlank = state.referenceHeightText.isBlank()
            )

        if (inputError != null || cameraHeight == null) {
            return failed(inputError ?: "Nhập chiều cao camera")
        }

        val deviceFocalInUse = state.deviceFocalInUse
        val knownDistance = VehicleProfile.parseMeters(state.distanceText)

        if (
            !deviceFocalInUse &&
            (knownDistance == null ||
                    knownDistance < MIN_KNOWN_DISTANCE_M ||
                    knownDistance > MAX_KNOWN_DISTANCE_M)
        ) {
            return failed(
                "Nhập khoảng cách tới xe mẫu từ ${MIN_KNOWN_DISTANCE_M.roundToInt()} " +
                        "đến ${MAX_KNOWN_DISTANCE_M.roundToInt()} m"
            )
        }

        val frame = state.vehicleFrame
        val target = selectCalibrationTarget(state.scene)

        if (target == null || frame == null) {
            return failed("Chưa thấy xe nào trong khung hình, hãy đưa xe mẫu vào khung")
        }

        val measured =
            when (val measurement = averager.measure()) {
                HeightMeasurement.NoSample ->
                    return failed("Chưa đo được xe, hãy chờ khung xe hiện rồi thử lại")

                HeightMeasurement.CutOff ->
                    return failed("Xe bị cắt ở mép khung hình, hãy lùi xa hơn")

                is HeightMeasurement.Height -> measurement
            }

        if (measured.frames < MIN_CALIBRATION_FRAMES) {
            return failed("Đang đo, hãy giữ yên điện thoại thêm một chút rồi bấm lại")
        }

        val realHeight = referenceHeight ?: target.vehicleClass.realHeightMeters

        val geometry =
            CameraGeometry.fromCalibration(
                boxBottomPx = measured.averageBottomPx,
                boxHeightPx = measured.averagePx,
                frameWidthPx = frame.frameWidth,
                frameHeightPx = frame.frameHeight,
                cameraHeightMeters = cameraHeight,
                vehicleHeightMeters = realHeight
            )
                ?: return failed(
                    "Đường chân trời tính ra nằm ngoài khung hình, hãy kiểm tra " +
                            "chiều cao camera và chiều cao xe mẫu. Chưa lưu gì"
                )

        // null: dùng tiêu cự máy báo, không tính từ khoảng cách. Dùng tiêu cự máy thì
        // xoá f hiệu chỉnh cũ để nó không còn được dùng
        val focal =
            if (deviceFocalInUse || knownDistance == null) {
                null
            } else {
                DistanceEstimator.focalFromKnownDistance(
                    knownDistanceMeters = knownDistance,
                    boxHeightPx = measured.averagePx,
                    realHeightMeters = realHeight
                )
            }

        settingsRepository.updateCalibratedFocalPx(focal)
        vehicleRepository.saveCalibration(cameraHeight, referenceHeight, geometry)

        return CalibrationMessage(
            "Đã hiệu chỉnh xong. Kiểm tra khoảng cách trên khung xe rồi quay lại.",
            isError = false
        )
    }

    private fun failed(text: String) = CalibrationMessage(text, isError = true)

    companion object {

        // Khoảng cách xe mẫu cho phép nhập (mét)
        private const val MIN_KNOWN_DISTANCE_M = 2.0
        private const val MAX_KNOWN_DISTANCE_M = 50.0
        const val DEFAULT_KNOWN_DISTANCE_TEXT = "10"

        // Cần ít nhất ngần này khung hình của cùng 1 xe mới đủ tin để lấy trung bình
        private const val MIN_CALIBRATION_FRAMES = 3

        const val NO_VEHICLE_MESSAGE = "Chưa chọn xe. Thêm xe ở Trang chủ."

        private val VietnameseLocale = Locale.forLanguageTag("vi")

        private fun metersText(value: Double): String =
            String.format(VietnameseLocale, "%.2f", value)
                .trimEnd('0')
                .trimEnd(',', '.')

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as DrivingAssistantApplication
                val container = app.container

                CalibrationViewModel(
                    vehicleRepository = container.vehicleRepository,
                    settingsRepository = container.settingsRepository,
                    createVision = container::createCalibrationVision
                )
            }
        }
    }
}
