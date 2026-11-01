package com.example.drivingassistant.detection

/**
 * Trạng thái biển báo / đèn sau khi làm mượt qua nhiều khung hình.
 */
data class TrafficSceneState(
    // Các biển báo đang thấy (không tính đèn), xếp theo mức ưu tiên,
    // mỗi biển được giữ lại vài giây sau khi khuất
    val currentSigns: List<Detection> = emptyList(),

    // Màu đèn đang thấy (đã xác nhận qua vài khung hình liên tiếp)
    val lightColor: TrafficLightColor? = null,

    // Giới hạn tốc độ của đoạn đường. Hết hiệu lực khi gặp biển giới hạn khác,
    // biển DP.127 / DP.135, hoặc khi xe đã đi quá xa kể từ lúc thấy biển
    val speedLimitKmh: Int? = null,

    // Các biển vừa được xác nhận lần đầu ở khung hình này (để đọc thông báo),
    // xếp theo mức ưu tiên
    val newSigns: List<Detection> = emptyList()
)

/**
 * Model chạy theo từng khung hình nên kết quả có thể chập chờn:
 * 1 khung hình nhận nhầm, hoặc 1 khung hình bỏ sót.
 * Lớp này chỉ xác nhận khi đối tượng xuất hiện liên tiếp
 * và giữ kết quả thêm một lúc sau khi mất dấu.
 *
 * Mỗi loại biển được theo dõi riêng, nên một cột có nhiều biển
 * vẫn xác nhận được tất cả, không chỉ biển có độ tin cậy cao nhất.
 */
class TrafficSceneTracker(
    private val confirmFrames: Int = 2,
    private val signHoldMs: Long = 3000L,
    private val lightHoldMs: Long = 1500L,
    // Model có thể bỏ sót biển hết hạn chế, nên giới hạn tốc độ tự hết
    // sau quãng đường này (mét, đo bằng GPS). Giá trị khởi đầu, chưa hiệu chỉnh
    private val speedLimitMaxDistanceMeters: Double = 2000.0
) {

    private class SignTrack(
        var detection: Detection,
        var consecutiveFrames: Int,
        var confirmed: Boolean = false,
        var lastSeenAt: Long = 0L
    )

    private var state = TrafficSceneState()

    // Khóa theo nhãn biển
    private val signTracks = mutableMapOf<String, SignTrack>()

    private var lightCandidate: TrafficLightColor? = null
    private var lightCandidateCount = 0
    private var lightLastSeenAt = 0L

    // Quãng đường (odometer) lúc đặt giới hạn tốc độ hiện tại
    private var speedLimitSetAtMeters = 0.0

    /**
     * odometerMeters: tổng quãng đường xe đã đi trong hành trình (GPS), chỉ tăng.
     */
    fun update(
        result: DetectionResult,
        nowMs: Long,
        odometerMeters: Double = 0.0
    ): TrafficSceneState {

        // Cùng một loại biển xuất hiện nhiều lần thì lấy khung tin cậy nhất
        val signs =
            result.detections
                .filterNot { TrafficSignCatalog.isTrafficLight(it.label) }
                .groupBy { it.label }
                .mapValues { (_, list) -> list.maxBy { it.confidence } }

        // Đèn to nhất trong khung hình thường là đèn gần xe nhất
        val light =
            result.detections
                .filter { TrafficSignCatalog.isTrafficLight(it.label) }
                .maxByOrNull { it.box.width() * it.box.height() }

        val newSigns = mutableListOf<Detection>()
        var speedLimit = state.speedLimitKmh

        signs.forEach { (label, sign) ->

            val track = signTracks[label]

            if (track == null) {
                signTracks[label] = SignTrack(sign, consecutiveFrames = 1)
            } else {
                track.detection = sign
                track.consecutiveFrames++
            }
        }

        val iterator = signTracks.iterator()

        while (iterator.hasNext()) {
            val (label, track) = iterator.next()

            if (label !in signs) {
                // Mất dấu: biển chưa xác nhận thì bỏ, đã xác nhận thì giữ thêm một lúc
                track.consecutiveFrames = 0

                if (!track.confirmed || nowMs - track.lastSeenAt > signHoldMs) {
                    iterator.remove()
                }
                continue
            }

            if (track.consecutiveFrames >= confirmFrames) {

                if (!track.confirmed) {
                    track.confirmed = true
                    newSigns += track.detection
                }

                track.lastSeenAt = nowMs
            }
        }

        // Đi quá xa kể từ biển giới hạn mà không thấy biển nào khác -> bỏ giới hạn
        if (
            speedLimit != null &&
            odometerMeters - speedLimitSetAtMeters > speedLimitMaxDistanceMeters
        ) {
            speedLimit = null
        }

        // Biển hết hạn chế tốc độ / hết lệnh cấm -> bỏ giới hạn.
        // Xét trước biển giới hạn mới, để biển giới hạn thấy cùng lúc vẫn được áp dụng
        if (newSigns.any { TrafficSignCatalog.endsSpeedLimit(it.label) }) {
            speedLimit = null
        }

        // Nhiều biển giới hạn cùng lúc thì lấy biển tin cậy nhất
        newSigns
            .filter { TrafficSignCatalog.speedLimitKmh(it.label) != null }
            .maxByOrNull { it.confidence }
            ?.let {
                speedLimit = TrafficSignCatalog.speedLimitKmh(it.label)
                speedLimitSetAtMeters = odometerMeters
            }

        val currentSigns =
            signTracks.values
                .filter { it.confirmed }
                .map { it.detection }
                .sortedWith(signOrder)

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
            currentSigns = currentSigns,
            lightColor = lightColor,
            speedLimitKmh = speedLimit,
            newSigns = newSigns.sortedWith(signOrder)
        )

        return state
    }

    private companion object {

        // Biển quan trọng đứng trước, cùng mức thì biển tin cậy hơn đứng trước
        val signOrder: Comparator<Detection> =
            compareBy<Detection> { TrafficSignCatalog.priority(it.label) }
                .thenByDescending { it.confidence }
    }
}
