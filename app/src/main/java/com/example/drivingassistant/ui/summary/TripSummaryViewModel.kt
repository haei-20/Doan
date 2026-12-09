package com.example.drivingassistant.ui.summary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.drivingassistant.DrivingAssistantApplication
import com.example.drivingassistant.data.repository.TripRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Màn Hoàn thành hành trình. Đọc 1 lần lúc mở màn (trước đây là `remember { }`), không
 * tự cập nhật khi hành trình chờ được gửi lên sau đó.
 */
class TripSummaryViewModel(
    tripRepository: TripRepository
) : ViewModel() {

    val uiState: StateFlow<TripSummaryUiState> =
        MutableStateFlow(
            TripSummaryUiState(
                summary = tripRepository.lastSummary,
                waitingToSync = tripRepository.pendingTrips().isNotEmpty()
            )
        ).asStateFlow()

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as DrivingAssistantApplication
                TripSummaryViewModel(app.container.tripRepository)
            }
        }
    }
}
