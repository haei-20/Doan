package com.example.drivingassistant.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.drivingassistant.DrivingAssistantApplication
import com.example.drivingassistant.data.local.DistanceMethod
import com.example.drivingassistant.data.local.ThemeMode
import com.example.drivingassistant.data.repository.SettingsRepository
import com.example.drivingassistant.data.repository.VehicleRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/**
 * Màn Cài đặt: giao diện, giọng đọc, khung nhận diện, cách tính khoảng cách. Thẻ Tài khoản dùng [AccountViewModel] riêng.
 */
class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val vehicleRepository: VehicleRepository
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> =
        combine(
            settingsRepository.themeMode,
            settingsRepository.voiceAlerts,
            settingsRepository.showDetections,
            settingsRepository.distanceMethod,
            vehicleRepository.activeVehicleFlow
        ) { themeMode, voiceAlerts, showDetections, distanceMethod, vehicle ->
            SettingsUiState(
                themeMode = themeMode,
                voiceAlerts = voiceAlerts,
                showDetections = showDetections,
                distanceMethod = distanceMethod,
                activeVehicle = vehicle
            )
        }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = currentState()
            )

    fun updateThemeMode(value: ThemeMode) {
        settingsRepository.updateThemeMode(value)
    }

    fun updateVoiceAlerts(value: Boolean) {
        settingsRepository.updateVoiceAlerts(value)
    }

    fun updateShowDetections(value: Boolean) {
        settingsRepository.updateShowDetections(value)
    }

    fun updateDistanceMethod(value: DistanceMethod) {
        settingsRepository.updateDistanceMethod(value)
    }

    private fun currentState() =
        SettingsUiState(
            themeMode = settingsRepository.themeMode.value,
            voiceAlerts = settingsRepository.voiceAlerts.value,
            showDetections = settingsRepository.showDetections.value,
            distanceMethod = settingsRepository.distanceMethod.value,
            activeVehicle = vehicleRepository.activeVehicle
        )

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as DrivingAssistantApplication
                SettingsViewModel(
                    app.container.settingsRepository,
                    app.container.vehicleRepository
                )
            }
        }
    }
}
