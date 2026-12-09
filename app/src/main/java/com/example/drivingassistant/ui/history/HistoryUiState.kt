package com.example.drivingassistant.ui.history

import com.example.drivingassistant.data.local.VehicleProfile
import com.example.drivingassistant.data.remote.TripResponse
import com.example.drivingassistant.data.remote.WarningStatsResponse
import com.example.drivingassistant.utils.parseDateTime
import java.time.LocalDate

/** Trạng thái màn Lịch sử hành trình. */
data class HistoryUiState(
    /** Tất cả hành trình (mọi xe), mới nhất trước; lọc theo xe ngay trên máy. */
    val trips: List<TripResponse> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    /** Thống kê cảnh báo của xe đang chọn; null khi tải lỗi. */
    val stats: WarningStatsResponse? = null,
    val isStatsLoading: Boolean = true,
    /** null = tất cả xe. */
    val selectedVehicleId: String? = null,
    /** Xe đang lưu trong máy (giữ thứ tự ở Trang chủ). */
    val savedVehicles: List<VehicleProfile> = emptyList(),
    /** Mã điện thoại đang dùng, để ghi "đã xoá" / tên máy khác sau tên xe. */
    val deviceId: String? = null
) {

    /** Các xe chọn được trong ô "Xe"; rỗng thì không hiện ô chọn. */
    val options: List<VehicleOption>
        get() = vehicleOptions(savedVehicles, trips, deviceId)

    /** Hành trình của xe đang chọn. */
    val visibleTrips: List<TripResponse>
        get() = filterTripsByVehicle(trips, selectedVehicleId)

    /** Nhóm theo ngày bắt đầu, giữ thứ tự mới nhất trước; null = không rõ ngày. */
    val tripsByDay: Map<LocalDate?, List<TripResponse>>
        get() = visibleTrips.groupBy { trip -> parseDateTime(trip.startedAt)?.toLocalDate() }

    /** Xem tất cả xe thì ghi thêm tên xe để phân biệt; đang lọc 1 xe thì null. */
    fun vehicleNote(trip: TripResponse): String? =
        if (selectedVehicleId == null) {
            tripVehicleName(
                vehicleId = trip.vehicleId,
                vehicleName = trip.vehicleName,
                deviceId = trip.deviceId,
                deviceName = trip.deviceName,
                saved = savedVehicles,
                thisDeviceId = deviceId
            )
        } else {
            null
        }
}
