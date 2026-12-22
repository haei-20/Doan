package com.example.drivingassistant.detection

import android.content.Context
import com.example.drivingassistant.collision.CameraGeometry
import com.example.drivingassistant.collision.CollisionSceneState
import com.example.drivingassistant.collision.VehicleFrame
import java.util.concurrent.Executor

/**
 * Phân tích ảnh của màn Hiệu chỉnh: chỉ chạy nhánh xe, không chạy nhánh biển báo.
 * Kết quả trả về [Listener] trên luồng chính. ViewModel của màn giữ và đóng nó.
 */
interface CalibrationVision {

    /** Camera gọi [analyze] trên executor này. */
    val executor: Executor

    fun analyze(frame: CameraFrame)

    /** false = mọi model đang bận, camera khỏi mất công chuyển khung hình này. */
    val needsFrame: Boolean
        get() = true

    fun close()

    interface Listener {

        fun onVehicles(frame: VehicleFrame, state: CollisionSceneState)

        fun onError(message: String)
    }
}

/**
 * Bản dùng thật: 1 [VehicleAnalyzer] riêng, tốc độ xe 0.
 *
 * calibratedFocalPx, cameraGeometry: đọc giá trị đã lưu (bất kể cách tính đang chọn) để
 * khoảng cách trên khung xe đổi ngay sau khi hiệu chỉnh, người dùng tự kiểm tra được.
 */
class CameraCalibrationVision(
    context: Context,
    calibratedFocalPx: () -> Double?,
    cameraGeometry: () -> CameraGeometry?,
    listener: CalibrationVision.Listener
) : CalibrationVision {

    private val vehicleAnalyzer =
        VehicleAnalyzer(
            context = context.applicationContext,
            egoSpeedKmh = { 0f },
            calibratedFocalPx = calibratedFocalPx,
            cameraGeometry = cameraGeometry,
            onResult = listener::onVehicles,
            onError = listener::onError
        )

    private val frameExecutor = newFrameExecutor()

    override val executor: Executor
        get() = frameExecutor

    override val needsFrame: Boolean
        get() = vehicleAnalyzer.isIdle

    override fun analyze(frame: CameraFrame) {
        vehicleAnalyzer.offer(frame)
    }

    override fun close() {
        vehicleAnalyzer.close()
        frameExecutor.shutdown()
    }
}
