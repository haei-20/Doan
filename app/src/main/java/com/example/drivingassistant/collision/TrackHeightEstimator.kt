package com.example.drivingassistant.collision

/** Nguồn của chiều cao H dùng trong d = f × H / h. */
enum class HeightSource {
    // H trung bình của lớp ([VehicleClass.realHeightMeters])
    CLASS_DEFAULT,

    // H đo riêng cho track này từ hình học mặt đường
    MEASURED
}

data class ObjectHeight(
    val meters: Double,
    val source: HeightSource
)

/**
 * Ước lượng chiều cao thật của 1 đối tượng (theo track) để khoảng cách không phụ thuộc
 * H trung bình của lớp: trẻ em thấp hơn 1,65 m sẽ không bị đo xa hơn thật.
 *
 * Đối tượng đứng trên mặt đường phẳng: đáy hộp nằm dưới đường chân trời f × h_cam / d
 * pixel, hộp cao f × H / d pixel, nên H ≈ h_cam × (bottom − top) / (bottom − horizonY)
 * (không cần f hay d).
 *
 * Mỗi mẫu rất nhạy với góc nghiêng của xe (phanh, ổ gà): lệch 1° làm sai khoảng
 * δθ × d / h_cam. Vì vậy chỉ nhận mẫu khi đối tượng ở gần ([minGroundDistanceMeters]
 * tới [maxGroundDistanceMeters] theo hình học mặt đường), lấy median của tối đa
 * [maxSamples] mẫu gần nhất, và chỉ dùng khi đủ [minSamples] mẫu nằm trong khoảng
 * hợp lý của lớp. Lệch đường chân trời cố định (hiệu chỉnh sai) thì median không sửa được.
 *
 * Các ngưỡng là giá trị khởi đầu, chưa hiệu chỉnh trên dữ liệu đo thật.
 * Không thread-safe: chỉ gọi trên luồng phân tích ảnh.
 */
class TrackHeightEstimator(
    private val maxSamples: Int = 30,
    private val minSamples: Int = 5,
    private val minGroundDistanceMeters: Double = 4.0,
    private val maxGroundDistanceMeters: Double = 20.0
) {

    private val samples = ArrayDeque<Double>()

    init {
        require(minSamples in 1..maxSamples) { "minSamples phải trong [1, maxSamples]" }
    }

    /** Số mẫu đang giữ (kể cả mẫu ngoài khoảng hợp lý của lớp hiện tại). */
    val sampleCount: Int get() = samples.size

    /**
     * Thêm 1 mẫu từ hộp của khung hình này; trả về false khi khung hình không đủ điều kiện:
     * hộp chạm mép trên / dưới, hộp quá nhỏ, đáy hộp không nằm dưới đường chân trời,
     * hoặc đối tượng ngoài tầm khoảng cách nhận mẫu.
     */
    fun addSample(
        box: NormBox,
        horizonY: Float,
        cameraHeightMeters: Double,
        focalPx: Double,
        frameHeightPx: Int
    ): Boolean {

        if (box.top <= DistanceEstimator.EDGE_MARGIN || box.bottom >= 1f - DistanceEstimator.EDGE_MARGIN) {
            return false
        }

        if (box.height.toDouble() * frameHeightPx < DistanceEstimator.MIN_BOX_HEIGHT_PX) {
            return false
        }

        val belowHorizon = (box.bottom - horizonY).toDouble()

        if (belowHorizon <= 0.0) {
            return false
        }

        val groundDistance = focalPx * cameraHeightMeters / (belowHorizon * frameHeightPx)

        if (groundDistance < minGroundDistanceMeters || groundDistance > maxGroundDistanceMeters) {
            return false
        }

        samples.addLast(cameraHeightMeters * box.height / belowHorizon)

        while (samples.size > maxSamples) {
            samples.removeFirst()
        }

        return true
    }

    /**
     * Chiều cao dùng cho d = f × H / h: median các mẫu nằm trong khoảng hợp lý của
     * [vehicleClass] khi đủ [minSamples] mẫu, không thì H trung bình của lớp.
     * Lọc theo lớp lúc đọc vì lớp của track có thể đổi (ô tô / xe tải / xe buýt).
     */
    fun height(vehicleClass: VehicleClass): ObjectHeight {

        val valid =
            samples
                .filter { it in vehicleClass.minHeightMeters..vehicleClass.maxHeightMeters }
                .sorted()

        if (valid.size < minSamples) {
            return ObjectHeight(vehicleClass.realHeightMeters, HeightSource.CLASS_DEFAULT)
        }

        val middle = valid.size / 2

        val median =
            if (valid.size % 2 == 1) {
                valid[middle]
            } else {
                (valid[middle - 1] + valid[middle]) / 2.0
            }

        return ObjectHeight(median, HeightSource.MEASURED)
    }
}
