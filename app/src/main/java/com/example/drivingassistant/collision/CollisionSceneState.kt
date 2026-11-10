package com.example.drivingassistant.collision

import com.example.drivingassistant.model.WarningSeverity

/**
 * 1 đối tượng đã xác nhận đang thấy ở khung hình hiện tại.
 */
data class TrackedObject(
    val trackId: Int,
    val vehicleClass: VehicleClass,
    val confidence: Float,
    val box: NormBox,
    val inFrontZone: Boolean,
    val motion: MotionState
)

/** Cảnh báo va chạm theo TTC (bước 5). */
data class CollisionRisk(
    val target: TrackedObject,
    val ttcSeconds: Double,
    val severity: WarningSeverity
)

/** Cảnh báo khoảng cách theo quy tắc 2 giây (bước 4). */
data class DistanceRisk(
    val target: TrackedObject,
    val distanceMeters: Double,
    val safeDistanceMeters: Double
)

/**
 * Trạng thái nhánh va chạm sau mỗi khung hình của model xe.
 *
 * objects: các track đã xác nhận đang thấy ở khung hình này.
 * leadVehicle: phương tiện gần nhất trong vùng làn trước mặt có khoảng cách.
 * collisionRisk / distanceRisk: null khi không có nguy cơ.
 * vehicleCounts: số xe đã đếm trong hành trình, đủ 5 lớp (kể cả 0).
 */
data class CollisionSceneState(
    val objects: List<TrackedObject> = emptyList(),
    val leadVehicle: TrackedObject? = null,
    val collisionRisk: CollisionRisk? = null,
    val distanceRisk: DistanceRisk? = null,
    val focal: FocalLength? = null,
    val frameTimestampMs: Long = 0L,
    val vehicleCounts: Map<VehicleClass, Int> = VehicleCounter.EMPTY
)
