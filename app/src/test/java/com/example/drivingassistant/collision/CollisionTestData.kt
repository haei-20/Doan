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

// Camera cao 1,3 m, đường chân trời ở y = 0,45 của khung 640 x 480 (24 px trên tâm)
internal const val CAMERA_HEIGHT_M = 1.3
internal const val HORIZON_Y = 0.45f

internal val TEST_GEOMETRY =
    CameraGeometry(
        cameraHeightMeters = CAMERA_HEIGHT_M,
        horizonOffsetPx = (HORIZON_Y - 0.5) * FRAME_H,
        landscape = true
    )

/**
 * Hộp của 1 đối tượng cao [realHeight] đứng trên mặt đường phẳng ở khoảng cách [distance]:
 * đáy hộp dưới đường chân trời f × h_cam / d, hộp cao f × H / d (pixel).
 */
internal fun groundBoxAt(
    distance: Double,
    realHeight: Double,
    horizonY: Float = HORIZON_Y,
    centerX: Float = 0.5f
): NormBox {
    val bottom = (horizonY + FOCAL_PX * CAMERA_HEIGHT_M / distance / FRAME_H).toFloat()
    val heightNorm = (FOCAL_PX * realHeight / distance / FRAME_H).toFloat()
    val widthNorm = heightNorm * 0.4f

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
