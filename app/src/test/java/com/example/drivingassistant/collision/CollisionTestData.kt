package com.example.drivingassistant.collision

// Khung hình giả: 640 x 480, tiêu cự 500 px
internal const val FRAME_W = 640
internal const val FRAME_H = 480
internal const val FOCAL_PX = 500.0

/**
 * Hộp của 1 đối tượng ở khoảng cách [distance] theo d = f × H / h,
 * đáy hộp ở [bottom], tâm ngang ở [centerX].
 */
internal fun boxAt(
    distance: Double,
    vehicleClass: VehicleClass = VehicleClass.CAR,
    centerX: Float = 0.5f,
    bottom: Float = 0.8f
): NormBox {
    val heightNorm = (FOCAL_PX * vehicleClass.realHeightMeters / distance / FRAME_H).toFloat()
    val widthNorm = heightNorm * 0.9f

    return NormBox(
        left = centerX - widthNorm / 2f,
        top = bottom - heightNorm,
        right = centerX + widthNorm / 2f,
        bottom = bottom
    )
}

internal fun detection(
    box: NormBox,
    vehicleClass: VehicleClass = VehicleClass.CAR,
    confidence: Float = 0.8f
) = VehicleDetection(vehicleClass, confidence, box)

internal fun frame(timestampMs: Long, vararg detections: VehicleDetection) =
    VehicleFrame(
        detections = detections.toList(),
        frameWidth = FRAME_W,
        frameHeight = FRAME_H,
        sourceLongSidePx = FRAME_W,
        timestampMs = timestampMs,
        inferenceTimeMs = 0L
    )
