package com.example.drivingassistant.collision

/**
 * Chọn đối tượng dùng để hiệu chỉnh: xe phía trước ([CollisionSceneState.leadVehicle]);
 * không có thì phương tiện (không phải người) đã xác nhận có hộp cao nhất, tức gần nhất.
 */
fun selectCalibrationTarget(state: CollisionSceneState): TrackedObject? =
    state.leadVehicle
        ?: state.objects
            .filter { it.vehicleClass.isVehicle }
            .maxByOrNull { it.box.height }

/** Kết quả đo chiều cao hộp để hiệu chỉnh tiêu cự. */
sealed interface HeightMeasurement {

    /** Chưa có khung hình nào của track đang theo dõi. */
    data object NoSample : HeightMeasurement

    /** Hộp chạm mép trên / dưới khung hình trong các khung gần đây, chiều cao bị cắt. */
    data object CutOff : HeightMeasurement

    /** Chiều cao hộp trung bình (pixel) trên [frames] khung hình gần nhất. */
    data class Height(val averagePx: Double, val frames: Int) : HeightMeasurement
}

/**
 * Lấy trung bình chiều cao hộp (pixel) của 1 track qua tối đa [maxFrames] khung hình
 * gần nhất để giảm nhiễu từng khung. Đổi sang track khác thì bắt đầu lại.
 * Không thread-safe: chỉ gọi trên luồng giao diện.
 */
class BoxHeightAverager(
    private val maxFrames: Int = 10
) {

    private class Sample(val heightPx: Double, val touchesEdge: Boolean)

    private val samples = ArrayDeque<Sample>()

    var trackId: Int? = null
        private set

    init {
        require(maxFrames > 0) { "maxFrames phải lớn hơn 0" }
    }

    fun add(trackId: Int, box: NormBox, frameHeightPx: Int) {

        if (trackId != this.trackId) {
            reset()
            this.trackId = trackId
        }

        samples.addLast(
            Sample(
                heightPx = box.height.toDouble() * frameHeightPx,
                touchesEdge =
                    box.top <= DistanceEstimator.EDGE_MARGIN ||
                            box.bottom >= 1f - DistanceEstimator.EDGE_MARGIN
            )
        )

        while (samples.size > maxFrames) {
            samples.removeFirst()
        }
    }

    fun reset() {
        samples.clear()
        trackId = null
    }

    fun measure(): HeightMeasurement =
        when {
            samples.isEmpty() -> HeightMeasurement.NoSample

            samples.any { it.touchesEdge } -> HeightMeasurement.CutOff

            else -> HeightMeasurement.Height(
                averagePx = samples.sumOf { it.heightPx } / samples.size,
                frames = samples.size
            )
        }
}
