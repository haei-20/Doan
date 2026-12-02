package com.example.drivingassistant.screen.history

import com.example.drivingassistant.data.local.VehicleProfile
import com.example.drivingassistant.network.TripResponse

/** Tên hiện cho hành trình cũ, tạo trước khi có hồ sơ xe. */
const val NO_VEHICLE_LABEL = "Chưa gán xe"

// Hành trình có mã xe nhưng không có tên xe (hiếm)
private const val UNNAMED_VEHICLE = "Xe"

private const val DELETED_NOTE = "đã xoá"

private const val OTHER_DEVICE_NOTE = "máy khác"

/**
 * 1 lựa chọn trong ô "Xe" ở Lịch sử.
 * note: ghi chú sau tên cho xe không có trong máy này: tên điện thoại khác (xe tạo trên máy
 * khác cùng tài khoản) hoặc "đã xoá" (xe từng có trên máy này); null = xe của máy này,
 * hoặc hành trình cũ không rõ máy.
 */
data class VehicleOption(
    val id: String,
    val name: String,
    val note: String? = null
)

/**
 * Các xe chọn được để lọc: xe đang lưu trong máy (giữ thứ tự ở Trang chủ), rồi tới các xe
 * khác còn hành trình (xe của máy khác, xe đã xoá), lấy tên xe và tên máy ở hành trình gần
 * nhất. Hành trình chưa gán xe chỉ hiện ở "Tất cả xe".
 *
 * thisDeviceId: mã điện thoại đang dùng ([com.example.drivingassistant.data.local.AppSettings.deviceId]).
 */
fun vehicleOptions(
    saved: List<VehicleProfile>,
    trips: List<TripResponse>,
    thisDeviceId: String?
): List<VehicleOption> {
    val savedIds = saved.map { it.id }.toSet()

    val others =
        trips
            .filter { it.vehicleId != null && it.vehicleId !in savedIds }
            .sortedByDescending { it.startedAt }
            .distinctBy { it.vehicleId }
            .map { trip ->
                VehicleOption(
                    id = trip.vehicleId!!,
                    name = trip.vehicleName ?: UNNAMED_VEHICLE,
                    note = vehicleNote(trip.deviceId, trip.deviceName, thisDeviceId)
                )
            }

    return saved.map { VehicleOption(it.id, it.name) } + others
}

/** null = tất cả xe. */
fun filterTripsByVehicle(
    trips: List<TripResponse>,
    vehicleId: String?
): List<TripResponse> =
    if (vehicleId == null) trips else trips.filter { it.vehicleId == vehicleId }

/**
 * Tên xe của 1 hành trình: tên hiện tại nếu xe còn trong máy (đổi tên thì hiện tên mới),
 * không thì tên lúc ghi hành trình kèm tên máy đã ghi, hoặc "(đã xoá)" nếu ghi từ máy này.
 */
fun tripVehicleName(
    vehicleId: String?,
    vehicleName: String?,
    deviceId: String?,
    deviceName: String?,
    saved: List<VehicleProfile>,
    thisDeviceId: String?
): String {
    if (vehicleId == null) {
        return NO_VEHICLE_LABEL
    }

    saved.firstOrNull { it.id == vehicleId }?.let { return it.name }

    return VehicleOption(
        id = vehicleId,
        name = vehicleName ?: UNNAMED_VEHICLE,
        note = vehicleNote(deviceId, deviceName, thisDeviceId)
    ).label()
}

fun VehicleOption.label(): String =
    if (note == null) name else "$name ($note)"

/**
 * Ghi chú cho xe không có trong máy này. Hành trình cũ không rõ máy (deviceId = null) thì
 * không ghi gì, vì không biết là xe đã xoá hay xe của máy khác.
 */
private fun vehicleNote(
    deviceId: String?,
    deviceName: String?,
    thisDeviceId: String?
): String? =
    when {
        deviceId == null -> null
        deviceId == thisDeviceId -> DELETED_NOTE
        else -> deviceName?.takeIf { it.isNotBlank() } ?: OTHER_DEVICE_NOTE
    }
