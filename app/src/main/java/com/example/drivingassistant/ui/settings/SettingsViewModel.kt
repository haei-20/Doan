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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/**
 * Màn Cài đặt: giao diện, giọng đọc, khung nhận diện, cách tính khoảng cách và tên điện thoại
 * (thẻ "Điện thoại này"). Thẻ Tài khoản dùng [AccountViewModel] riêng.
 */
class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val vehicleRepository: VehicleRepository
) : ViewModel() {

    private val _deviceNameDraft = MutableStateFlow<String?>(null)

    /**
     * Tên đang gõ trong hộp thoại đổi tên điện thoại; null = hộp thoại đóng. Tách khỏi [uiState]
     * để ô nhập nhận giá trị ngay, không phải đi qua combine.
     */
    val deviceNameDraft: StateFlow<String?> = _deviceNameDraft.asStateFlow()

    val uiState: StateFlow<SettingsUiState> =
        combine(
            settingsRepository.themeMode,
            settingsRepository.voiceAlerts,
            settingsRepository.showDetections,
            settingsRepository.distanceMethod,
            settingsRepository.deviceName
        ) { themeMode, voiceAlerts, showDetections, distanceMethod, deviceName ->
            SettingsUiState(
                themeMode = themeMode,
                voiceAlerts = voiceAlerts,
                showDetections = showDetections,
                distanceMethod = distanceMethod,
                deviceName = deviceName,
                defaultDeviceName = settingsRepository.defaultDeviceName
            )
        }
            .combine(vehicleRepository.activeVehicleFlow) { state, vehicle ->
                state.copy(activeVehicle = vehicle)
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

    /** Mở hộp thoại đổi tên, ô nhập bắt đầu bằng tên đang dùng. */
    fun openDeviceNameDialog() {
        _deviceNameDraft.value = settingsRepository.deviceName.value
    }

    /** Cắt còn [MAX_DEVICE_NAME_LENGTH] ký tự; hộp thoại đang đóng thì bỏ qua. */
    fun onDeviceNameChange(value: String) {
        _deviceNameDraft.update { draft ->
            draft?.let { value.take(MAX_DEVICE_NAME_LENGTH) }
        }
    }

    fun useDefaultDeviceName() {
        _deviceNameDraft.update { draft ->
            draft?.let { settingsRepository.defaultDeviceName }
        }
    }

    /** Lưu tên rồi đóng hộp thoại. Để trống = quay về tên mặc định. */
    fun saveDeviceName() {
        val name = _deviceNameDraft.value ?: return

        settingsRepository.updateDeviceName(name)
        _deviceNameDraft.value = null
    }

    fun dismissDeviceNameDialog() {
        _deviceNameDraft.value = null
    }

    private fun currentState() =
        SettingsUiState(
            themeMode = settingsRepository.themeMode.value,
            voiceAlerts = settingsRepository.voiceAlerts.value,
            showDetections = settingsRepository.showDetections.value,
            distanceMethod = settingsRepository.distanceMethod.value,
            activeVehicle = vehicleRepository.activeVehicle,
            deviceName = settingsRepository.deviceName.value,
            defaultDeviceName = settingsRepository.defaultDeviceName
        )

    companion object {
        /** Giới hạn độ dài tên điện thoại (cột device_name trên máy chủ). */
        const val MAX_DEVICE_NAME_LENGTH = SettingsRepository.MAX_DEVICE_NAME_LENGTH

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
