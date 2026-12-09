package com.example.drivingassistant.data.repository

import com.example.drivingassistant.collision.CameraGeometry
import com.example.drivingassistant.data.local.AppSettings
import com.example.drivingassistant.data.local.DistanceMethod
import com.example.drivingassistant.data.local.VehicleProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Hồ sơ xe (mỗi xe một bộ chiều cao camera, mũi xe, đường chân trời) và các thông số
 * màn lái xe / màn hiệu chỉnh lấy từ xe đang chọn. Dữ liệu nằm ở [AppSettings].
 *
 * Getter (không có hậu tố Flow) đọc giá trị hiện tại; màn lái xe gọi ở mỗi khung hình.
 */
class VehicleRepository {

    val vehicles: StateFlow<List<VehicleProfile>> = AppSettings.vehiclesFlow

    val activeVehicleId: StateFlow<String?> = AppSettings.activeVehicleIdFlow

    /** Xe đang chọn ở Trang chủ; null khi chưa có xe nào. */
    val activeVehicleFlow: Flow<VehicleProfile?> =
        combine(vehicles, activeVehicleId) { list, id -> list.firstOrNull { it.id == id } }
            .distinctUntilChanged()

    /**
     * Đang chọn cách đường chân trời nhưng xe đang chọn chưa hiệu chỉnh: khi lái tạm dùng
     * chiều cao trung bình theo loại xe.
     */
    val horizonNeedsCalibrationFlow: Flow<Boolean> =
        combine(AppSettings.distanceMethodFlow, activeVehicleFlow) { method, vehicle ->
            method == DistanceMethod.HORIZON && vehicle?.isCalibrated != true
        }.distinctUntilChanged()

    /** Giá trị hiện tại của [activeVehicleFlow]. */
    val activeVehicle: VehicleProfile?
        get() = AppSettings.activeVehicle

    /** Giá trị hiện tại của [horizonNeedsCalibrationFlow]. */
    val horizonNeedsCalibration: Boolean
        get() = AppSettings.horizonNeedsCalibration

    /** Vị trí camera đã hiệu chỉnh của xe đang chọn, không phụ thuộc cách tính đang chọn. */
    val cameraGeometry: CameraGeometry?
        get() = AppSettings.cameraGeometry

    /** Vị trí camera dùng khi lái: chỉ khi chọn cách đường chân trời; null = H trung bình. */
    val drivingGeometry: CameraGeometry?
        get() = AppSettings.drivingGeometry

    /** Tiêu cự hiệu chỉnh dùng khi lái: chỉ khi chọn cách đường chân trời. */
    val drivingCalibratedFocalPx: Double?
        get() = AppSettings.drivingCalibratedFocalPx

    /** Camera → mũi xe đang chọn (m); chưa có xe thì giá trị mặc định. */
    val bumperOffsetMeters: Double
        get() = AppSettings.bumperOffsetMeters

    /** Thêm xe mới và chọn luôn xe đó. */
    fun addVehicle(name: String, bumperOffsetMeters: Double): VehicleProfile =
        AppSettings.addVehicle(name, bumperOffsetMeters)

    fun updateVehicle(id: String, name: String, bumperOffsetMeters: Double) =
        AppSettings.updateVehicle(id, name, bumperOffsetMeters)

    /** Xoá xe; xoá đúng xe đang chọn thì chọn xe đầu tiên còn lại. */
    fun deleteVehicle(id: String) = AppSettings.deleteVehicle(id)

    /** Id không có trong danh sách thì bỏ qua. */
    fun selectVehicle(id: String) = AppSettings.selectVehicle(id)

    /** Lưu kết quả hiệu chỉnh cho xe đang chọn; chưa chọn xe thì bỏ qua. */
    fun saveCalibration(
        cameraHeightMeters: Double,
        referenceHeightMeters: Double?,
        geometry: CameraGeometry
    ) = AppSettings.saveCalibration(cameraHeightMeters, referenceHeightMeters, geometry)

    /** Xoá đường chân trời của xe đang chọn (giữ chiều cao đã nhập). */
    fun clearCalibration() = AppSettings.clearCalibration()
}
