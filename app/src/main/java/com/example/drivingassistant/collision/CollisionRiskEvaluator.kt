package com.example.drivingassistant.collision

import com.example.drivingassistant.data.model.WarningSeverity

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
 * Bước này không xét tốc độ GPS: xe mình đứng yên mà có vật lao tới vẫn cảnh báo.
 *
 * Khoảng cách và TTC đầu vào đã tính tới mũi xe mình ([MotionState.fromBumper]).
 * DANGER 2,0 s: phản xạ ~1,2 s + phanh gấp (~6 m/s²) ở tốc độ tiếp cận ~30 km/h cần
 * ~1,9 s, cộng độ trễ của app (làm mượt, cửa sổ tính độ dốc, giọng nói) ~0,5–0,8 s
 * ước lượng. ATTENTION 3,0 s: gần mức cảnh báo va chạm sớm thông dụng (~2–2,4 s) cộng
 * độ trễ; cao hơn nữa thì kêu liên tục trong phố đông xe máy.
 *
 * Xe ngược chiều ([isOncoming]) bị loại khỏi cả 2 bước: trên đường 2 chiều không dải phân
 * cách, xe ngược chiều ở xa nằm gần giữa khung hình (trong vùng làn) và có tốc độ tiếp cận
 * bằng tổng tốc độ 2 xe, nên TTC rất ngắn dù 2 xe chỉ lướt qua nhau.
 *
 * Các ngưỡng là giá trị khởi đầu suy từ lý thuyết, chưa hiệu chỉnh trên dữ liệu có nhãn.
 */
class CollisionRiskEvaluator(
    private val dangerTtcSeconds: Double = 2.0,
    private val attentionTtcSeconds: Double = 3.0,
    private val safeHeadwaySeconds: Double = 4.0,
    private val minSpeedForDistanceKmh: Float = 10f,
    private val minSpeedForOncomingKmh: Float = 10f,
    private val oncomingMarginKmh: Double = 15.0,
    private val oncomingSideMaxCenterX: Float = 0.5f
) {

    /**
     * Xe ngược chiều. Xe cùng chiều phía trước có tốc độ tiếp cận v_mình − v_xe_trước,
     * không thể lớn hơn v_mình (trừ khi xe trước chạy lùi). Tốc độ tiếp cận vượt v_mình
     * quá [oncomingMarginKmh] thì xe đó đang chạy về phía mình.
     *
     * Chỉ kết luận khi chắc chắn, còn lại coi như cùng chiều (vẫn cảnh báo):
     * - có tốc độ GPS tin được ([trustedEgoSpeedKmh] khác null) và xe mình chạy từ
     *   [minSpeedForOncomingKmh]: đứng yên thì mọi xe lại gần đều có tốc độ tiếp cận > v_mình;
     * - là phương tiện: người đi bộ luôn cảnh báo;
     * - tâm hộp ở nửa trái khung hình (centerX < [oncomingSideMaxCenterX]), tức phía làn
     *   ngược chiều ở nước đi bên phải như Việt Nam. Xe ngược chiều lấn sang giữa làn mình
     *   vẫn được cảnh báo.
     *
     * Biên [oncomingMarginKmh] chừa cho nhiễu tốc độ tiếp cận (ước lượng từ chiều cao hộp)
     * và độ trễ GPS (~1 s), để xe cùng chiều phanh gấp không bị nhận nhầm. 15 km/h là giá
     * trị khởi đầu, cần đo lại trên đường.
     */
    fun isOncoming(
        vehicleClass: VehicleClass,
        box: NormBox,
        motion: MotionState,
        trustedEgoSpeedKmh: Float?
    ): Boolean {
        val egoSpeed = trustedEgoSpeedKmh ?: return false

        if (egoSpeed < minSpeedForOncomingKmh || !vehicleClass.isVehicle) {
            return false
        }

        val closingKmh = (motion.closingSpeedMps ?: return false) * 3.6

        return closingKmh > egoSpeed + oncomingMarginKmh &&
                box.centerX < oncomingSideMaxCenterX
    }

    fun leadVehicle(objects: List<TrackedObject>): TrackedObject? =
        objects
            .filter {
                it.inFrontZone && !it.oncoming &&
                        it.vehicleClass.isVehicle && it.motion.distanceMeters != null
            }
            .minByOrNull { it.motion.distanceMeters!! }

    fun collisionRisk(objects: List<TrackedObject>): CollisionRisk? {

        val target =
            objects
                .filter { it.inFrontZone && !it.oncoming && it.motion.ttcStatus == TtcStatus.VALID }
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
