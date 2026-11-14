package com.example.drivingassistant.collision

/**
 * Ghép các bước 2–6 cho mỗi khung hình của model xe:
 * tracking IoU → khoảng cách d = f × H / h → làm mượt + TTC theo track →
 * vùng làn trước mặt → đánh giá nguy cơ → đếm xe.
 *
 * Khi đã hiệu chỉnh vị trí camera ([CameraGeometry]), H là chiều cao đo riêng cho từng
 * track ([TrackHeightEstimator]) thay cho H trung bình của lớp, và vùng làn dùng đường
 * chân trời đã hiệu chỉnh. [frontZone] là vùng mặc định khi chưa hiệu chỉnh.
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
     * geometry: vị trí camera đã hiệu chỉnh, null nếu chưa hiệu chỉnh.
     */
    fun process(
        frame: VehicleFrame,
        calibratedFocalPx: Double?,
        egoSpeedKmh: Float,
        geometry: CameraGeometry? = null
    ): CollisionSceneState {

        val focal =
            DistanceEstimator.focal(calibratedFocalPx, frame.sourceLongSidePx)

        // null khi chưa hiệu chỉnh hoặc khung hình khác hướng lúc hiệu chỉnh
        val horizonY = geometry?.horizonY(frame.frameWidth, frame.frameHeight)

        val zone = horizonY?.let(frontZone::withHorizon) ?: frontZone

        val result = tracker.update(frame.detections, frame.timestampMs)

        result.newlyConfirmed.forEach { counter.onConfirmed(it.vehicleClass) }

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
                    track.distanceHistory.update(frame.timestampMs, rawDistance)

                track to TrackedObject(
                    trackId = track.id,
                    vehicleClass = vehicleClass,
                    confidence = track.confidence,
                    box = track.box,
                    inFrontZone = zone.contains(track.box),
                    motion = motion,
                    height = height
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
            vehicleCounts = counter.snapshot(),
            frontZone = zone,
            geometryApplied = horizonY != null
        )
    }
}
