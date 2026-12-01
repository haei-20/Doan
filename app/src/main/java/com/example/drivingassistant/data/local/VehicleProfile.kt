package com.example.drivingassistant.data.local

import com.example.drivingassistant.collision.CameraGeometry
import kotlin.math.round

/** Tình trạng hiệu chỉnh camera của 1 xe. */
enum class CalibrationStatus {
    MISSING_CAMERA_HEIGHT,
    NOT_CALIBRATED,
    CALIBRATED
}

/**
 * Thông số của 1 xe của người dùng. Người dùng có thể có nhiều xe; mỗi xe gắn điện thoại
 * ở vị trí khác nhau nên lưu riêng theo xe.
 *
 * bumperOffsetMeters: khoảng cách ngang từ camera tới mũi xe; cảnh báo và TTC tính tới mũi xe.
 *
 * Các giá trị dưới chỉ dùng khi tính khoảng cách theo từng vật
 * ([com.example.drivingassistant.collision.DistanceMethod.OBJECT_HEIGHT]):
 * cameraHeightMeters: chiều cao camera so với mặt đường (người dùng đo); null = chưa đo.
 * referenceHeightMeters: chiều cao thật của xe mẫu đỗ phía trước khi hiệu chỉnh;
 * null = dùng chiều cao trung bình theo loại xe của xe mẫu.
 * horizonOffsetPx, horizonLandscape: đường chân trời do màn Hiệu chỉnh tính ra, xem
 * [CameraGeometry]; null = chưa hiệu chỉnh với xe này.
 */
data class VehicleProfile(
    val id: String,
    val name: String,
    val bumperOffsetMeters: Double,
    val cameraHeightMeters: Double? = null,
    val referenceHeightMeters: Double? = null,
    val horizonOffsetPx: Double? = null,
    val horizonLandscape: Boolean? = null
) {

    /** Vị trí camera khi lái, hoặc null khi chưa đủ chiều cao camera và đường chân trời. */
    val cameraGeometry: CameraGeometry?
        get() {
            return CameraGeometry(
                cameraHeightMeters = cameraHeightMeters ?: return null,
                horizonOffsetPx = horizonOffsetPx ?: return null,
                landscape = horizonLandscape ?: return null
            )
        }

    val calibration: CalibrationStatus
        get() = when {
            cameraHeightMeters == null -> CalibrationStatus.MISSING_CAMERA_HEIGHT
            cameraGeometry == null -> CalibrationStatus.NOT_CALIBRATED
            else -> CalibrationStatus.CALIBRATED
        }

    /**
     * Đường chân trời được tính từ chiều cao camera và chiều cao xe mẫu lúc hiệu chỉnh,
     * nên đổi một trong hai thì phải hiệu chỉnh lại.
     */
    fun needsRecalibration(cameraHeight: Double?, referenceHeight: Double?): Boolean =
        calibration == CalibrationStatus.CALIBRATED &&
                (cameraHeight != cameraHeightMeters || referenceHeight != referenceHeightMeters)

    /** Sửa thông số người dùng nhập; đổi chiều cao thì xoá đường chân trời cũ. */
    fun edited(
        name: String,
        bumperOffsetMeters: Double,
        cameraHeightMeters: Double?,
        referenceHeightMeters: Double?
    ): VehicleProfile {
        val clearHorizon = needsRecalibration(cameraHeightMeters, referenceHeightMeters)

        return copy(
            name = name.trim(),
            bumperOffsetMeters = bumperOffsetMeters,
            cameraHeightMeters = cameraHeightMeters,
            referenceHeightMeters = referenceHeightMeters,
            horizonOffsetPx = if (clearHorizon) null else horizonOffsetPx,
            horizonLandscape = if (clearHorizon) null else horizonLandscape
        )
    }

    /** Lưu kết quả hiệu chỉnh; null = xoá đường chân trời, giữ chiều cao đã nhập. */
    fun withGeometry(geometry: CameraGeometry?): VehicleProfile =
        copy(
            cameraHeightMeters = geometry?.cameraHeightMeters ?: cameraHeightMeters,
            horizonOffsetPx = geometry?.horizonOffsetPx,
            horizonLandscape = geometry?.landscape
        )

    companion object {

        const val MAX_NAME_LENGTH = 40

        // Camera (điện thoại gắn kính lái) → mũi xe của xe con, ước lượng
        const val DEFAULT_BUMPER_OFFSET_M = 2.0
        const val MAX_BUMPER_OFFSET_M = 5.0

        val CAMERA_HEIGHT_RANGE_M = 0.5..3.0

        // Chiều cao xe mẫu khi hiệu chỉnh (xe con thấp tới xe tải)
        val REFERENCE_HEIGHT_RANGE_M = 0.8..4.5

        /**
         * Kiểm tra dữ liệu người dùng nhập. Trả về câu báo lỗi, hoặc null khi hợp lệ.
         * bumperOffsetMeters = null nghĩa là ô nhập không đọc được thành số.
         * Hai chiều cao đọc bằng [parseOptionalMeters]: null = để trống.
         */
        fun validate(
            name: String,
            bumperOffsetMeters: Double?,
            cameraHeightMeters: Double? = null,
            referenceHeightMeters: Double? = null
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

                cameraHeightMeters != null && cameraHeightMeters !in CAMERA_HEIGHT_RANGE_M ->
                    "Chiều cao camera từ 0,5 đến 3 m, hoặc để trống"

                referenceHeightMeters != null &&
                        referenceHeightMeters !in REFERENCE_HEIGHT_RANGE_M ->
                    "Chiều cao xe mẫu từ 0,8 đến 4,5 m, hoặc để trống"

                else -> null
            }

        /** Đọc số người dùng nhập, chấp nhận cả dấu phẩy thập phân ("1,3"). */
        fun parseMeters(text: String): Double? =
            text.trim().replace(',', '.').toDoubleOrNull()

        /**
         * Ô được để trống (null). Nhập chữ thì trả về NaN để [validate] báo lỗi.
         * Làm tròn tới cm như số hiện trên màn hình: mở hộp thoại rồi bấm Lưu mà không sửa gì
         * thì chiều cao giữ nguyên, không bị coi là đã đổi.
         */
        fun parseOptionalMeters(text: String): Double? =
            when {
                text.isBlank() -> null
                else -> parseMeters(text)?.let { round(it * 100) / 100 } ?: Double.NaN
            }
    }
}
