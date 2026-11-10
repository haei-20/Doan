package com.example.drivingassistant.collision

/**
 * Ghép các bước 2–6 cho mỗi khung hình của model xe:
 * tracking IoU → khoảng cách d = f × H / h → làm mượt + TTC theo track →
 * vùng làn trước mặt → đánh giá nguy cơ → đếm xe.
 *
 * Mỗi hành trình dùng 1 pipeline (track ID và số đếm bắt đầu lại từ đầu).
 * Không thread-safe: chỉ gọi trên luồng phân tích ảnh.
 */
class CollisionPipeline(
    private val tracker: VehicleTracker = VehicleTracker(),
    val frontZone: FrontZone = FrontZone(),
    private val evaluator: CollisionRiskEvaluator = CollisionRiskEvaluator()
) {

    private val counter = VehicleCounter()

    /**
     * calibratedFocalPx: tiêu cự đã hiệu chỉnh (pixel), null nếu chưa hiệu chỉnh.
     * egoSpeedKmh: tốc độ GPS hiện tại của xe.
     */
    fun process(
        frame: VehicleFrame,
        calibratedFocalPx: Double?,
        egoSpeedKmh: Float
    ): CollisionSceneState {

        val focal =
            DistanceEstimator.focal(calibratedFocalPx, frame.sourceLongSidePx)

        val result = tracker.update(frame.detections, frame.timestampMs)

        result.newlyConfirmed.forEach { counter.onConfirmed(it.vehicleClass) }

        val objects =
            result.visible.map { track ->

                val vehicleClass = track.vehicleClass

                val rawDistance =
                    DistanceEstimator.distanceMeters(
                        box = track.box,
                        frameHeightPx = frame.frameHeight,
                        realHeightMeters = vehicleClass.realHeightMeters,
                        focalPx = focal.pixels
                    )

                val motion =
                    track.distanceHistory.update(frame.timestampMs, rawDistance)

                track to TrackedObject(
                    trackId = track.id,
                    vehicleClass = vehicleClass,
                    confidence = track.confidence,
                    box = track.box,
                    inFrontZone = frontZone.contains(track.box),
                    motion = motion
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
            vehicleCounts = counter.snapshot()
        )
    }
}
