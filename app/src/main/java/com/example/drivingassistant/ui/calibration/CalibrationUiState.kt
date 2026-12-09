package com.example.drivingassistant.ui.calibration

import com.example.drivingassistant.collision.CollisionSceneState
import com.example.drivingassistant.collision.FocalSource
import com.example.drivingassistant.collision.VehicleFrame
import com.example.drivingassistant.data.local.VehicleProfile

/** Thông báo kết quả dưới các ô nhập; isError quyết định màu chữ. */
data class CalibrationMessage(
    val text: String,
    val isError: Boolean
)

/**
 * Trạng thái màn Hiệu chỉnh.
 *
 * vehicle: xe đang chọn; savedFocalPx: tiêu cự đã hiệu chỉnh (null = chưa có).
 * vehicleFrame, scene: kết quả model xe của khung hình gần nhất (vehicleFrame null = model
 * chưa xử lý khung nào).
 */
data class CalibrationUiState(
    val cameraHeightText: String = "",
    val referenceHeightText: String = "",
    val distanceText: String = CalibrationViewModel.DEFAULT_KNOWN_DISTANCE_TEXT,
    val vehicle: VehicleProfile? = null,
    val savedFocalPx: Double? = null,
    val vehicleFrame: VehicleFrame? = null,
    val scene: CollisionSceneState = CollisionSceneState(),
    val modelError: String? = null,
    val resultMessage: CalibrationMessage? = null
) {

    /** Máy đã báo tiêu cự thì không cần hiệu chỉnh tiêu cự, khoảng cách xe mẫu không dùng tới. */
    val deviceFocalInUse: Boolean
        get() = scene.focal?.source == FocalSource.DEVICE

    /** Lỗi model, hoặc chưa chọn xe; null = không có vấn đề. */
    val warning: String?
        get() = modelError ?: if (vehicle == null) CalibrationViewModel.NO_VEHICLE_MESSAGE else null

    /** Không có model thì không có khung xe để đo; chưa chọn xe thì không có chỗ lưu. */
    val canCalibrate: Boolean
        get() = modelError == null && vehicle != null

    /** Có tiêu cự hoặc đường chân trời đã lưu để xoá. */
    val hasSavedCalibration: Boolean
        get() = savedFocalPx != null || vehicle?.cameraGeometry != null
}
