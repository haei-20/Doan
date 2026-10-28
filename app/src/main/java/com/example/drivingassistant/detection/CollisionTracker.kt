package com.example.drivingassistant.detection

import kotlin.math.abs
import kotlin.math.max

/**
 * Vật thể phía trước gần nhất và chuyển động của nó so với camera.
 *
 * distanceM: Z đã làm mượt (mét).
 * closingSpeedMps: v_closing = -dZ/dt (m/s), dương = đang tiến lại gần.
 * ttcSeconds: TTC_proxy = Z / v_closing, null khi chưa đủ dữ liệu
 * hoặc không tiếp cận (xem [ttcStatus]).
 */
data class CollisionState(
    val lead: Detection? = null,
    val trackId: Int? = null,
    val distanceM: Float? = null,
    val closingSpeedMps: Float? = null,
    val ttcSeconds: Float? = null,
    val ttcStatus: TtcStatus = TtcStatus.UNKNOWN
)

enum class TtcStatus {
    // Chưa đủ mẫu hoặc mới mất dấu / nhảy độ sâu
    UNKNOWN,

    // Đứng yên hoặc đi xa: TTC vô hạn
    NOT_APPROACHING,

    // Đang tiến lại gần liên tục, ttcSeconds hợp lệ
    APPROACHING
}

/**
 * Theo dõi xe / người qua nhiều khung hình bằng IoU,
 * ước lượng dZ/dt bằng hồi quy tuyến tính trên cửa sổ thời gian thật (không dùng FPS danh nghĩa).
 *
 * Đây là TTC xấp xỉ theo độ sâu tới tâm hộp, không phải khoảng hở vật lý.
 * Vùng nguy cơ là dải giữa khung hình theo chiều ngang (không dùng lane detection):
 * xe ở làn bên cạnh khi vào cua có thể lọt vào hoặc bị bỏ sót.
 */
class CollisionTracker(
    private val matchIou: Float = 0.3f,
    private val trackLostMs: Long = 700L,
    private val windowMs: Long = 1500L,
    private val minSamples: Int = 4,
    private val minSpanMs: Long = 400L,
    private val minClosingMps: Float = 0.5f,
    private val approachFrames: Int = 2,
    private val roiLeft: Float = 0.3f,
    private val roiRight: Float = 0.7f
) {

    private class Sample(val tMs: Long, val z: Float)

    private class Track(
        val id: Int,
        var detection: Detection,
        var lastSeenMs: Long
    ) {
        val samples = ArrayDeque<Sample>()
        var approachCount = 0
    }

    private val tracks = mutableListOf<Track>()

    private var nextId = 1

    fun update(
        obstacles: List<Detection>,
        nowMs: Long
    ): CollisionState {

        val seenThisFrame = mutableSetOf<Track>()

        obstacles
            .filter { it.distanceM != null && it.distanceM > 0f }
            .sortedByDescending { it.confidence }
            .forEach { detection ->

                val track =
                    tracks
                        .filter { it !in seenThisFrame }
                        .maxByOrNull { iou(it.detection.box, detection.box) }
                        ?.takeIf { iou(it.detection.box, detection.box) >= matchIou }
                        ?: Track(nextId++, detection, nowMs).also { tracks.add(it) }

                addSample(track, detection, nowMs)
                seenThisFrame.add(track)
            }

        // Mất dấu lâu thì bỏ, không kéo dài giá trị cũ
        tracks.removeAll { nowMs - it.lastSeenMs > trackLostMs }

        val lead =
            seenThisFrame
                .filter { inDangerZone(it.detection) }
                .minByOrNull { it.detection.distanceM ?: Float.MAX_VALUE }
                ?: return CollisionState()

        return stateOf(lead)
    }

    private fun addSample(track: Track, detection: Detection, nowMs: Long) {

        val z = detection.distanceM ?: return
        val lastZ = track.samples.lastOrNull()?.z

        // Độ sâu nhảy bất thường (đổi vật thể, nhận nhầm) -> bắt đầu lại
        if (lastZ != null && abs(z - lastZ) > max(DEPTH_JUMP_MIN_M, DEPTH_JUMP_RATIO * lastZ)) {
            track.samples.clear()
            track.approachCount = 0
        }

        track.detection = detection
        track.lastSeenMs = nowMs
        track.samples.addLast(Sample(nowMs, z))

        while (track.samples.isNotEmpty() && nowMs - track.samples.first().tMs > windowMs) {
            track.samples.removeFirst()
        }
    }

    private fun stateOf(track: Track): CollisionState {

        val samples = track.samples
        val span = samples.last().tMs - samples.first().tMs

        if (samples.size < minSamples || span < minSpanMs) {
            track.approachCount = 0

            return CollisionState(
                lead = track.detection,
                trackId = track.id,
                distanceM = track.detection.distanceM
            )
        }

        // Hồi quy z = a + b * t, t tính bằng giây từ mẫu đầu
        val t0 = samples.first().tMs
        val ts = samples.map { (it.tMs - t0) / 1000f }
        val zs = samples.map { it.z }

        val meanT = ts.average().toFloat()
        val meanZ = zs.average().toFloat()

        var cov = 0f
        var varT = 0f

        for (i in ts.indices) {
            cov += (ts[i] - meanT) * (zs[i] - meanZ)
            varT += (ts[i] - meanT) * (ts[i] - meanT)
        }

        val slope = if (varT > 0f) cov / varT else 0f
        val smoothedZ = meanZ + slope * (ts.last() - meanT)
        val closingSpeed = -slope

        if (closingSpeed <= minClosingMps) {
            track.approachCount = 0

            return CollisionState(
                lead = track.detection,
                trackId = track.id,
                distanceM = smoothedZ,
                closingSpeedMps = closingSpeed,
                ttcStatus = TtcStatus.NOT_APPROACHING
            )
        }

        track.approachCount++

        return CollisionState(
            lead = track.detection,
            trackId = track.id,
            distanceM = smoothedZ,
            closingSpeedMps = closingSpeed,
            ttcSeconds =
                if (track.approachCount >= approachFrames) smoothedZ / closingSpeed else null,
            ttcStatus =
                if (track.approachCount >= approachFrames) TtcStatus.APPROACHING else TtcStatus.UNKNOWN
        )
    }

    private fun inDangerZone(detection: Detection): Boolean {
        val centerX = detection.box.centerX()
        return centerX in roiLeft..roiRight
    }

    companion object {
        private const val DEPTH_JUMP_MIN_M = 3f
        private const val DEPTH_JUMP_RATIO = 0.3f
    }
}
