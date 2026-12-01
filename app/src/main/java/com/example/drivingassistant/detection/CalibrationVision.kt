package com.example.drivingassistant.detection

import android.content.Context
import com.example.drivingassistant.collision.CameraGeometry
import com.example.drivingassistant.collision.CollisionSceneState
import com.example.drivingassistant.collision.VehicleFrame
import com.example.drivingassistant.widget.CameraFrame
import java.util.concurrent.Executor
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/**
 * Phân tích ảnh của màn Hiệu chỉnh: chỉ chạy nhánh xe, không chạy nhánh biển báo.
 * Kết quả trả về [Listener] trên luồng chính.
 */
interface CalibrationVision {

    /** Camera gọi [analyze] trên executor này. */
    val executor: Executor

    fun analyze(frame: CameraFrame)

    fun close()

    interface Listener {

        fun onVehicles(frame: VehicleFrame, state: CollisionSceneState)

        fun onError(message: String)
    }
}

class CameraCalibrationVision(
    context: Context,
    cameraGeometry: () -> CameraGeometry?,
    listener: CalibrationVision.Listener
) : CalibrationVision {

    private val vehicleAnalyzer =
        VehicleAnalyzer(
            context = context,
            egoSpeedKmh = { 0f },
            cameraGeometry = cameraGeometry,
            onResult = listener::onVehicles,
            onError = listener::onError
        )

    // Khung hình tới sau close() thì bỏ qua: camera có thể dừng sau khi màn đã đóng
    private val frameExecutor =
        ThreadPoolExecutor(
            1, 1, 0L, TimeUnit.MILLISECONDS,
            LinkedBlockingQueue(),
            ThreadPoolExecutor.DiscardPolicy()
        )

    override val executor: Executor
        get() = frameExecutor

    override fun analyze(frame: CameraFrame) {
        vehicleAnalyzer.offer(frame)
    }

    override fun close() {
        vehicleAnalyzer.close()
        frameExecutor.shutdown()
    }
}
