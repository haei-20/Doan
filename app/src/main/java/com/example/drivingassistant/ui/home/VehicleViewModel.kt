package com.example.drivingassistant.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.drivingassistant.DrivingAssistantApplication
import com.example.drivingassistant.data.local.DistanceMethod
import com.example.drivingassistant.data.local.VehicleProfile
import com.example.drivingassistant.data.repository.SettingsRepository
import com.example.drivingassistant.data.repository.VehicleRepository
import com.example.drivingassistant.data.remote.toUserMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Mục "Xe của tôi" ở Trang chủ: chọn xe sẽ lái, thêm/sửa/xoá xe.
 * Danh sách xe và cách tính khoảng cách lấy thẳng từ repository nên tự cập nhật khi đổi.
 */
class VehicleViewModel(
    private val vehicleRepository: VehicleRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {

    private val editor = MutableStateFlow<VehicleEditorState?>(null)

    val uiState: StateFlow<VehicleUiState> =
        combine(
            vehicleRepository.vehicles,
            vehicleRepository.activeVehicleId,
            settingsRepository.distanceMethod,
            editor
        ) { vehicles, activeId, method, editing ->
            VehicleUiState(
                vehicles = vehicles,
                activeVehicleId = activeId,
                showCalibration = method == DistanceMethod.HORIZON,
                editor = editing
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = VehicleUiState(
                vehicles = vehicleRepository.vehicles.value,
                activeVehicleId = vehicleRepository.activeVehicleId.value,
                showCalibration = settingsRepository.distanceMethod.value == DistanceMethod.HORIZON,
                editor = null
            )
        )

    fun selectVehicle(id: String) {
        vehicleRepository.selectVehicle(id)
    }

    /** Mở hộp thoại thêm xe. */
    fun openNewVehicle() {
        editor.value = newEditor(vehicle = null)
    }

    /** Mở hộp thoại sửa xe [id]; không còn xe đó thì mở hộp thoại thêm xe như trước. */
    fun openEditVehicle(id: String) {
        editor.value = newEditor(vehicle = vehicleRepository.vehicles.value.firstOrNull { it.id == id })
    }

    fun closeEditor() {
        editor.value = null
    }

    fun onNameChange(value: String) {
        editor.update { it?.copy(name = value, error = null) }
    }

    fun onBumperTextChange(value: String) {
        editor.update { it?.copy(bumperText = value, error = null) }
    }

    /** Bấm Lưu: hợp lệ thì lưu, chọn luôn xe đó và đóng hộp thoại; không thì báo lỗi. */
    fun save() {
        val state = editor.value ?: return
        val bumper = VehicleProfile.parseMeters(state.bumperText)

        val error = VehicleProfile.validate(
            name = state.name,
            bumperOffsetMeters = bumper
        )

        if (error != null || bumper == null) {
            editor.update { it?.copy(error = error) }
            return
        }

        val vehicle = state.vehicle

        if (vehicleRepository.hasVehicleNamed(state.name, exceptId = vehicle?.id)) {
            editor.update { it?.copy(error = DUPLICATE_NAME_MESSAGE) }
            return
        }

        if (vehicle == null) {
            vehicleRepository.addVehicle(state.name, bumper)
        } else {
            vehicleRepository.updateVehicle(vehicle.id, state.name, bumper)
            vehicleRepository.selectVehicle(vehicle.id)
        }

        editor.value = null

        // Đã lưu trên máy, gửi lên máy chủ sau; mất mạng thì tự gửi lại
        viewModelScope.launch { vehicleRepository.syncOrLater() }
    }

    /** Bấm "Xoá xe này": hỏi xác nhận trước. */
    fun requestDelete() {
        editor.update { if (it?.vehicle != null) it.copy(confirmDelete = true, error = null) else it }
    }

    fun cancelDelete() {
        editor.update { it?.copy(confirmDelete = false) }
    }

    /**
     * Đã xác nhận: xoá xe đang sửa cùng hành trình và cảnh báo của xe, rồi đóng hộp thoại.
     * Cần có mạng; lỗi thì giữ xe và báo trong hộp thoại sửa xe.
     */
    fun confirmDelete() {
        val state = editor.value ?: return
        val vehicle = state.vehicle ?: return

        if (state.isDeleting) {
            return
        }

        if (vehicleRepository.isDriving(vehicle.id)) {
            editor.update { it?.copy(confirmDelete = false, error = DRIVING_MESSAGE) }
            return
        }

        editor.update { it?.copy(isDeleting = true) }

        viewModelScope.launch {
            try {
                vehicleRepository.deleteVehicle(vehicle.id)
                editor.value = null

            } catch (e: CancellationException) {
                throw e

            } catch (e: Exception) {
                editor.update {
                    it?.copy(
                        confirmDelete = false,
                        isDeleting = false,
                        error = e.toUserMessage()
                    )
                }
            }
        }
    }

    private fun newEditor(vehicle: VehicleProfile?) =
        VehicleEditorState(
            vehicle = vehicle,
            name = vehicle?.name ?: "",
            bumperText = metersText(
                vehicle?.bumperOffsetMeters ?: VehicleProfile.DEFAULT_BUMPER_OFFSET_M
            )
        )

    companion object {
        const val DUPLICATE_NAME_MESSAGE = "Bạn đã có xe tên này"

        const val DRIVING_MESSAGE = "Xe đang có hành trình chạy, hãy kết thúc rồi xoá"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as DrivingAssistantApplication

                VehicleViewModel(
                    vehicleRepository = app.container.vehicleRepository,
                    settingsRepository = app.container.settingsRepository
                )
            }
        }
    }
}
