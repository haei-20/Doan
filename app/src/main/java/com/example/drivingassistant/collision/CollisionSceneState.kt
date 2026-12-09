package com.example.drivingassistant.collision

import com.example.drivingassistant.data.model.WarningSeverity

/**
 * 1 đối tượng đã xác nhận đang thấy ở khung hình hiện tại.
 * height: chiều cao H đã dùng để tính khoảng cách và nguồn của nó.
 * oncoming: xe ngược chiều ([CollisionRiskEvaluator.isOncoming]); không chọn làm xe phía
 * trước và không gây cảnh báo.
 */
data class TrackedObject(
    val trackId: Int,
    val vehicleClass: VehicleClass,
    val confidence: Float,
    val box: NormBox,
    val inFrontZone: Boolean,
    val motion: MotionState,
    val height: ObjectHeight =
        ObjectHeight(vehicleClass.realHeightMeters, HeightSource.CLASS_DEFAULT),
    val oncoming: Boolean = false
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
 * leadVehicle: phương tiện cùng chiều gần nhất trong vùng làn trước mặt có khoảng cách.
 * collisionRisk / distanceRisk: null khi không có nguy cơ.
 * frontZone: vùng làn đã dùng ở khung hình này (đường chân trời đã hiệu chỉnh nếu có).
 * geometryApplied: đã dùng hiệu chỉnh vị trí camera ([CameraGeometry]) ở khung hình này.
 * bumperOffsetMeters: khoảng cách camera → mũi xe đã trừ; khoảng cách và TTC trong
 * [objects] tính tới mũi xe. 0 = tính từ camera.
 */
data class CollisionSceneState(
    val objects: List<TrackedObject> = emptyList(),
    val leadVehicle: TrackedObject? = null,
    val collisionRisk: CollisionRisk? = null,
    val distanceRisk: DistanceRisk? = null,
    val focal: FocalLength? = null,
    val frameTimestampMs: Long = 0L,
    val frontZone: FrontZone = FrontZone(),
    val geometryApplied: Boolean = false,
    val bumperOffsetMeters: Double = 0.0
)
