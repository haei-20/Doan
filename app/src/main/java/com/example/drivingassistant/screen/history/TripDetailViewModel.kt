package com.example.drivingassistant.screen.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.drivingassistant.data.local.AppSettings
import com.example.drivingassistant.data.local.VehicleProfile
import com.example.drivingassistant.data.repository.Repositories
import com.example.drivingassistant.data.repository.TripRepository
import com.example.drivingassistant.network.TripDetailResponse
import com.example.drivingassistant.network.WarningResponse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TripDetailUiState(
    val trip: TripDetailResponse? = null,
    val warnings: List<WarningResponse> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null
)

class TripDetailViewModel(
    private val tripId: Long,
    private val repository: TripRepository = Repositories.trips
) : ViewModel() {

    private val _uiState = MutableStateFlow(TripDetailUiState())
    val uiState: StateFlow<TripDetailUiState> = _uiState.asStateFlow()

    // Compose state, giao diện tự vẽ lại khi đổi
    val savedVehicles: List<VehicleProfile>
        get() = AppSettings.vehicles

    private var loadJob: Job? = null

    init {
        reload()
    }

    fun reload() {
        loadJob?.cancel()

        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            try {
                val trip = repository.getTripDetail(tripId)
                _uiState.update { it.copy(trip = trip) }

                val warnings = repository.getTripWarnings(tripId)
                _uiState.update { it.copy(warnings = warnings, isLoading = false) }

            } catch (e: CancellationException) {
                throw e

            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage =
                            "Không tải được chi tiết hành trình.\nVui lòng kiểm tra kết nối mạng."
                    )
                }
            }
        }
    }
}
