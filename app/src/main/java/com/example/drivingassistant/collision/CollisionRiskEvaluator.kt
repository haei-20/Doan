package com.example.drivingassistant.collision

import com.example.drivingassistant.model.WarningSeverity

/**
 * Đánh giá nguy cơ từ các track đã có khoảng cách / TTC.
 *
 * Bước 4, khoảng cách: xe phía trước gần hơn d_an_toàn = v × [safeHeadwaySeconds]
 * (v là tốc độ GPS) thì nhắc giữ khoảng cách, 1 mức ATTENTION. Chỉ xét khi xe
 * chạy từ [minSpeedForDistanceKmh] trở lên, vì GPS đứng yên vẫn trôi vài km/h.
 *
 * Bước 5, TTC: đối tượng trong vùng làn trước mặt (kể cả người đi bộ) có
 * TTC < [dangerTtcSeconds] là DANGER, < [attentionTtcSeconds] là ATTENTION.
 *
 * Khoảng cách và TTC đầu vào đã tính tới mũi xe mình ([MotionState.fromBumper]).
 * DANGER 2,0 s: phản xạ ~1,2 s + phanh gấp (~6 m/s²) ở tốc độ tiếp cận ~30 km/h cần
 * ~1,9 s, cộng độ trễ của app (làm mượt, cửa sổ tính độ dốc, giọng nói) ~0,5–0,8 s
 * ước lượng. ATTENTION 3,0 s: gần mức cảnh báo va chạm sớm thông dụng (~2–2,4 s) cộng
 * độ trễ; cao hơn nữa thì kêu liên tục trong phố đông xe máy.
 *
 * Các ngưỡng là giá trị khởi đầu suy từ lý thuyết, chưa hiệu chỉnh trên dữ liệu có nhãn.
 */
class CollisionRiskEvaluator(
    private val dangerTtcSeconds: Double = 2.0,
    private val attentionTtcSeconds: Double = 3.0,
    private val safeHeadwaySeconds: Double = 2.0,
    private val minSpeedForDistanceKmh: Float = 10f
) {

    fun leadVehicle(objects: List<TrackedObject>): TrackedObject? =
        objects
            .filter { it.inFrontZone && it.vehicleClass.isVehicle && it.motion.distanceMeters != null }
            .minByOrNull { it.motion.distanceMeters!! }

    fun collisionRisk(objects: List<TrackedObject>): CollisionRisk? {

        val target =
            objects
                .filter { it.inFrontZone && it.motion.ttcStatus == TtcStatus.VALID }
                .minByOrNull { it.motion.ttcSeconds!! }
                ?: return null

        val ttc = target.motion.ttcSeconds!!

        val severity =
            when {
                ttc < dangerTtcSeconds -> WarningSeverity.DANGER
                ttc < attentionTtcSeconds -> WarningSeverity.ATTENTION
                else -> return null
            }

        return CollisionRisk(target, ttc, severity)
    }

    fun distanceRisk(lead: TrackedObject?, egoSpeedKmh: Float): DistanceRisk? {

        val distance = lead?.motion?.distanceMeters ?: return null

        if (egoSpeedKmh < minSpeedForDistanceKmh) {
            return null
        }

        val safeDistance = safeDistanceMeters(egoSpeedKmh)

        return if (distance < safeDistance) {
            DistanceRisk(lead, distance, safeDistance)
        } else {
            null
        }
    }

    fun safeDistanceMeters(egoSpeedKmh: Float): Double =
        egoSpeedKmh / 3.6 * safeHeadwaySeconds
}
