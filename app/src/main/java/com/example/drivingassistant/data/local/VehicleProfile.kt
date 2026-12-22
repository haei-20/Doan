package com.example.drivingassistant.data.local

import com.example.drivingassistant.collision.CameraGeometry

/**
 * Thông số của 1 xe của người dùng. Xe thuộc tài khoản và đồng bộ qua máy chủ; mỗi xe gắn
 * điện thoại ở vị trí khác nhau nên cấu hình camera lưu riêng theo xe.
 *
 * bumperOffsetMeters: khoảng cách ngang từ camera tới mũi xe; cảnh báo và TTC tính tới mũi xe.
 *
 * Các trường còn lại chỉ dùng cho cách tính khoảng cách bằng đường chân trời
 * ([DistanceMethod.HORIZON]) và được nhập / tính ở màn Hiệu chỉnh:
 * cameraHeightMeters: chiều cao camera so với mặt đường (người dùng đo); null = chưa nhập.
 * referenceHeightMeters: chiều cao thật của xe mẫu đỗ phía trước khi hiệu chỉnh camera;
 * null = dùng chiều cao trung bình theo lớp của xe mẫu.
 * horizonOffsetPx, horizonLandscape: đường chân trời do màn hiệu chỉnh tính ra, xem
 * [CameraGeometry]; null = chưa hiệu chỉnh với xe này.
 * calibratedFocalPx: tiêu cự (pixel) tính từ xe mẫu, chỉ có khi máy không báo tiêu cự.
 * calibratedDeviceId: điện thoại đã hiệu chỉnh. Đường chân trời và tiêu cự chỉ đúng với
 * camera của máy đó, xem [calibratedElsewhere].
 *
 * calibratedElsewhere: hiệu chỉnh làm trên điện thoại khác, máy này không dùng được. Không
 * lưu lại; [AppSettings] tính khi nạp xe ([forDevice]). Các số vẫn giữ nguyên để sửa tên xe
 * trên máy này không làm mất hiệu chỉnh của máy kia.
 */
data class VehicleProfile(
    val id: String,
    val name: String,
    val cameraHeightMeters: Double? = null,
    val bumperOffsetMeters: Double,
    val horizonOffsetPx: Double? = null,
    val horizonLandscape: Boolean? = null,
    val referenceHeightMeters: Double? = null,
    val calibratedFocalPx: Double? = null,
    val calibratedDeviceId: String? = null,
    val calibratedElsewhere: Boolean = false
) {

    /** Vị trí camera dùng khi lái, hoặc null khi chưa đủ chiều cao camera và đường chân trời. */
    val cameraGeometry: CameraGeometry?
        get() {
            if (calibratedElsewhere) {
                return null
            }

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

    /** Tiêu cự hiệu chỉnh dùng được trên máy này; null = không có. */
    val usableFocalPx: Double?
        get() = calibratedFocalPx.takeUnless { calibratedElsewhere }

    /** Xác định hiệu chỉnh đã lưu có dùng được trên điện thoại [deviceId] không. */
    fun forDevice(deviceId: String): VehicleProfile =
        copy(
            calibratedElsewhere =
                horizonOffsetPx != null &&
                        calibratedDeviceId != null &&
                        calibratedDeviceId != deviceId
        )

    /** Sửa thông số nhập ở hộp thoại xe; không đụng tới hiệu chỉnh camera. */
    fun edited(
        name: String,
        bumperOffsetMeters: Double
    ): VehicleProfile =
        copy(
            name = name.trim(),
            bumperOffsetMeters = bumperOffsetMeters
        )

    /** Lưu kết quả hiệu chỉnh cùng chiều cao camera và xe mẫu đã dùng để tính ra nó. */
    fun calibrated(
        cameraHeightMeters: Double,
        referenceHeightMeters: Double?,
        geometry: CameraGeometry,
        focalPx: Double?,
        deviceId: String
    ): VehicleProfile =
        copy(
            cameraHeightMeters = cameraHeightMeters,
            referenceHeightMeters = referenceHeightMeters,
            horizonOffsetPx = geometry.horizonOffsetPx,
            horizonLandscape = geometry.landscape,
            calibratedFocalPx = focalPx,
            calibratedDeviceId = deviceId,
            calibratedElsewhere = false
        )

    /** Xoá đường chân trời và tiêu cự, giữ chiều cao đã nhập để lần hiệu chỉnh sau điền sẵn. */
    fun withoutCalibration(): VehicleProfile =
        copy(
            horizonOffsetPx = null,
            horizonLandscape = null,
            calibratedFocalPx = null,
            calibratedDeviceId = null,
            calibratedElsewhere = false
        )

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
         * Kiểm tra dữ liệu hộp thoại xe. Trả về câu báo lỗi, hoặc null khi hợp lệ.
         * bumperOffsetMeters = null nghĩa là ô nhập không đọc được thành số.
         */
        fun validate(
            name: String,
            bumperOffsetMeters: Double?
        ): String? =
            when {
                name.isBlank() ->
                    "Vui lòng nhập tên xe"

                name.trim().length > MAX_NAME_LENGTH ->
                    "Tên xe tối đa $MAX_NAME_LENGTH ký tự"

                bumperOffsetMeters == null ||
                        bumperOffsetMeters < 0.0 ||
                        bumperOffsetMeters > MAX_BUMPER_OFFSET_M ->
                    "Camera → mũi xe từ 0 đến 5 m"

                else -> null
            }

        /**
         * Kiểm tra số nhập ở màn Hiệu chỉnh. Chiều cao camera bắt buộc; chiều cao xe mẫu
         * được để trống (dùng chiều cao trung bình của loại xe).
         */
        fun validateCalibration(
            cameraHeightMeters: Double?,
            referenceHeightMeters: Double?,
            referenceHeightBlank: Boolean
        ): String? =
            when {
                cameraHeightMeters == null ||
                        cameraHeightMeters < MIN_CAMERA_HEIGHT_M ||
                        cameraHeightMeters > MAX_CAMERA_HEIGHT_M ->
                    "Chiều cao camera từ 0,5 đến 3 m"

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
