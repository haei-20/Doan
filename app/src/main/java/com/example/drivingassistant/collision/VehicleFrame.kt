package com.example.drivingassistant.collision

import com.example.drivingassistant.detection.StageTimes
import com.example.drivingassistant.detection.boxIou

/**
 * Hộp left, top, right, bottom chuẩn hoá 0..1 theo khung hình
 * (đã xoay đúng chiều, đã bỏ phần letterbox), cùng quy ước với Detection.box.
 * Dùng kiểu Kotlin thuần thay RectF để logic va chạm chạy được trong unit test JVM.
 */
data class NormBox(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val centerX: Float get() = (left + right) / 2f

    fun iou(other: NormBox): Float =
        boxIou(
            left, top, right, bottom,
            other.left, other.top, other.right, other.bottom
        )
}

/** 1 đối tượng model xe nhận diện được ở 1 khung hình. */
data class VehicleDetection(
    val vehicleClass: VehicleClass,
    val confidence: Float,
    val box: NormBox
)

/**
 * Kết quả model xe của 1 khung hình.
 *
 * timestampMs: thời điểm chụp khung hình (timestamp cảm biến của camera, ms),
 * dùng để tính Δt thật giữa các khung hình, không dùng FPS danh nghĩa.
 * frameWidth / frameHeight: kích thước khung hình đưa vào model (pixel).
 * sourceLongSidePx: cạnh dài của ảnh camera trước khi cắt theo vùng preview,
 * dùng để ước lượng tiêu cự mặc định khi máy không báo thông số và chưa hiệu chỉnh.
 * deviceFocalPx: tiêu cự (pixel) tính từ thông số máy báo ([CameraIntrinsics]); null = không có.
 */
data class VehicleFrame(
    val detections: List<VehicleDetection>,
    val frameWidth: Int,
    val frameHeight: Int,
    val sourceLongSidePx: Int,
    val deviceFocalPx: Double? = null,
    val timestampMs: Long,
    val inferenceTimeMs: Long,
    val stageTimes: StageTimes = StageTimes()
)
