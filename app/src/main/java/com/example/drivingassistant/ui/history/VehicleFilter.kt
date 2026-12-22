package com.example.drivingassistant.ui.history

import com.example.drivingassistant.data.local.VehicleProfile
import com.example.drivingassistant.data.remote.TripResponse

/** 1 lựa chọn trong ô "Xe" ở Lịch sử. */
data class VehicleOption(
    val id: String,
    val name: String
)

/**
 * Các xe chọn được để lọc: xe của tài khoản (giữ thứ tự ở Trang chủ), rồi tới xe có hành
 * trình nhưng máy này chưa đồng bộ về (vừa thêm ở điện thoại khác).
 */
fun vehicleOptions(
    saved: List<VehicleProfile>,
    trips: List<TripResponse>
): List<VehicleOption> =
    (saved.map { VehicleOption(it.id, it.name) } +
            trips.map { VehicleOption(it.vehicleId, it.vehicleName) })
        .distinctBy { it.id }

/** null = tất cả xe. */
fun filterTripsByVehicle(
    trips: List<TripResponse>,
    vehicleId: String?
): List<TripResponse> =
    if (vehicleId == null) trips else trips.filter { it.vehicleId == vehicleId }

/** Tên xe của 1 hành trình; vừa đổi tên trên máy này mà máy chủ chưa nhận thì hiện tên mới. */
fun tripVehicleName(
    vehicleId: String,
    vehicleName: String,
    saved: List<VehicleProfile>
): String =
    saved.firstOrNull { it.id == vehicleId }?.name ?: vehicleName
