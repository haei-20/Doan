package com.example.drivingassistant.collision

import kotlin.math.abs

enum class TtcStatus {
    // Đang tiến lại gần, có TTC
    VALID,

    // Đứng yên tương đối hoặc đang đi xa: không có TTC
    NOT_APPROACHING,

    // Chưa đủ mẫu khoảng cách trong cửa sổ thời gian để tính tốc độ
    INSUFFICIENT_HISTORY,

    // Không đo được khoảng cách
    NO_DISTANCE
}

/**
 * Trạng thái chuyển động tương đối của 1 track.
 *
 * distanceMeters: khoảng cách đã làm mượt (EMA).
 * closingSpeedMps: tốc độ tiếp cận v = −Δd/Δt (m/s), dương là đang lại gần.
 * ttcSeconds: TTC = d / v, chỉ có khi ttcStatus = VALID.
 */
data class MotionState(
    val distanceMeters: Double? = null,
    val closingSpeedMps: Double? = null,
    val ttcSeconds: Double? = null,
    val ttcStatus: TtcStatus = TtcStatus.NO_DISTANCE
) {

    /**
     * Đổi gốc đo từ camera sang mũi (cản trước) xe mình, cách camera [offsetMeters] theo
     * phương ngang: khoảng cách trừ [offsetMeters] (không âm) và TTC = khoảng cách mới /
     * tốc độ tiếp cận. Tốc độ tiếp cận và trạng thái TTC không đổi.
     *
     * Bỏ qua đầu xe thì TTC bị báo dài hơn thật [offsetMeters] / v, tức cảnh báo muộn:
     * 2 m ở 20 km/h là ~0,36 s.
     */
    fun fromBumper(offsetMeters: Double): MotionState {

        val distance = distanceMeters

        if (offsetMeters <= 0.0 || distance == null) {
            return this
        }

        val gap = (distance - offsetMeters).coerceAtLeast(0.0)

        val closing = closingSpeedMps

        return copy(
            distanceMeters = gap,
            ttcSeconds =
                if (ttcStatus == TtcStatus.VALID && closing != null && closing > 0.0) {
                    gap / closing
                } else {
                    null
                }
        )
    }
}

/**
 * Chuỗi khoảng cách của 1 track theo thời gian thật của khung hình.
 *
 * - Làm mượt khoảng cách bằng EMA để giảm nhiễu từng khung hình.
 * - Tốc độ tiếp cận là độ dốc (bình phương tối thiểu) của khoảng cách đo
 *   theo timestamp trong cửa sổ [windowMs], nên khung hình rớt hay FPS thay đổi
 *   không làm sai Δt.
 * - Mất mẫu lâu hơn [maxGapMs] thì xoá lịch sử, không kéo dài giá trị cũ.
 * - Một mẫu lệch quá [outlierRatio] so với giá trị mượt bị bỏ; lệch liên tiếp
 *   [maxOutliers] lần thì coi là khoảng cách đã thật sự đổi và bắt đầu lại.
 *
 * Các ngưỡng là giá trị khởi đầu, chưa hiệu chỉnh trên dữ liệu có nhãn.
 */
class DistanceHistory(
    private val windowMs: Long = 1500L,
    private val minSpanMs: Long = 500L,
    private val minSamples: Int = 4,
    private val maxGapMs: Long = 700L,
    private val smoothingAlpha: Double = 0.4,
    private val minClosingSpeedMps: Double = 0.5,
    private val outlierRatio: Double = 0.5,
    private val maxOutliers: Int = 3
) {

    private class Sample(val timestampMs: Long, val distanceMeters: Double)

    /**
     * Chiều cao thực H dùng trong d = f × H / h vừa đổi (H đo theo track thay H của lớp,
     * hoặc lớp của track đổi): mọi khoảng cách cũ tỉ lệ với H nên nhân cùng [factor] =
     * H mới / H cũ để chuỗi liền mạch. Không đổi tỉ lệ thì bước nhảy khoảng cách bị
     * coi là đang lại gần (hoặc đi xa) và sinh TTC giả. TTC = d / v không đổi.
     */
    fun rescale(factor: Double) {
        require(factor > 0.0) { "Tỉ lệ phải lớn hơn 0" }

        if (factor == 1.0) {
            return
        }

        for (i in samples.indices) {
            val sample = samples[i]
            samples[i] = Sample(sample.timestampMs, sample.distanceMeters * factor)
        }

        smoothed = smoothed?.let { it * factor }
        state = computeState()
    }

    private val samples = ArrayDeque<Sample>()

    private var smoothed: Double? = null

    private var lastSampleMs: Long? = null

    private var outlierCount = 0

    var state = MotionState()
        private set

    /**
     * rawDistanceMeters = null: khung hình này không đo được khoảng cách.
     */
    fun update(timestampMs: Long, rawDistanceMeters: Double?): MotionState {

        val last = lastSampleMs

        if (last != null && timestampMs - last > maxGapMs) {
            reset()
        }

        if (rawDistanceMeters != null) {
            addSample(timestampMs, rawDistanceMeters)
        }

        state = computeState()
        return state
    }

    private fun addSample(timestampMs: Long, raw: Double) {

        val current = smoothed

        if (current != null && abs(raw - current) / current > outlierRatio) {
            outlierCount++

            if (outlierCount < maxOutliers) {
                return
            }

            reset()
        } else {
            outlierCount = 0
        }

        smoothed =
            smoothed?.let { smoothingAlpha * raw + (1 - smoothingAlpha) * it } ?: raw

        samples.addLast(Sample(timestampMs, raw))
        lastSampleMs = timestampMs

        while (samples.isNotEmpty() && timestampMs - samples.first().timestampMs > windowMs) {
            samples.removeFirst()
        }
    }

    private fun computeState(): MotionState {

        val distance = smoothed ?: return MotionState()

        val spanMs =
            if (samples.isEmpty()) 0L else samples.last().timestampMs - samples.first().timestampMs

        if (samples.size < minSamples || spanMs < minSpanMs) {
            return MotionState(
                distanceMeters = distance,
                ttcStatus = TtcStatus.INSUFFICIENT_HISTORY
            )
        }

        val closingSpeed = -slopeMetersPerSecond()

        if (closingSpeed <= minClosingSpeedMps) {
            return MotionState(
                distanceMeters = distance,
                closingSpeedMps = closingSpeed,
                ttcStatus = TtcStatus.NOT_APPROACHING
            )
        }

        return MotionState(
            distanceMeters = distance,
            closingSpeedMps = closingSpeed,
            ttcSeconds = distance / closingSpeed,
            ttcStatus = TtcStatus.VALID
        )
    }

    /** Độ dốc bình phương tối thiểu của khoảng cách theo thời gian (m/s). */
    private fun slopeMetersPerSecond(): Double {

        val t0 = samples.first().timestampMs

        val meanT = samples.sumOf { (it.timestampMs - t0) / 1000.0 } / samples.size
        val meanD = samples.sumOf { it.distanceMeters } / samples.size

        var covariance = 0.0
        var variance = 0.0

        samples.forEach {
            val dt = (it.timestampMs - t0) / 1000.0 - meanT
            covariance += dt * (it.distanceMeters - meanD)
            variance += dt * dt
        }

        return if (variance <= 0.0) 0.0 else covariance / variance
    }

    private fun reset() {
        samples.clear()
        smoothed = null
        lastSampleMs = null
        outlierCount = 0
    }
}
