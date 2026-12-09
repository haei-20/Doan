package com.example.drivingassistant.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.drivingassistant.DrivingAssistantApplication
import com.example.drivingassistant.data.model.GpsData
import com.example.drivingassistant.data.remote.toUserMessage
import com.example.drivingassistant.data.repository.AuthRepository
import com.example.drivingassistant.data.repository.SettingsRepository
import com.example.drivingassistant.data.repository.TripRepository
import com.example.drivingassistant.data.repository.VehicleRepository
import com.example.drivingassistant.service.LocationSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Trang chủ: lời chào, bắt đầu hành trình, hành trình gần đây.
 *
 * Màn gọi [onScreenShown] mỗi lần hiện ra và [onScreenHidden] khi rời đi, vì ViewModel sống
 * lâu hơn màn (trước đây trạng thái nằm trong composable nên tự mất khi rời màn).
 *
 * isTripRunning: hành trình đang chạy (mặc định hỏi [TripRepository.isTracking]); test thay
 * được vì dịch vụ theo dõi GPS cần Android.
 */
class HomeViewModel(
    private val locationSource: LocationSource,
    private val tripRepository: TripRepository,
    authRepository: AuthRepository,
    private val vehicleRepository: VehicleRepository,
    private val settingsRepository: SettingsRepository,
    private val isTripRunning: () -> Boolean = { tripRepository.isTracking }
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        HomeUiState(pendingTripCount = tripRepository.pendingTrips().size)
    )

    /** Tên người dùng và xe đang chọn lấy thẳng từ repository nên tự cập nhật khi đổi. */
    val uiState: StateFlow<HomeUiState> =
        combine(
            _uiState,
            authRepository.user,
            vehicleRepository.activeVehicleFlow
        ) { state, user, vehicle ->
            state.copy(
                userFirstName = firstNameOf(user?.fullName),
                activeVehicleName = vehicle?.name
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = _uiState.value.copy(
                userFirstName = firstNameOf(authRepository.currentUser?.fullName),
                activeVehicleName = vehicleRepository.activeVehicle?.name
            )
        )

    // Vị trí gần nhất, gửi làm điểm bắt đầu hành trình
    @Volatile
    private var gpsData = GpsData()

    private var recentJob: Job? = null
    private var startJob: Job? = null

    /** Gọi mỗi lần màn hiện ra: mở app, hoặc quay lại từ màn khác. */
    fun onScreenShown() {
        // Hành trình vẫn đang chạy (vd. mở lại app từ thông báo) -> quay lại màn lái xe
        if (isTripRunning()) {
            _uiState.update { it.copy(openDriving = true) }
        }

        loadRecentTrips()
    }

    /**
     * Rời màn: chưa bắt đầu xong thì thôi, không tự nhảy sang màn lái xe sau đó. Xoá trạng
     * thái của lần hiện này, lần sau mở lại từ đầu như trước.
     */
    fun onScreenHidden() {
        startJob?.cancel()
        recentJob?.cancel()

        gpsData = GpsData()

        _uiState.update {
            HomeUiState(pendingTripCount = tripRepository.pendingTrips().size)
        }
    }

    /** Màn đã mở màn lái xe. */
    fun onDrivingOpened() {
        _uiState.update { it.copy(openDriving = false) }
    }

    /** Màn gọi khi đã có quyền vị trí. */
    fun startLocation() {
        locationSource.start { gpsData = it }
    }

    fun stopLocation() {
        locationSource.stop()
    }

    fun onPermissionDenied() {
        _uiState.update { it.copy(errorMessage = PERMISSION_DENIED_MESSAGE) }
    }

    fun startTrip() {
        if (_uiState.value.isStartingTrip) {
            return
        }

        _uiState.update { it.copy(isStartingTrip = true, errorMessage = null) }

        startJob = viewModelScope.launch {
            try {
                tripRepository.startTrip(
                    // Hành trình ghi lại của xe đang chọn, để Lịch sử lọc theo xe
                    vehicle = vehicleRepository.activeVehicle,
                    // Điện thoại này: Lịch sử trên máy khác hiện "tên xe (tên máy)"
                    deviceId = settingsRepository.deviceId,
                    deviceName = settingsRepository.deviceName.value,
                    location = { gpsData }
                )

                _uiState.update { it.copy(openDriving = true) }

            } catch (e: CancellationException) {
                throw e

            } catch (e: Exception) {
                // Máy chủ trả lỗi (401 thì app tự về màn Đăng nhập). Mất mạng thì repository
                // vẫn bắt đầu hành trình lưu trong máy, không vào đây
                _uiState.update { it.copy(errorMessage = e.toUserMessage()) }

            } finally {
                _uiState.update { it.copy(isStartingTrip = false) }
            }
        }
    }

    /** Thử tải lại hành trình gần đây sau khi lỗi mạng. */
    fun retryRecentTrips() {
        loadRecentTrips()
    }

    // Lỗi mạng thì báo và cho thử lại, không ẩn đi
    private fun loadRecentTrips() {
        recentJob?.cancel()

        _uiState.update {
            it.copy(
                recentTripsFailed = false,
                pendingTripCount = tripRepository.pendingTrips().size
            )
        }

        recentJob = viewModelScope.launch {
            try {
                val trips = tripRepository.getTrips().take(RECENT_TRIPS)

                _uiState.update {
                    it.copy(
                        recentTrips = trips,
                        pendingTripCount = tripRepository.pendingTrips().size
                    )
                }

            } catch (e: CancellationException) {
                throw e

            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        recentTripsFailed = true,
                        pendingTripCount = tripRepository.pendingTrips().size
                    )
                }
            }
        }
    }

    override fun onCleared() {
        locationSource.stop()
    }

    companion object {

        const val PERMISSION_DENIED_MESSAGE =
            "Ứng dụng cần quyền Camera và Vị trí để nhận diện biển báo và đo tốc độ."

        private const val RECENT_TRIPS = 3

        private fun firstNameOf(fullName: String?): String? =
            fullName?.trim()?.split(" ")?.lastOrNull()

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as DrivingAssistantApplication
                val container = app.container

                HomeViewModel(
                    locationSource = container.createLocationSource(),
                    tripRepository = container.tripRepository,
                    authRepository = container.authRepository,
                    vehicleRepository = container.vehicleRepository,
                    settingsRepository = container.settingsRepository
                )
            }
        }
    }
}
