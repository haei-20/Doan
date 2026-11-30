package com.example.drivingassistant.collision

/**
 * Vị trí camera so với mặt đường, hiệu chỉnh bằng một ô tô mẫu đỗ phía trước.
 * Dùng để đo chiều cao thật của từng đối tượng ([TrackHeightEstimator]) và đặt
 * đường chân trời cho [FrontZone].
 *
 * cameraHeightMeters: chiều cao camera so với mặt đường (đo bằng thước).
 * horizonOffsetPx: đường chân trời cách tâm khung hình theo chiều dọc (pixel của khung
 * hình đưa vào model, dương là dưới tâm). Khung hình được cắt giữa theo vùng xem trước
 * và không phóng to, nên độ lệch theo pixel giữ nguyên giữa màn hiệu chỉnh và màn lái
 * xe (hai vùng xem trước khác kích thước), còn toạ độ 0..1 thì không.
 * landscape: hướng khung hình lúc hiệu chỉnh; khung hình khác hướng thì không dùng được.
 *
 * Giả định: mặt đường phẳng, camera không nghiêng ngang, điện thoại không đổi góc gắn
 * sau khi hiệu chỉnh.
 */
data class CameraGeometry(
    val cameraHeightMeters: Double,
    val horizonOffsetPx: Double,
    val landscape: Boolean
) {

    init {
        require(cameraHeightMeters > 0.0) { "Chiều cao camera phải lớn hơn 0" }
    }

    /**
     * Đường chân trời theo toạ độ 0..1 của khung hình kích thước này, hoặc null khi
     * khung hình khác hướng lúc hiệu chỉnh hay đường chân trời nằm ngoài khung.
     */
    fun horizonY(frameWidthPx: Int, frameHeightPx: Int): Float? {

        if (frameHeightPx <= 0 || (frameWidthPx > frameHeightPx) != landscape) {
            return null
        }

        val y = 0.5 + horizonOffsetPx / frameHeightPx

        return if (y >= 0.0 && y < 1.0) y.toFloat() else null
    }

    companion object {

        /**
         * Hiệu chỉnh từ xe mẫu đứng trên mặt đường, chiều cao thật [vehicleHeightMeters].
         *
         * Ở khoảng cách d, đáy hộp nằm dưới đường chân trời f × h_cam / d pixel, còn hộp cao
         * f × H / d pixel, nên chân trời = đáy − chiều cao hộp × h_cam / H (không cần d hay f).
         *
         * Trả về null khi đường chân trời tính ra nằm ngoài khung hình: thường do nhập sai
         * chiều cao camera hoặc chiều cao xe.
         */
        fun fromCalibration(
            boxBottomPx: Double,
            boxHeightPx: Double,
            frameWidthPx: Int,
            frameHeightPx: Int,
            cameraHeightMeters: Double,
            vehicleHeightMeters: Double
        ): CameraGeometry? {
            require(boxHeightPx > 0.0) { "Chiều cao hộp phải lớn hơn 0" }
            require(frameHeightPx > 0) { "Chiều cao khung hình phải lớn hơn 0" }
            require(cameraHeightMeters > 0.0) { "Chiều cao camera phải lớn hơn 0" }
            require(vehicleHeightMeters > 0.0) { "Chiều cao xe phải lớn hơn 0" }

            val horizonPx = boxBottomPx - boxHeightPx * cameraHeightMeters / vehicleHeightMeters

            if (horizonPx < 0.0 || horizonPx >= frameHeightPx) {
                return null
            }

            return CameraGeometry(
                cameraHeightMeters = cameraHeightMeters,
                horizonOffsetPx = horizonPx - frameHeightPx / 2.0,
                landscape = frameWidthPx > frameHeightPx
            )
        }
    }
}
