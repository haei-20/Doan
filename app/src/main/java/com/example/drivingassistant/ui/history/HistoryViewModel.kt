package com.example.drivingassistant.ui.history

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.drivingassistant.DrivingAssistantApplication
import com.example.drivingassistant.data.repository.SettingsRepository
import com.example.drivingassistant.data.repository.TripRepository
import com.example.drivingassistant.data.repository.VehicleRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Màn Lịch sử hành trình: tải hết hành trình 1 lần rồi lọc theo xe ngay trên máy; thống kê
 * cảnh báo do máy chủ tính nên tải lại mỗi khi đổi xe.
 *
 * Xe đang chọn lưu thêm vào [savedStateHandle] để còn nguyên khi mở chi tiết hành trình rồi
 * quay lại, hoặc khi hệ thống dừng app (trước đây là `rememberSaveable`).
 */
class HistoryViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val tripRepository: TripRepository,
    vehicleRepository: VehicleRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        HistoryUiState(
            selectedVehicleId = savedStateHandle[KEY_VEHICLE_ID],
            savedVehicles = vehicleRepository.vehicles.value,
            deviceId = settingsRepository.deviceId
        )
    )
    val uiState: StateFlow<HistoryUiState> = _uiState.asStateFlow()

    private var tripsJob: Job? = null
    private var statsJob: Job? = null

    init {
        // Thêm / xoá / đổi tên xe thì ô chọn xe và tên xe trong danh sách đổi theo
        viewModelScope.launch {
            vehicleRepository.vehicles.collect { vehicles ->
                _uiState.update { it.copy(savedVehicles = vehicles) }
                clearMissingVehicle()
            }
        }

        reload()
    }

    /** Tải lại danh sách và thống kê (nút Tải lại, Thử lại). */
    fun reload() {
        loadTrips()
        loadStats()
    }

    /** null = tất cả xe. Danh sách lọc ngay trên máy; thống kê phải tải lại. */
    fun selectVehicle(id: String?) {
        if (id == _uiState.value.selectedVehicleId) {
            return
        }

        savedStateHandle[KEY_VEHICLE_ID] = id
        _uiState.update { it.copy(selectedVehicleId = id) }

        loadStats()
    }

    private fun loadTrips() {
        tripsJob?.cancel()

        tripsJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            try {
                // Tải hết hành trình 1 lần, lọc theo xe ngay trên máy
                val trips = tripRepository.getTrips()

                _uiState.update { it.copy(trips = trips, isLoading = false) }

            } catch (e: CancellationException) {
                throw e

            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = LOAD_ERROR_MESSAGE)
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
                    tripRepository.getWarningStats(_uiState.value.selectedVehicleId)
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

        if (!state.isLoading && state.options.none { it.id == selectedId }) {
            selectVehicle(null)
        }
    }

    companion object {
        const val LOAD_ERROR_MESSAGE = "Không tải được lịch sử.\nVui lòng kiểm tra kết nối mạng."

        private const val KEY_VEHICLE_ID = "vehicle_id"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as DrivingAssistantApplication
                HistoryViewModel(
                    createSavedStateHandle(),
                    app.container.tripRepository,
                    app.container.vehicleRepository,
                    app.container.settingsRepository
                )
            }
        }
    }
}
