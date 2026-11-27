package com.example.drivingassistant.collision

/**
 * Ghép các bước 2–5 cho mỗi khung hình của model xe:
 * tracking IoU → khoảng cách d = f × H / h → làm mượt + TTC theo track →
 * vùng làn trước mặt → đánh giá nguy cơ.
 *
 * Khi đã hiệu chỉnh vị trí camera ([CameraGeometry]), H là chiều cao đo riêng cho từng
 * track ([TrackHeightEstimator]) thay cho H trung bình của lớp, và vùng làn dùng đường
 * chân trời đã hiệu chỉnh. [frontZone] là vùng mặc định khi chưa hiệu chỉnh.
 *
 * Lịch sử khoảng cách của track luôn tính từ camera; khoảng cách và TTC trả ra (dùng cho
 * cảnh báo và hiển thị) tính tới mũi xe mình khi có [process] bumperOffsetMeters > 0.
 *
 * Mỗi hành trình dùng 1 pipeline (track ID bắt đầu lại từ đầu).
 * Không thread-safe: chỉ gọi trên luồng phân tích ảnh.
 */
class CollisionPipeline(
    private val tracker: VehicleTracker = VehicleTracker(),
    val frontZone: FrontZone = FrontZone(),
    private val evaluator: CollisionRiskEvaluator = CollisionRiskEvaluator()
) {

    /**
     * calibratedFocalPx: tiêu cự đã hiệu chỉnh (pixel), null nếu chưa hiệu chỉnh; chỉ dùng
     * khi khung hình không có tiêu cự máy báo ([VehicleFrame.deviceFocalPx]).
     * egoSpeedKmh: tốc độ GPS hiện tại của xe.
     * geometry: vị trí camera đã hiệu chỉnh, null nếu chưa hiệu chỉnh.
     * bumperOffsetMeters: khoảng cách ngang từ camera tới mũi xe mình; 0 = đo từ camera
     * (màn hiệu chỉnh dùng 0 vì người dùng đo khoảng cách xe mẫu từ camera).
     * trustedEgoSpeedKmh: tốc độ GPS mới và tốt để lọc xe ngược chiều; null = không lọc.
     */
    fun process(
        frame: VehicleFrame,
        calibratedFocalPx: Double?,
        egoSpeedKmh: Float,
        geometry: CameraGeometry? = null,
        bumperOffsetMeters: Double = 0.0,
        trustedEgoSpeedKmh: Float? = null
    ): CollisionSceneState {

        val offset = bumperOffsetMeters.coerceAtLeast(0.0)

        val focal =
            DistanceEstimator.focal(
                devicePixels = frame.deviceFocalPx,
                calibratedPixels = calibratedFocalPx,
                sourceLongSidePx = frame.sourceLongSidePx
            )

        // null khi chưa hiệu chỉnh hoặc khung hình khác hướng lúc hiệu chỉnh
        val horizonY = geometry?.horizonY(frame.frameWidth, frame.frameHeight)

        val zone = horizonY?.let(frontZone::withHorizon) ?: frontZone

        val result = tracker.update(frame.detections, frame.timestampMs)

        val objects =
            result.visible.map { track ->

                val vehicleClass = track.vehicleClass

                if (geometry != null && horizonY != null) {
                    track.heightEstimator.addSample(
                        box = track.box,
                        horizonY = horizonY,
                        cameraHeightMeters = geometry.cameraHeightMeters,
                        focalPx = focal.pixels,
                        frameHeightPx = frame.frameHeight
                    )
                }

                val height = track.heightEstimator.height(vehicleClass)

                // Khoảng cách cũ tính theo H cũ: đổi tỉ lệ để H đổi không thành TTC giả
                track.heightMeters?.let { previous ->
                    track.distanceHistory.rescale(height.meters / previous)
                }

                track.heightMeters = height.meters

                val rawDistance =
                    DistanceEstimator.distanceMeters(
                        box = track.box,
                        frameHeightPx = frame.frameHeight,
                        realHeightMeters = height.meters,
                        focalPx = focal.pixels
                    )

                val motion =
                    track.distanceHistory
                        .update(frame.timestampMs, rawDistance)
                        .fromBumper(offset)

                track to TrackedObject(
                    trackId = track.id,
                    vehicleClass = vehicleClass,
                    confidence = track.confidence,
                    box = track.box,
                    inFrontZone = zone.contains(track.box),
                    motion = motion,
                    height = height,
                    oncoming = evaluator.isOncoming(vehicleClass, track.box, motion, trustedEgoSpeedKmh)
                )
            }
                .filter { (track, _) -> track.confirmed }
                .map { it.second }

        val lead = evaluator.leadVehicle(objects)

        return CollisionSceneState(
            objects = objects,
            leadVehicle = lead,
            collisionRisk = evaluator.collisionRisk(objects),
            distanceRisk = evaluator.distanceRisk(lead, egoSpeedKmh),
            focal = focal,
            frameTimestampMs = frame.timestampMs,
            frontZone = zone,
            geometryApplied = horizonY != null,
            bumperOffsetMeters = offset
        )
    }
}
