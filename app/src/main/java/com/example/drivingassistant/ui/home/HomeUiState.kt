package com.example.drivingassistant.ui.home

import com.example.drivingassistant.data.remote.TripResponse

/** Trạng thái Trang chủ. */
data class HomeUiState(
    /** Tên gọi trong lời chào (từ cuối của họ tên); null khi chưa có tên. */
    val userFirstName: String? = null,
    /** Tên xe đang chọn; null khi chưa có xe. */
    val activeVehicleName: String? = null,
    val isStartingTrip: Boolean = false,
    val errorMessage: String? = null,
    /** Hành trình gần đây (tối đa 3); null khi đang tải lần đầu. */
    val recentTrips: List<TripResponse>? = null,
    /** Tải hành trình gần đây lỗi; màn báo và cho thử lại. */
    val recentTripsFailed: Boolean = false,
    /** Số hành trình đã kết thúc trên máy nhưng chưa gửi được lên máy chủ. */
    val pendingTripCount: Int = 0,
    /** Cần mở màn lái xe; mở xong thì gọi [HomeViewModel.onDrivingOpened]. */
    val openDriving: Boolean = false
)
