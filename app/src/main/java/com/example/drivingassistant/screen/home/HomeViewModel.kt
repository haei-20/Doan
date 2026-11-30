package com.example.drivingassistant.screen.home

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.drivingassistant.data.local.AppSettings
import com.example.drivingassistant.data.repository.AuthRepository
import com.example.drivingassistant.data.repository.Repositories
import com.example.drivingassistant.data.repository.TripRepository
import com.example.drivingassistant.model.GpsData
import com.example.drivingassistant.network.TripResponse
import com.example.drivingassistant.network.toUserMessage
import com.example.drivingassistant.service.LocationSource
import com.example.drivingassistant.service.LocationTracker
import com.example.drivingassistant.service.TripTracking
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val isStartingTrip: Boolean = false,
    val errorMessage: String? = null,
    // Hành trình gần đây; null khi đang tải hoặc lỗi mạng, khi đó ẩn mục này
    val recentTrips: List<TripResponse>? = null,
    // true: cần mở màn lái xe; mở xong thì gọi onDrivingOpened()
    val openDriving: Boolean = false
)

class HomeViewModel(
    private val location: LocationSource,
    private val trips: TripRepository = Repositories.trips,
    private val auth: AuthRepository = Repositories.auth,
    private val isTripRunning: () -> Boolean = { TripTracking.isRunning }
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    // Hai giá trị dưới là Compose state, giao diện tự vẽ lại khi đổi
    val userFullName: String?
        get() = auth.user?.fullName

    val activeVehicleName: String?
        get() = AppSettings.activeVehicle?.name

    // Lấy vị trí sẵn để gửi điểm bắt đầu hành trình
    private var gpsData = GpsData()

    private var recentJob: Job? = null
    private var startJob: Job? = null

    /** Gọi mỗi lần màn hình hiện ra: mở app, hoặc quay lại từ màn khác. */
    fun onScreenShown() {
        // Hành trình vẫn đang chạy (vd. mở lại app từ thông báo) -> quay lại màn lái xe
        _uiState.update {
            it.copy(
                errorMessage = null,
                openDriving = it.openDriving || isTripRunning()
            )
        }

        loadRecentTrips()
    }

    /** Rời màn khi chưa bắt đầu xong thì thôi, không tự nhảy sang màn lái xe sau đó. */
    fun onScreenHidden() {
        startJob?.cancel()
    }

    fun onDrivingOpened() {
        _uiState.update { it.copy(openDriving = false) }
    }

    fun startLocation() {
        location.start { gpsData = it }
    }

    fun stopLocation() {
        location.stop()
    }

    fun onPermissionDenied() {
        _uiState.update {
            it.copy(
                errorMessage =
                    "Ứng dụng cần quyền Camera và Vị trí để nhận diện biển báo và đo tốc độ."
            )
        }
    }

    fun startTrip() {
        if (_uiState.value.isStartingTrip) {
            return
        }

        startJob = viewModelScope.launch {
            _uiState.update { it.copy(isStartingTrip = true, errorMessage = null) }

            try {
                trips.startTrip(
                    // Hành trình ghi lại của xe đang chọn, để Lịch sử lọc theo xe
                    vehicle = AppSettings.activeVehicle,
                    location = { gpsData }
                )

                _uiState.update { it.copy(openDriving = true) }

            } catch (e: CancellationException) {
                throw e

            } catch (e: Exception) {
                // Máy chủ trả lỗi (401 thì app tự về màn Đăng nhập)
                _uiState.update { it.copy(errorMessage = e.toUserMessage()) }

            } finally {
                _uiState.update { it.copy(isStartingTrip = false) }
            }
        }
    }

    private fun loadRecentTrips() {
        recentJob?.cancel()

        recentJob = viewModelScope.launch {
            val recent =
                try {
                    trips.getTrips().take(RECENT_TRIPS)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }

            _uiState.update { it.copy(recentTrips = recent) }
        }
    }

    companion object {

        private const val RECENT_TRIPS = 3

        /** Bản dùng thật: GPS của điện thoại. */
        fun create(context: Context) =
            HomeViewModel(location = LocationTracker(context.applicationContext))
    }
}
