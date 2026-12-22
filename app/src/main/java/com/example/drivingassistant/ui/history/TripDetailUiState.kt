package com.example.drivingassistant.ui.history

import com.example.drivingassistant.data.local.VehicleProfile
import com.example.drivingassistant.data.remote.TripDetailResponse
import com.example.drivingassistant.data.remote.WarningResponse

/** Trạng thái màn Chi tiết hành trình. */
data class TripDetailUiState(
    val trip: TripDetailResponse? = null,
    /** Cảnh báo của hành trình, mới nhất trước. */
    val warnings: List<WarningResponse> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    /** Xe đang lưu trong máy, để hiện tên mới nếu xe đã đổi tên. */
    val savedVehicles: List<VehicleProfile> = emptyList()
) {

    /** Hành trình của xe nào (tên hiện tại); null khi chưa tải. */
    val vehicleName: String?
        get() = trip?.let {
            tripVehicleName(
                vehicleId = it.vehicleId,
                vehicleName = it.vehicleName,
                saved = savedVehicles
            )
        }
}
