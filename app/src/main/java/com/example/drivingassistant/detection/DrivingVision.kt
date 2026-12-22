package com.example.drivingassistant.detection

import android.content.Context
import android.os.SystemClock
import com.example.drivingassistant.collision.CameraGeometry
import com.example.drivingassistant.collision.CollisionSceneState
import com.example.drivingassistant.collision.VehicleFrame
import com.example.drivingassistant.data.model.GpsData
import java.util.concurrent.Executor

/**
 * Hai nhánh phân tích ảnh của 1 hành trình: biển báo / đèn và va chạm.
 * Kết quả trả về [Listener] trên luồng chính. DrivingViewModel giữ và đóng nó.
 */
interface DrivingVision {

    /** Camera gọi [analyze] trên executor này. */
    val executor: Executor

    fun analyze(frame: CameraFrame)

    /** false = mọi model đang bận, camera khỏi mất công chuyển khung hình này. */
    val needsFrame: Boolean
        get() = true

    fun close()

    interface Listener {

        fun onSigns(result: DetectionResult, state: TrafficSceneState)

        fun onSignsError(message: String)

        fun onVehicles(frame: VehicleFrame, state: CollisionSceneState)

        fun onVehiclesError(message: String)
    }
}

/**
 * Bản dùng thật: [SignLightAnalyzer] + [VehicleAnalyzer]. Các hàm lấy thông số được gọi ở
 * mỗi khung hình (trên luồng nền của nhánh va chạm), nên đổi xe / cài đặt có hiệu lực ngay.
 */
class CameraVision(
    context: Context,
    gps: () -> GpsData,
    calibratedFocalPx: () -> Double?,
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

            // Theo cách tính khoảng cách chọn trong Cài đặt: cách mặc định trả null cả hai
            // (H trung bình theo loại xe); cách đường chân trời dùng hiệu chỉnh của xe đang chọn
            calibratedFocalPx = calibratedFocalPx,
            cameraGeometry = cameraGeometry,

            // Cảnh báo và HUD tính tới mũi xe, không phải tới camera
            bumperOffsetMeters = bumperOffsetMeters,

            // Lọc xe ngược chiều chỉ khi tốc độ GPS mới và tốt
            trustedEgoSpeedKmh = { gps().trustedSpeedKmh(SystemClock.elapsedRealtime()) },

            onResult = listener::onVehicles,
            onError = listener::onVehiclesError
        )

    private val frameExecutor = newFrameExecutor()

    override val executor: Executor
        get() = frameExecutor

    override val needsFrame: Boolean
        get() = vehicleAnalyzer.isIdle || signLightAnalyzer.isIdle

    override fun analyze(frame: CameraFrame) {
        // Mỗi nhánh 1 luồng riêng, nhánh nào rảnh thì nhận khung này, không chờ nhau
        vehicleAnalyzer.offer(frame)
        signLightAnalyzer.offer(frame)
    }

    override fun close() {
        signLightAnalyzer.close()
        vehicleAnalyzer.close()
        frameExecutor.shutdown()
    }
}
