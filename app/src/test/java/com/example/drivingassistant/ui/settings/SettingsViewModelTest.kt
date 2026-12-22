package com.example.drivingassistant.ui.settings

import androidx.lifecycle.viewModelScope
import com.example.drivingassistant.collision.CameraGeometry
import com.example.drivingassistant.data.local.DistanceMethod
import com.example.drivingassistant.data.local.ThemeMode
import com.example.drivingassistant.data.repository.SettingsRepository
import com.example.drivingassistant.data.repository.VehicleRepository
import com.example.drivingassistant.testing.FakeApi
import com.example.drivingassistant.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val settingsRepository = SettingsRepository()
    private val vehicleRepository = VehicleRepository(FakeApi())

    private val viewModels = mutableListOf<SettingsViewModel>()

    private val geometry = CameraGeometry(1.3, -24.0, true)

    // Tạo trong thân test (sau khi rule đã đặt Main), không tạo lúc khởi tạo lớp test
    private fun createViewModel() =
        SettingsViewModel(settingsRepository, vehicleRepository).also { viewModels += it }

    /** uiState dùng WhileSubscribed: cần một collector để giá trị đi theo repository. */
    private fun TestScope.observe(viewModel: SettingsViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
    }

    @After
    fun tearDown() {
        viewModels.forEach { it.viewModelScope.cancel() }
    }

    @Test
    fun initialState_readsCurrentSettings() {
        settingsRepository.updateThemeMode(ThemeMode.DARK)
        settingsRepository.updateVoiceAlerts(false)
        settingsRepository.updateDistanceMethod(DistanceMethod.HORIZON)
        val vehicle = vehicleRepository.addVehicle("Vios", 2.0)

        val state = createViewModel().uiState.value

        assertEquals(ThemeMode.DARK, state.themeMode)
        assertFalse(state.voiceAlerts)
        assertTrue(state.showDetections)
        assertEquals(DistanceMethod.HORIZON, state.distanceMethod)
        assertEquals(vehicle, state.activeVehicle)
    }

    @Test
    fun updates_areSavedAndShown() = runTest {
        val viewModel = createViewModel()
        observe(viewModel)

        viewModel.updateThemeMode(ThemeMode.LIGHT)
        viewModel.updateVoiceAlerts(false)
        viewModel.updateShowDetections(false)
        viewModel.updateDistanceMethod(DistanceMethod.HORIZON)
        runCurrent()

        assertEquals(ThemeMode.LIGHT, settingsRepository.themeMode.value)
        assertFalse(settingsRepository.voiceAlerts.value)
        assertFalse(settingsRepository.showDetections.value)
        assertEquals(DistanceMethod.HORIZON, settingsRepository.distanceMethod.value)

        val state = viewModel.uiState.value
        assertEquals(ThemeMode.LIGHT, state.themeMode)
        assertFalse(state.voiceAlerts)
        assertFalse(state.showDetections)
        assertEquals(DistanceMethod.HORIZON, state.distanceMethod)

        viewModel.updateDistanceMethod(DistanceMethod.CLASS_AVERAGE)
        runCurrent()

        assertEquals(DistanceMethod.CLASS_AVERAGE, viewModel.uiState.value.distanceMethod)
    }

    /** Trạng thái hiệu chỉnh hiện theo xe đang chọn, đổi ngay khi xe được hiệu chỉnh. */
    @Test
    fun activeVehicle_followsVehicleAndCalibration() = runTest {
        val viewModel = createViewModel()
        observe(viewModel)

        assertNull(viewModel.uiState.value.activeVehicle)

        vehicleRepository.addVehicle("Vios", 2.0)
        runCurrent()

        assertEquals("Vios", viewModel.uiState.value.activeVehicle?.name)
        assertFalse(viewModel.uiState.value.activeVehicle!!.isCalibrated)

        vehicleRepository.saveCalibration(1.3, null, geometry, null)
        runCurrent()

        assertTrue(viewModel.uiState.value.activeVehicle!!.isCalibrated)

        val truck = vehicleRepository.addVehicle("Xe tải", 1.0)
        runCurrent()

        assertEquals(truck.id, viewModel.uiState.value.activeVehicle?.id)
        assertFalse(viewModel.uiState.value.activeVehicle!!.isCalibrated)
    }
}
