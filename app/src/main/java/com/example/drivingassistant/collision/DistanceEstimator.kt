package com.example.drivingassistant.collision

/** Nguồn của tiêu cự đang dùng. */
enum class FocalSource {
    // Tính từ thông số ống kính / cảm biến điện thoại báo ([CameraIntrinsics])
    DEVICE,

    // Hiệu chỉnh bằng xe ở khoảng cách đã biết (chỉ dùng khi máy không báo thông số)
    CALIBRATED,

    // Ước lượng chung [DistanceEstimator.DEFAULT_FOCAL_TO_LONG_SIDE], sai số theo từng máy
    ESTIMATED
}

/**
 * Tiêu cự camera theo pixel của khung hình đưa vào model.
 */
data class FocalLength(
    val pixels: Double,
    val source: FocalSource
) {
    /** false = tiêu cự ước lượng chung, không lấy từ máy cũng không hiệu chỉnh. */
    val calibrated: Boolean get() = source != FocalSource.ESTIMATED
}

/**
 * Ước lượng khoảng cách bằng mô hình camera lỗ kim: d = f × H / h.
 *
 * f: tiêu cự (pixel), H: chiều cao thực trung bình theo lớp (mét),
 * h: chiều cao hộp trong khung hình (pixel).
 *
 * Cắt khung theo vùng preview hay xoay ảnh không đổi tỉ lệ pixel,
 * nên một giá trị f dùng được cho mọi khung hình của cùng luồng camera.
 */
object DistanceEstimator {

    /**
     * Tỉ lệ f / cạnh dài ảnh của camera chính điện thoại phổ biến
     * (khoảng 26 mm quy đổi 35 mm, cảm biến 4:3: 26 / 34,6 ≈ 0,75).
     * Chỉ dùng khi máy không báo thông số và chưa hiệu chỉnh; sai số theo từng máy.
     */
    const val DEFAULT_FOCAL_TO_LONG_SIDE = 0.75

    // Hộp thấp hơn mức này (pixel) thì sai số chiều cao quá lớn
    const val MIN_BOX_HEIGHT_PX = 8.0

    // Hộp chạm mép trên / dưới khung hình bị cắt, h nhỏ hơn thật, d bị đo xa hơn thật
    const val EDGE_MARGIN = 0.005f

    const val MAX_DISTANCE_METERS = 150.0

    fun defaultFocal(sourceLongSidePx: Int): FocalLength =
        FocalLength(
            pixels = DEFAULT_FOCAL_TO_LONG_SIDE * sourceLongSidePx,
            source = FocalSource.ESTIMATED
        )

    /**
     * Ưu tiên tiêu cự máy báo (cố định theo ống kính, không phụ thuộc người dùng nhập),
     * rồi tới tiêu cự đã hiệu chỉnh, cuối cùng là ước lượng chung.
     */
    fun focal(
        devicePixels: Double?,
        calibratedPixels: Double?,
        sourceLongSidePx: Int
    ): FocalLength =
        when {
            devicePixels != null -> FocalLength(devicePixels, FocalSource.DEVICE)
            calibratedPixels != null -> FocalLength(calibratedPixels, FocalSource.CALIBRATED)
            else -> defaultFocal(sourceLongSidePx)
        }

    /**
     * Khoảng cách (mét) tới đối tượng, hoặc null khi không đo được:
     * hộp bị cắt ở mép trên / dưới, hộp quá nhỏ, hoặc kết quả xa hơn [MAX_DISTANCE_METERS].
     */
    fun distanceMeters(
        box: NormBox,
        frameHeightPx: Int,
        realHeightMeters: Double,
        focalPx: Double
    ): Double? {

        if (box.top <= EDGE_MARGIN || box.bottom >= 1f - EDGE_MARGIN) {
            return null
        }

        val boxHeightPx = box.height.toDouble() * frameHeightPx

        if (boxHeightPx < MIN_BOX_HEIGHT_PX) {
            return null
        }

        val distance = focalPx * realHeightMeters / boxHeightPx

        return distance.takeIf { it <= MAX_DISTANCE_METERS }
    }

    /**
     * Hiệu chỉnh 1 lần: đặt xe ở khoảng cách đã biết d, đo h, suy ra f = d × h / H.
     */
    fun focalFromKnownDistance(
        knownDistanceMeters: Double,
        boxHeightPx: Double,
        realHeightMeters: Double
    ): Double {
        require(knownDistanceMeters > 0.0) { "Khoảng cách hiệu chỉnh phải lớn hơn 0" }
        require(boxHeightPx > 0.0) { "Chiều cao hộp phải lớn hơn 0" }
        require(realHeightMeters > 0.0) { "Chiều cao thực phải lớn hơn 0" }

        return knownDistanceMeters * boxHeightPx / realHeightMeters
    }
}
