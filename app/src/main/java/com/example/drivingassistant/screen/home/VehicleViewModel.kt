package com.example.drivingassistant.screen.home

import androidx.lifecycle.ViewModel
import com.example.drivingassistant.collision.DistanceMethod
import com.example.drivingassistant.data.local.AppSettings
import com.example.drivingassistant.data.local.VehicleProfile

/** Chữ người dùng nhập trong hộp thoại xe; hai chiều cao được để trống. */
data class VehicleForm(
    val name: String,
    val bumperText: String,
    val cameraHeightText: String = "",
    val referenceHeightText: String = ""
)

/** Mục "Xe của tôi": danh sách xe, xe đang chọn, thêm / sửa / xoá xe. */
class VehicleViewModel : ViewModel() {

    // Các giá trị dưới là Compose state, giao diện tự vẽ lại khi đổi
    val vehicles: List<VehicleProfile>
        get() = AppSettings.vehicles

    val activeVehicleId: String?
        get() = AppSettings.activeVehicleId

    // Chiều cao camera, xe mẫu và hiệu chỉnh chỉ cần khi tính khoảng cách theo từng vật
    val needsCalibration: Boolean
        get() = AppSettings.distanceMethod == DistanceMethod.OBJECT_HEIGHT

    fun select(id: String) {
        AppSettings.selectVehicle(id)
    }

    /**
     * Thêm xe (id = null) hoặc sửa xe, rồi chọn luôn xe đó.
     * Trả về câu báo lỗi, hoặc null khi đã lưu.
     */
    fun save(id: String?, form: VehicleForm): String? {
        val bumper = VehicleProfile.parseMeters(form.bumperText)
        val cameraHeight = VehicleProfile.parseOptionalMeters(form.cameraHeightText)
        val referenceHeight = VehicleProfile.parseOptionalMeters(form.referenceHeightText)

        val error = VehicleProfile.validate(
            name = form.name,
            bumperOffsetMeters = bumper,
            cameraHeightMeters = cameraHeight,
            referenceHeightMeters = referenceHeight
        )

        if (error != null || bumper == null) {
            return error
        }

        if (id == null) {
            AppSettings.addVehicle(form.name, bumper, cameraHeight, referenceHeight)
        } else {
            AppSettings.updateVehicle(id, form.name, bumper, cameraHeight, referenceHeight)
            AppSettings.selectVehicle(id)
        }

        return null
    }

    fun delete(id: String) {
        AppSettings.deleteVehicle(id)
    }
}
