package com.example.drivingassistant.data.local

/**
 * Thông số của 1 xe của người dùng. Người dùng có thể có nhiều xe; mỗi xe gắn điện thoại
 * ở vị trí khác nhau nên lưu riêng theo xe.
 *
 * cameraHeightMeters: chiều cao camera so với mặt đường (người dùng đo); null = chưa đo.
 * Hiện chỉ lưu lại, chưa dùng khi tính khoảng cách: khoảng cách dùng chiều cao trung bình
 * theo lớp ([com.example.drivingassistant.collision.VehicleClass.realHeightMeters]).
 * bumperOffsetMeters: khoảng cách ngang từ camera tới mũi xe; cảnh báo và TTC tính tới mũi xe.
 */
data class VehicleProfile(
    val id: String,
    val name: String,
    val cameraHeightMeters: Double?,
    val bumperOffsetMeters: Double
) {

    /** Sửa thông số người dùng nhập. */
    fun edited(
        name: String,
        cameraHeightMeters: Double?,
        bumperOffsetMeters: Double
    ): VehicleProfile =
        copy(
            name = name.trim(),
            cameraHeightMeters = cameraHeightMeters,
            bumperOffsetMeters = bumperOffsetMeters
        )

    companion object {

        const val MAX_NAME_LENGTH = 40

        const val MIN_CAMERA_HEIGHT_M = 0.5
        const val MAX_CAMERA_HEIGHT_M = 3.0

        // Camera (điện thoại gắn kính lái) → mũi xe của xe con, ước lượng
        const val DEFAULT_BUMPER_OFFSET_M = 2.0
        const val MAX_BUMPER_OFFSET_M = 5.0

        /**
         * Kiểm tra dữ liệu người dùng nhập. Trả về câu báo lỗi, hoặc null khi hợp lệ.
         * bumperOffsetMeters = null nghĩa là ô nhập không đọc được thành số.
         */
        fun validate(
            name: String,
            cameraHeightMeters: Double?,
            cameraHeightBlank: Boolean,
            bumperOffsetMeters: Double?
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

                else -> null
            }

        /** Đọc số người dùng nhập, chấp nhận cả dấu phẩy thập phân ("1,3"). */
        fun parseMeters(text: String): Double? =
            text.trim().replace(',', '.').toDoubleOrNull()
    }
}
