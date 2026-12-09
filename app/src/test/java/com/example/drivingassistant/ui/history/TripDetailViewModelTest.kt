package com.example.drivingassistant.ui.history

import android.content.ContextWrapper
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.example.drivingassistant.data.local.AppSettings
import com.example.drivingassistant.data.repository.SettingsRepository
import com.example.drivingassistant.data.repository.TripRepository
import com.example.drivingassistant.data.repository.VehicleRepository
import com.example.drivingassistant.testing.FakeApi
import com.example.drivingassistant.testing.MainDispatcherRule
import com.example.drivingassistant.testing.offline
import com.example.drivingassistant.testing.tripDetail
import com.example.drivingassistant.testing.warning
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class TripDetailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val api = FakeApi()

    // Các hàm xem lại không dùng Context
    private val tripRepository = TripRepository(ContextWrapper(null), api)

    private val settingsRepository = SettingsRepository()

    private val viewModels = mutableListOf<TripDetailViewModel>()

    /** Giống Navigation: tham số `tripId` của route nằm trong SavedStateHandle. */
    private fun detail(tripId: Long) =
        TripDetailViewModel(
            SavedStateHandle(mapOf(TripDetailViewModel.KEY_TRIP_ID to tripId)),
            tripRepository,
            VehicleRepository(),
            settingsRepository
        ).also { viewModels += it }

    // Dừng coroutine lắng nghe danh sách xe, không để rò sang test sau
    @After
    fun tearDown() {
        viewModels.forEach { it.viewModelScope.cancel() }
    }

    @Test
    fun loadsTripAndNewestWarningsFirst() {
        api.tripDetail = tripDetail(7)
        api.warnings = listOf(
            warning(1, "2026-11-10T08:01:00+07:00"),
            warning(2, "2026-11-10T08:09:00+07:00")
        )

        val state = detail(7).uiState.value

        assertEquals(7L, state.trip?.id)
        assertEquals(listOf(2L, 1L), state.warnings.map { it.id })
        assertEquals(listOf("getTripDetail", "getTripWarnings"), api.calls)
        assertEquals(7L, api.lastRequest)
        assertFalse(state.isLoading)
        assertNull(state.errorMessage)
    }

    @Test
    fun errorThenRetry() {
        api.tripDetail = tripDetail(7)
        api.error = offline
        api.failOn = "getTripWarnings"

        val viewModel = detail(7)

        assertEquals(
            "Không tải được chi tiết hành trình.\nVui lòng kiểm tra kết nối mạng.",
            viewModel.uiState.value.errorMessage
        )
        assertFalse(viewModel.uiState.value.isLoading)

        api.error = null
        viewModel.reload()

        assertEquals(
            TripDetailUiState(
                trip = tripDetail(7),
                isLoading = false,
                deviceId = settingsRepository.deviceId
            ),
            viewModel.uiState.value
        )
    }

    @Test
    fun missingTripIsError() {
        api.tripDetail = null

        val state = detail(7).uiState.value

        assertEquals(TripDetailViewModel.LOAD_ERROR_MESSAGE, state.errorMessage)
        assertNull(state.trip)
        assertEquals(listOf("getTripDetail"), api.calls)
    }

    /** Hành trình chưa gán xe hiện "Chưa gán xe"; danh sách xe đang lưu cập nhật theo cài đặt. */
    @Test
    fun vehicleNameFollowsSavedVehicles() {
        api.tripDetail = tripDetail(7)
        val viewModel = detail(7)

        assertEquals(NO_VEHICLE_LABEL, viewModel.uiState.value.vehicleName)

        val vehicle = AppSettings.addVehicle("Vios", 1.8)

        assertEquals(listOf(vehicle), viewModel.uiState.value.savedVehicles)
    }

    @Test(expected = IllegalStateException::class)
    fun missingNavigationArgumentFails() {
        TripDetailViewModel(
            SavedStateHandle(),
            tripRepository,
            VehicleRepository(),
            settingsRepository
        )
    }
}
