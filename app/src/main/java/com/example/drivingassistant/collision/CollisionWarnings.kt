package com.example.drivingassistant.collision

import com.example.drivingassistant.data.model.WarningSeverity
import kotlin.math.round

/**
 * 1 cảnh báo của nhánh va chạm, đã quyết định nội dung nhưng chưa phát.
 *
 * key + cooldownMs: đưa vào WarningNotifier.notifyWarning để chống lặp.
 * warningType: "COLLISION" hoặc "DISTANCE", gửi backend dạng chuỗi tự do.
 */
data class CollisionWarning(
    val warningType: String,
    val severity: WarningSeverity,
    val key: String,
    val cooldownMs: Long,
    val message: String,
    val confidence: Float,
    val details: Map<String, Any>
)

/**
 * Quyết định cảnh báo từ [CollisionSceneState] của 1 khung hình: tối đa 1 cảnh báo,
 * cảnh báo va chạm (TTC) được ưu tiên hơn cảnh báo khoảng cách (quy tắc 2 giây).
 * Hàm thuần, không giữ trạng thái; chống lặp theo cooldown do WarningNotifier làm.
 */
object CollisionWarnings {

    const val TYPE_COLLISION = "COLLISION"
    const val TYPE_DISTANCE = "DISTANCE"

    const val KEY_COLLISION_DANGER = "collision_danger"
    const val KEY_COLLISION_ATTENTION = "collision_attention"
    const val KEY_DISTANCE = "distance"

    const val COOLDOWN_COLLISION_DANGER_MS = 4_000L
    const val COOLDOWN_COLLISION_ATTENTION_MS = 6_000L
    const val COOLDOWN_DISTANCE_MS = 10_000L

    fun decide(state: CollisionSceneState, egoSpeedKmh: Float): CollisionWarning? {

        val focalSource = state.focal?.source ?: FocalSource.ESTIMATED

        state.collisionRisk?.let { risk ->

            val target = risk.target
            val name = target.vehicleClass.displayName.lowercase()
            val danger = risk.severity == WarningSeverity.DANGER

            val details =
                baseDetails(target, focalSource, state.bumperOffsetMeters) + mapOf<String, Any>(
                    "ttc_s" to round(risk.ttcSeconds, 2),
                    "closing_speed_mps" to round(target.motion.closingSpeedMps ?: 0.0, 2)
                )

            return CollisionWarning(
                warningType = TYPE_COLLISION,
                severity = risk.severity,
                key = if (danger) KEY_COLLISION_DANGER else KEY_COLLISION_ATTENTION,
                cooldownMs =
                    if (danger) COOLDOWN_COLLISION_DANGER_MS else COOLDOWN_COLLISION_ATTENTION_MS,
                message =
                    if (danger) {
                        "Nguy hiểm! Sắp va chạm với $name phía trước"
                    } else {
                        "Chú ý, $name phía trước đang đến gần"
                    },
                confidence = target.confidence,
                details = details
            )
        }

        state.distanceRisk?.let { risk ->

            val target = risk.target

            // distance_m lấy theo khoảng cách của nguy cơ (đúng giá trị đã so với d an toàn)
            val details =
                baseDetails(target, focalSource, state.bumperOffsetMeters) + mapOf<String, Any>(
                    "distance_m" to round(risk.distanceMeters, 1),
                    "safe_distance_m" to round(risk.safeDistanceMeters, 1),
                    "speed_kmh" to round(egoSpeedKmh.toDouble(), 1)
                )

            return CollisionWarning(
                warningType = TYPE_DISTANCE,
                severity = WarningSeverity.ATTENTION,
                key = KEY_DISTANCE,
                cooldownMs = COOLDOWN_DISTANCE_MS,
                message = "Giữ khoảng cách an toàn với xe phía trước",
                confidence = target.confidence,
                details = details
            )
        }

        return null
    }

    // distance_m và ttc_s tính tới mũi xe; bumper_offset_m là đoạn camera → mũi xe đã trừ
    private fun baseDetails(
        target: TrackedObject,
        focalSource: FocalSource,
        bumperOffsetMeters: Double
    ): Map<String, Any> {

        val details = mutableMapOf<String, Any>(
            "track_id" to target.trackId,
            "class" to target.vehicleClass.name.lowercase(),
            "focal_calibrated" to (focalSource != FocalSource.ESTIMATED),
            "focal_source" to focalSource.name.lowercase(),
            "bumper_offset_m" to round(bumperOffsetMeters, 2),
            // Tâm ngang hộp (0 = mép trái), để đối chiếu bộ lọc xe ngược chiều
            "center_x" to round(target.box.centerX.toDouble(), 3)
        )

        target.motion.distanceMeters?.let {
            details["distance_m"] = round(it, 1)
        }

        return details
    }

    private fun round(value: Double, decimals: Int): Double {
        var factor = 1.0
        repeat(decimals) { factor *= 10.0 }
        return round(value * factor) / factor
    }
}
