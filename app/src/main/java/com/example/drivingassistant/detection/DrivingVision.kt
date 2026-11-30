package com.example.drivingassistant.detection

import android.content.Context
import android.os.SystemClock
import com.example.drivingassistant.collision.CameraGeometry
import com.example.drivingassistant.collision.CollisionSceneState
import com.example.drivingassistant.collision.VehicleFrame
import com.example.drivingassistant.model.GpsData
import com.example.drivingassistant.widget.CameraFrame
import java.util.concurrent.Executor

/**
 * Hai nhánh phân tích ảnh của 1 hành trình: biển báo / đèn và va chạm.
 * Kết quả trả về [Listener] trên luồng chính.
 */
interface DrivingVision {

    /** Camera gọi [analyze] trên executor này. */
    val executor: Executor

    fun analyze(frame: CameraFrame)

    fun close()

    interface Listener {

        fun onSigns(result: DetectionResult, state: TrafficSceneState)

        fun onSignsError(message: String)

        fun onVehicles(frame: VehicleFrame, state: CollisionSceneState)

        fun onVehiclesError(message: String)
    }
}

class CameraVision(
    context: Context,
    gps: () -> GpsData,
    cameraGeometry: () -> CameraGeometry?,
    bumperOffsetMeters: () -> Double,
    listener: DrivingVision.Listener
) : DrivingVision {

    private val signLightAnalyzer =
        SignLightAnalyzer(
            context = context,
            onResult = listener::onSigns,
            onError = listener::onSignsError
        )

    private val vehicleAnalyzer =
        VehicleAnalyzer(
            context = context,

            egoSpeedKmh = { gps().speedKmh },

            cameraGeometry = cameraGeometry,

            // Cảnh báo và HUD tính tới mũi xe, không phải tới camera
            bumperOffsetMeters = bumperOffsetMeters,

            // Lọc xe ngược chiều chỉ khi tốc độ GPS mới và tốt
            trustedEgoSpeedKmh = { gps().trustedSpeedKmh(SystemClock.elapsedRealtime()) },

            onResult = listener::onVehicles,
            onError = listener::onVehiclesError
        )

    override val executor: Executor
        get() = signLightAnalyzer.executor

    override fun analyze(frame: CameraFrame) {
        // Nhánh va chạm chạy luồng riêng, nhánh biển báo chạy ngay trên luồng này
        vehicleAnalyzer.offer(frame)
        signLightAnalyzer.analyze(frame.bitmap)
    }

    override fun close() {
        signLightAnalyzer.close()
        vehicleAnalyzer.close()
    }
}
