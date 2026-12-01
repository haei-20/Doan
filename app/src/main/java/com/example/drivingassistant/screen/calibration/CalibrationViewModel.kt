package com.example.drivingassistant.screen.calibration

import android.content.Context
import androidx.lifecycle.ViewModel
import com.example.drivingassistant.collision.BoxHeightAverager
import com.example.drivingassistant.collision.CameraGeometry
import com.example.drivingassistant.collision.CollisionSceneState
import com.example.drivingassistant.collision.HeightMeasurement
import com.example.drivingassistant.collision.VehicleFrame
import com.example.drivingassistant.collision.selectCalibrationTarget
import com.example.drivingassistant.data.local.AppSettings
import com.example.drivingassistant.data.local.VehicleProfile
import com.example.drivingassistant.detection.CalibrationVision
import com.example.drivingassistant.detection.CameraCalibrationVision
import com.example.drivingassistant.widget.CameraFrame
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.Executor

data class CalibrationMessage(
    val text: String,
    val isError: Boolean
)

/** vehicleFrame, scene: khung hình gần nhất; null = model xe chưa xử lý khung nào. */
data class CalibrationUiState(
    val vehicleFrame: VehicleFrame? = null,
    val scene: CollisionSceneState? = null,
    val modelError: String? = null,
    val message: CalibrationMessage? = null
)

/**
 * Hiệu chỉnh camera cho xe đang chọn: 1 ô tô đỗ phía trước, app lấy hộp của xe đó trung bình
 * qua vài khung hình, cùng chiều cao camera và chiều cao xe mẫu nhập ở Trang chủ, suy ra
 * đường chân trời ([CameraGeometry]) rồi lưu vào hồ sơ xe.
 */
class CalibrationViewModel(
    createVision: (CalibrationVision.Listener) -> CalibrationVision
) : ViewModel() {

    private val _uiState = MutableStateFlow(CalibrationUiState())
    val uiState: StateFlow<CalibrationUiState> = _uiState.asStateFlow()

    // Compose state, giao diện tự vẽ lại khi đổi
    val vehicle: VehicleProfile?
        get() = AppSettings.activeVehicle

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

    /** Camera gọi [onFrame] trên executor này. */
    val frameExecutor: Executor
        get() = vision.executor

    fun onFrame(frame: CameraFrame) {
        vision.analyze(frame)
    }

    fun calibrate() {
        val message = measureAndSave()

        _uiState.update { it.copy(message = message) }
    }

    /** Xoá đường chân trời của xe đang chọn; xe đó quay về tính theo loại vật. */
    fun reset() {
        AppSettings.updateCameraGeometry(null)

        _uiState.update { it.copy(message = CalibrationMessage("Đã xoá hiệu chỉnh", isError = false)) }
    }

    override fun onCleared() {
        vision.close()
    }

    private fun measureAndSave(): CalibrationMessage {
        val cameraHeight = vehicle?.cameraHeightMeters
            ?: return failed("Hãy chọn xe và nhập chiều cao camera ở Trang chủ")

        val frame = _uiState.value.vehicleFrame
        val target = _uiState.value.scene?.let(::selectCalibrationTarget)

        if (frame == null || target == null) {
            return failed("Chưa thấy xe nào trong khung hình, hãy đưa xe mẫu vào khung")
        }

        // Camera xoay ảnh theo cảm biến hướng của máy, không theo màn hình đã khoá ngang:
        // máy cầm dọc hoặc nằm ngửa thì ảnh dọc, hiệu chỉnh xong không dùng được khi lái
        if (frame.frameWidth <= frame.frameHeight) {
            return failed("Ảnh camera đang dọc, hãy gắn điện thoại nằm ngang như khi lái")
        }

        val measured =
            when (val measurement = averager.measure()) {
                HeightMeasurement.NoSample ->
                    return failed("Chưa đo được xe, hãy chờ khung xe hiện rồi thử lại")

                HeightMeasurement.CutOff ->
                    return failed("Xe bị cắt ở mép khung hình, hãy lùi xa hơn")

                is HeightMeasurement.Height -> measurement
            }

        if (measured.frames < MIN_FRAMES) {
            return failed("Đang đo, hãy giữ yên điện thoại thêm một chút rồi bấm lại")
        }

        val geometry =
            CameraGeometry.fromCalibration(
                boxBottomPx = measured.averageBottomPx,
                boxHeightPx = measured.averagePx,
                frameWidthPx = frame.frameWidth,
                frameHeightPx = frame.frameHeight,
                cameraHeightMeters = cameraHeight,
                vehicleHeightMeters =
                    vehicle?.referenceHeightMeters ?: target.vehicleClass.realHeightMeters
            )
                ?: return failed(
                    "Đường chân trời tính ra nằm ngoài khung hình, hãy kiểm tra chiều cao camera " +
                            "và chiều cao xe mẫu (sửa ở Trang chủ). Chưa lưu gì"
                )

        AppSettings.updateCameraGeometry(geometry)

        return CalibrationMessage("Đã hiệu chỉnh xong", isError = false)
    }

    private fun failed(text: String) = CalibrationMessage(text, isError = true)

    companion object {

        // Cần ít nhất ngần này khung hình của cùng 1 xe mới đủ tin để lấy trung bình
        private const val MIN_FRAMES = 3

        /** Bản dùng thật: model xe trên điện thoại. */
        fun create(context: Context): CalibrationViewModel {
            val appContext = context.applicationContext

            return CalibrationViewModel { listener ->
                CameraCalibrationVision(
                    context = appContext,
                    // Đọc giá trị đã lưu để khoảng cách trên khung xe đổi ngay sau khi hiệu chỉnh
                    cameraGeometry = { AppSettings.activeVehicle?.cameraGeometry },
                    listener = listener
                )
            }
        }
    }
}
