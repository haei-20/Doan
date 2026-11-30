package com.example.drivingassistant.screen.history

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.drivingassistant.data.local.AppSettings
import com.example.drivingassistant.data.local.VehicleProfile
import com.example.drivingassistant.data.repository.Repositories
import com.example.drivingassistant.data.repository.TripRepository
import com.example.drivingassistant.network.TripResponse
import com.example.drivingassistant.network.WarningStatsResponse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HistoryUiState(
    val trips: List<TripResponse> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    // Thống kê cảnh báo của xe đang chọn; null khi tải lỗi
    val stats: WarningStatsResponse? = null,
    val isStatsLoading: Boolean = true,
    // null = tất cả xe
    val selectedVehicleId: String? = null
)

class HistoryViewModel(
    // Giữ xe đang chọn khi hệ thống dừng app
    private val savedState: SavedStateHandle,
    private val repository: TripRepository = Repositories.trips
) : ViewModel() {

    private val _uiState =
        MutableStateFlow(HistoryUiState(selectedVehicleId = savedState[KEY_VEHICLE_ID]))

    val uiState: StateFlow<HistoryUiState> = _uiState.asStateFlow()

    // Compose state, giao diện tự vẽ lại khi đổi
    val savedVehicles: List<VehicleProfile>
        get() = AppSettings.vehicles

    private var tripsJob: Job? = null
    private var statsJob: Job? = null

    init {
        reload()
    }

    fun reload() {
        loadTrips()
        loadStats()
    }

    fun selectVehicle(id: String?) {
        if (id == _uiState.value.selectedVehicleId) {
            return
        }

        savedState[KEY_VEHICLE_ID] = id
        _uiState.update { it.copy(selectedVehicleId = id) }

        // Danh sách lọc ngay trên máy; thống kê do máy chủ tính nên phải tải lại
        loadStats()
    }

    private fun loadTrips() {
        tripsJob?.cancel()

        tripsJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            try {
                // Tải hết hành trình 1 lần, lọc theo xe ngay trên máy
                val trips = repository.getTrips()

                _uiState.update { it.copy(trips = trips, isLoading = false) }

            } catch (e: CancellationException) {
                throw e

            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Không tải được lịch sử.\nVui lòng kiểm tra kết nối mạng."
                    )
                }
            }

            clearMissingVehicle()
        }
    }

    /** Lỗi thống kê chỉ làm trống thẻ thống kê, không làm hỏng danh sách. */
    private fun loadStats() {
        statsJob?.cancel()

        statsJob = viewModelScope.launch {
            _uiState.update { it.copy(isStatsLoading = true) }

            val stats =
                try {
                    repository.getWarningStats(_uiState.value.selectedVehicleId)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }

            _uiState.update { it.copy(stats = stats, isStatsLoading = false) }
        }
    }

    /** Xe đang chọn không còn (đã xoá và hết hành trình) -> về "Tất cả xe". */
    private fun clearMissingVehicle() {
        val state = _uiState.value
        val selectedId = state.selectedVehicleId ?: return

        if (vehicleOptions(savedVehicles, state.trips).none { it.id == selectedId }) {
            selectVehicle(null)
        }
    }

    private companion object {
        const val KEY_VEHICLE_ID = "vehicle_id"
    }
}
