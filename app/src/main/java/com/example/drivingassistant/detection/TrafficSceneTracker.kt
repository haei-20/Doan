package com.example.drivingassistant.detection

/**
 * Trạng thái biển báo / đèn sau khi làm mượt qua nhiều khung hình.
 */
data class TrafficSceneState(
    // Biển báo gần nhất (không tính đèn), giữ lại vài giây sau khi khuất
    val currentSign: Detection? = null,

    // Màu đèn đang thấy (đã xác nhận qua vài khung hình liên tiếp)
    val lightColor: TrafficLightColor? = null,

    // Giới hạn tốc độ của đoạn đường, giữ tới khi gặp biển giới hạn khác
    val speedLimitKmh: Int? = null,

    // Biển báo vừa xuất hiện lần đầu ở khung hình này (để đọc thông báo)
    val newSign: Detection? = null
)

/**
 * Model chạy theo từng khung hình nên kết quả có thể chập chờn:
 * 1 khung hình nhận nhầm, hoặc 1 khung hình bỏ sót.
 * Lớp này chỉ xác nhận khi đối tượng xuất hiện liên tiếp
 * và giữ kết quả thêm một lúc sau khi mất dấu.
 */
class TrafficSceneTracker(
    private val confirmFrames: Int = 2,
    private val signHoldMs: Long = 3000L,
    private val lightHoldMs: Long = 1500L
) {

    private var state = TrafficSceneState()

    private var signCandidate: String? = null
    private var signCandidateCount = 0
    private var signLastSeenAt = 0L

    private var lightCandidate: TrafficLightColor? = null
    private var lightCandidateCount = 0
    private var lightLastSeenAt = 0L

    fun update(
        result: DetectionResult,
        nowMs: Long
    ): TrafficSceneState {

        val sign =
            result.detections
                .filterNot { TrafficSignCatalog.isTrafficLight(it.label) }
                .maxByOrNull { it.confidence }

        // Đèn to nhất trong khung hình thường là đèn gần xe nhất
        val light =
            result.detections
                .filter { TrafficSignCatalog.isTrafficLight(it.label) }
                .maxByOrNull { it.box.width() * it.box.height() }

        var newSign: Detection? = null
        var currentSign = state.currentSign
        var speedLimit = state.speedLimitKmh

        if (sign != null) {

            if (sign.label == signCandidate) {
                signCandidateCount++
            } else {
                signCandidate = sign.label
                signCandidateCount = 1
            }

            if (signCandidateCount >= confirmFrames) {

                if (currentSign?.label != sign.label) {
                    newSign = sign

                    TrafficSignCatalog.speedLimitKmh(sign.label)?.let {
                        speedLimit = it
                    }
                }

                currentSign = sign
                signLastSeenAt = nowMs
            }

        } else {
            signCandidate = null
            signCandidateCount = 0
        }

        if (currentSign != null && nowMs - signLastSeenAt > signHoldMs) {
            currentSign = null
        }

        var lightColor = state.lightColor
        val seenColor = light?.let { TrafficSignCatalog.lightColor(it.label) }

        if (seenColor != null) {

            if (seenColor == lightCandidate) {
                lightCandidateCount++
            } else {
                lightCandidate = seenColor
                lightCandidateCount = 1
            }

            if (lightCandidateCount >= confirmFrames) {
                lightColor = seenColor
                lightLastSeenAt = nowMs
            }

        } else {
            lightCandidate = null
            lightCandidateCount = 0
        }

        if (lightColor != null && nowMs - lightLastSeenAt > lightHoldMs) {
            lightColor = null
        }

        state = TrafficSceneState(
            currentSign = currentSign,
            lightColor = lightColor,
            speedLimitKmh = speedLimit,
            newSign = newSign
        )

        return state
    }
}
