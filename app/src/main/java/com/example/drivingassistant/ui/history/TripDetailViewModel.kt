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
 * Màn Chi tiết hành trình. Mã hành trình là tham số điều hướng `trip_detail/{tripId}`, đọc
 * từ [savedStateHandle] (Navigation đưa tham số của route vào đó) ở khoá [KEY_TRIP_ID].
 */
class TripDetailViewModel(
    savedStateHandle: SavedStateHandle,
    private val tripRepository: TripRepository,
    vehicleRepository: VehicleRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {

    private val tripId: Long =
        checkNotNull(savedStateHandle.get<Long>(KEY_TRIP_ID)) {
            "Thiếu tham số điều hướng $KEY_TRIP_ID"
        }

    private val _uiState = MutableStateFlow(
        TripDetailUiState(
            savedVehicles = vehicleRepository.vehicles.value,
            deviceId = settingsRepository.deviceId
        )
    )
    val uiState: StateFlow<TripDetailUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        // Đổi tên xe thì tên xe trong phần Tổng quan đổi theo
        viewModelScope.launch {
            vehicleRepository.vehicles.collect { vehicles ->
                _uiState.update { it.copy(savedVehicles = vehicles) }
            }
        }

        reload()
    }

    /** Tải hành trình rồi tới danh sách cảnh báo (nút Thử lại). */
    fun reload() {
        loadJob?.cancel()

        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            try {
                val trip = tripRepository.getTripDetail(tripId)
                _uiState.update { it.copy(trip = trip) }

                val warnings = tripRepository.getTripWarnings(tripId)
                _uiState.update { it.copy(warnings = warnings, isLoading = false) }

            } catch (e: CancellationException) {
                throw e

            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = LOAD_ERROR_MESSAGE)
                }
            }
        }
    }

    companion object {
        /** Trùng tên tham số trong route `trip_detail/{tripId}` của điều hướng. */
        const val KEY_TRIP_ID = "tripId"

        const val LOAD_ERROR_MESSAGE =
            "Không tải được chi tiết hành trình.\nVui lòng kiểm tra kết nối mạng."

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as DrivingAssistantApplication
                TripDetailViewModel(
                    createSavedStateHandle(),
                    app.container.tripRepository,
                    app.container.vehicleRepository,
                    app.container.settingsRepository
                )
            }
        }
    }
}
