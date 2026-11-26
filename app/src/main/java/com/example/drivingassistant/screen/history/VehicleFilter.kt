package com.example.drivingassistant.screen.history

import com.example.drivingassistant.data.local.VehicleProfile
import com.example.drivingassistant.network.TripResponse

/** Tên hiện cho hành trình cũ, tạo trước khi có hồ sơ xe. */
const val NO_VEHICLE_LABEL = "Chưa gán xe"

private const val DELETED_VEHICLE_LABEL = "Xe đã xoá"

/**
 * 1 lựa chọn trong ô "Xe" ở Lịch sử. deleted = xe không còn trong máy nhưng vẫn có
 * hành trình, chọn được để xem lại số liệu cũ.
 */
data class VehicleOption(
    val id: String,
    val name: String,
    val deleted: Boolean
)

/**
 * Các xe chọn được để lọc: xe đang lưu trong máy (giữ thứ tự ở Trang chủ), rồi tới xe đã
 * xoá còn hành trình (lấy tên lúc ghi hành trình gần nhất). Hành trình chưa gán xe chỉ
 * hiện ở "Tất cả xe".
 */
fun vehicleOptions(
    saved: List<VehicleProfile>,
    trips: List<TripResponse>
): List<VehicleOption> {
    val savedIds = saved.map { it.id }.toSet()

    val deleted =
        trips
            .filter { it.vehicleId != null && it.vehicleId !in savedIds }
            .sortedByDescending { it.startedAt }
            .distinctBy { it.vehicleId }
            .map { trip ->
                VehicleOption(
                    id = trip.vehicleId!!,
                    name = trip.vehicleName ?: DELETED_VEHICLE_LABEL,
                    deleted = true
                )
            }

    return saved.map { VehicleOption(it.id, it.name, deleted = false) } + deleted
}

/** null = tất cả xe. */
fun filterTripsByVehicle(
    trips: List<TripResponse>,
    vehicleId: String?
): List<TripResponse> =
    if (vehicleId == null) trips else trips.filter { it.vehicleId == vehicleId }

/**
 * Tên xe của 1 hành trình: tên hiện tại nếu xe còn trong máy (đổi tên thì hiện tên mới),
 * không thì tên lúc ghi hành trình.
 */
fun tripVehicleName(
    vehicleId: String?,
    vehicleName: String?,
    saved: List<VehicleProfile>
): String {
    if (vehicleId == null) {
        return NO_VEHICLE_LABEL
    }

    saved.firstOrNull { it.id == vehicleId }?.let { return it.name }

    return deletedVehicleLabel(vehicleName)
}

fun VehicleOption.label(): String =
    if (deleted) deletedVehicleLabel(name) else name

private fun deletedVehicleLabel(name: String?): String =
    if (name == null || name == DELETED_VEHICLE_LABEL) DELETED_VEHICLE_LABEL else "$name (đã xoá)"
