package com.example.drivingassistant.data.local

import com.example.drivingassistant.collision.CameraGeometry

/**
 * Thông số của 1 xe của người dùng. Người dùng có thể có nhiều xe; mỗi xe gắn điện thoại
 * ở vị trí khác nhau nên chiều cao camera, khoảng cách tới mũi xe và đường chân trời
 * (hiệu chỉnh bằng camera) lưu riêng theo xe. Tiêu cự camera thuộc về điện thoại, không
 * thuộc về xe, nên vẫn lưu chung trong [AppSettings.calibratedFocalPx].
 *
 * cameraHeightMeters: chiều cao camera so với mặt đường (người dùng đo); null = chưa đo,
 * khi đó không đo chiều cao từng đối tượng mà dùng chiều cao trung bình theo lớp.
 * bumperOffsetMeters: khoảng cách ngang từ camera tới mũi xe; cảnh báo và TTC tính tới mũi xe.
 * referenceHeightMeters: chiều cao thật của xe mẫu đỗ phía trước khi hiệu chỉnh camera;
 * null = dùng chiều cao trung bình theo lớp của xe mẫu.
 * horizonOffsetPx, horizonLandscape: đường chân trời do màn hiệu chỉnh tính ra, xem
 * [CameraGeometry]; null = chưa hiệu chỉnh với xe này.
 */
data class VehicleProfile(
    val id: String,
    val name: String,
    val cameraHeightMeters: Double?,
    val bumperOffsetMeters: Double,
    val horizonOffsetPx: Double? = null,
    val horizonLandscape: Boolean? = null,
    val referenceHeightMeters: Double? = null
) {

    /** Vị trí camera dùng khi lái, hoặc null khi chưa đủ chiều cao camera và đường chân trời. */
    val cameraGeometry: CameraGeometry?
        get() {
            val height = cameraHeightMeters ?: return null
            val offset = horizonOffsetPx ?: return null
            val landscape = horizonLandscape ?: return null

            if (height <= 0.0) {
                return null
            }

            return CameraGeometry(
                cameraHeightMeters = height,
                horizonOffsetPx = offset,
                landscape = landscape
            )
        }

    val isCalibrated: Boolean
        get() = cameraGeometry != null

    /**
     * Sửa thông số người dùng nhập. Đường chân trời được tính từ chiều cao camera và chiều
     * cao xe mẫu lúc hiệu chỉnh, nên đổi một trong hai thì xoá đường chân trời cũ (phải
     * hiệu chỉnh lại).
     */
    fun edited(
        name: String,
        cameraHeightMeters: Double?,
        bumperOffsetMeters: Double,
        referenceHeightMeters: Double? = this.referenceHeightMeters
    ): VehicleProfile {
        val geometryChanged =
            cameraHeightMeters != this.cameraHeightMeters ||
                    referenceHeightMeters != this.referenceHeightMeters

        return copy(
            name = name.trim(),
            cameraHeightMeters = cameraHeightMeters,
            bumperOffsetMeters = bumperOffsetMeters,
            referenceHeightMeters = referenceHeightMeters,
            horizonOffsetPx = if (geometryChanged) null else horizonOffsetPx,
            horizonLandscape = if (geometryChanged) null else horizonLandscape
        )
    }

    /** Lưu kết quả hiệu chỉnh; null = xoá đường chân trời, giữ chiều cao camera đã nhập. */
    fun withGeometry(geometry: CameraGeometry?): VehicleProfile =
        if (geometry == null) {
            copy(horizonOffsetPx = null, horizonLandscape = null)
        } else {
            copy(
                cameraHeightMeters = geometry.cameraHeightMeters,
                horizonOffsetPx = geometry.horizonOffsetPx,
                horizonLandscape = geometry.landscape
            )
        }

    companion object {

        const val MAX_NAME_LENGTH = 40

        const val MIN_CAMERA_HEIGHT_M = 0.5
        const val MAX_CAMERA_HEIGHT_M = 3.0

        // Camera (điện thoại gắn kính lái) → mũi xe của xe con, ước lượng
        const val DEFAULT_BUMPER_OFFSET_M = 2.0
        const val MAX_BUMPER_OFFSET_M = 5.0

        // Chiều cao xe mẫu khi hiệu chỉnh (xe con thấp tới xe tải)
        const val MIN_REFERENCE_HEIGHT_M = 0.8
        const val MAX_REFERENCE_HEIGHT_M = 4.5

        /**
         * Kiểm tra dữ liệu người dùng nhập. Trả về câu báo lỗi, hoặc null khi hợp lệ.
         * bumperOffsetMeters = null nghĩa là ô nhập không đọc được thành số.
         * Chiều cao xe mẫu được để trống.
         */
        fun validate(
            name: String,
            cameraHeightMeters: Double?,
            cameraHeightBlank: Boolean,
            bumperOffsetMeters: Double?,
            referenceHeightMeters: Double? = null,
            referenceHeightBlank: Boolean = true
        ): String? =
            when {
                name.isBlank() ->
                    "Vui lòng nhập tên xe"

                name.trim().length > MAX_NAME_LENGTH ->
                    "Tên xe tối đa $MAX_NAME_LENGTH ký tự"

                !cameraHeightBlank &&
                        (cameraHeightMeters == null ||
                                cameraHeightMeters < MIN_CAMERA_HEIGHT_M ||
                                cameraHeightMeters > MAX_CAMERA_HEIGHT_M) ->
                    "Chiều cao camera từ 0,5 đến 3 m, hoặc để trống"

                bumperOffsetMeters == null ||
                        bumperOffsetMeters < 0.0 ||
                        bumperOffsetMeters > MAX_BUMPER_OFFSET_M ->
                    "Camera → mũi xe từ 0 đến 5 m"

                !referenceHeightBlank &&
                        (referenceHeightMeters == null ||
                                referenceHeightMeters < MIN_REFERENCE_HEIGHT_M ||
                                referenceHeightMeters > MAX_REFERENCE_HEIGHT_M) ->
                    "Chiều cao xe mẫu từ 0,8 đến 4,5 m, hoặc để trống"

                else -> null
            }

        /** Đọc số người dùng nhập, chấp nhận cả dấu phẩy thập phân ("1,3"). */
        fun parseMeters(text: String): Double? =
            text.trim().replace(',', '.').toDoubleOrNull()
    }
}
