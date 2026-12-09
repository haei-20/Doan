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
import com.example.drivingassistant.testing.trip
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val api = FakeApi()

    // Các hàm xem lại không dùng Context
    private val tripRepository = TripRepository(ContextWrapper(null), api)

    private val viewModels = mutableListOf<HistoryViewModel>()

    private fun history(handle: SavedStateHandle = SavedStateHandle()) =
        HistoryViewModel(handle, tripRepository, VehicleRepository(), SettingsRepository())
            .also { viewModels += it }

    // Dừng coroutine lắng nghe danh sách xe, không để rò sang test sau
    @After
    fun tearDown() {
        viewModels.forEach { it.viewModelScope.cancel() }
    }

    @Test
    fun loadsNewestFirstWithStats() {
        api.trips = listOf(
            trip(1, "2026-11-01T08:00:00+07:00"),
            trip(2, "2026-11-02T08:00:00+07:00")
        )

        val state = history().uiState.value

        assertEquals(listOf(2L, 1L), state.trips.map { it.id })
        assertEquals(3, state.stats?.totalTrips)
        assertFalse(state.isLoading)
        assertFalse(state.isStatsLoading)
        assertNull(state.errorMessage)
        assertNull(api.statsVehicleIds.single())
    }

    @Test
    fun loadingUntilServerAnswers() = runTest {
        val gate = CompletableDeferred<Unit>()
        api.gate = gate

        val viewModel = history()
        assertTrue(viewModel.uiState.value.isLoading)
        assertTrue(viewModel.uiState.value.isStatsLoading)

        gate.complete(Unit)
        runCurrent()

        assertFalse(viewModel.uiState.value.isLoading)
        assertFalse(viewModel.uiState.value.isStatsLoading)
    }

    @Test
    fun errorThenReload() {
        api.error = offline
        val viewModel = history()

        assertEquals(HistoryViewModel.LOAD_ERROR_MESSAGE, viewModel.uiState.value.errorMessage)
        assertEquals(
            "Không tải được lịch sử.\nVui lòng kiểm tra kết nối mạng.",
            viewModel.uiState.value.errorMessage
        )
        assertFalse(viewModel.uiState.value.isLoading)

        api.error = null
        api.trips = listOf(trip(1))
        viewModel.reload()

        assertNull(viewModel.uiState.value.errorMessage)
        assertEquals(1, viewModel.uiState.value.trips.size)
        assertNotNull(viewModel.uiState.value.stats)
        assertEquals(2, api.calls.count { it == "getTrips" })
    }

    @Test
    fun statsErrorKeepsTrips() {
        api.trips = listOf(trip(1))
        api.error = offline
        api.failOn = "getWarningStats"

        val state = history().uiState.value

        assertEquals(1, state.trips.size)
        assertNull(state.errorMessage)
        assertNull(state.stats)
        assertFalse(state.isStatsLoading)
    }

    @Test
    fun selectingVehicleReloadsOnlyStats() {
        val vehicle = AppSettings.addVehicle("Vios", 1.8)
        val viewModel = history()

        viewModel.selectVehicle(vehicle.id)
        viewModel.selectVehicle(vehicle.id)

        assertEquals(vehicle.id, viewModel.uiState.value.selectedVehicleId)
        assertEquals(listOf(null, vehicle.id), api.statsVehicleIds)
        assertEquals(1, api.calls.count { it == "getTrips" })
    }

    @Test
    fun selectionIsRestored() {
        val vehicle = AppSettings.addVehicle("Vios", 1.8)
        val handle = SavedStateHandle()

        history(handle).selectVehicle(vehicle.id)
        api.statsVehicleIds.clear()

        val restored = history(handle)

        assertEquals(vehicle.id, restored.uiState.value.selectedVehicleId)
        assertEquals(listOf<String?>(vehicle.id), api.statsVehicleIds)
    }

    /** Xe đã xoá nhưng còn hành trình thì vẫn chọn được, hết hành trình thì về "Tất cả xe". */
    @Test
    fun missingVehicleFallsBackToAll() {
        val handle = SavedStateHandle(mapOf("vehicle_id" to "xe-da-xoa"))

        api.trips = listOf(trip(1, vehicleId = "xe-da-xoa", vehicleName = "Vios"))
        assertEquals("xe-da-xoa", history(handle).uiState.value.selectedVehicleId)

        api.trips = listOf(trip(2))
        val viewModel = history(handle)

        assertNull(viewModel.uiState.value.selectedVehicleId)
        assertNull(api.statsVehicleIds.last())
        assertNull(handle.get<String>("vehicle_id"))
    }

    /** Xoá xe đang chọn khi xe đó không còn hành trình thì về "Tất cả xe" ngay. */
    @Test
    fun deletingSelectedVehicleFallsBackToAll() {
        val vehicle = AppSettings.addVehicle("Vios", 1.8)
        val viewModel = history()

        viewModel.selectVehicle(vehicle.id)
        AppSettings.deleteVehicle(vehicle.id)

        assertNull(viewModel.uiState.value.selectedVehicleId)
        assertTrue(viewModel.uiState.value.savedVehicles.isEmpty())
        assertEquals(listOf(null, vehicle.id, null), api.statsVehicleIds)
    }

    /** Đang tải lại thì chưa bỏ lựa chọn (danh sách cũ có thể chưa đủ). */
    @Test
    fun selectionKeptWhileLoading() {
        val gate = CompletableDeferred<Unit>()
        api.gate = gate

        val handle = SavedStateHandle(mapOf("vehicle_id" to "xe-da-xoa"))
        val viewModel = history(handle)

        assertTrue(viewModel.uiState.value.isLoading)
        assertEquals("xe-da-xoa", viewModel.uiState.value.selectedVehicleId)

        gate.complete(Unit)

        assertNull(viewModel.uiState.value.selectedVehicleId)
    }

    @Test
    fun filtersTripsAndNamesVehicles() {
        val vehicle = AppSettings.addVehicle("Vios", 1.8)

        api.trips = listOf(
            trip(1, "2026-11-01T08:00:00+07:00", vehicleId = vehicle.id, vehicleName = "Tên cũ"),
            trip(2, "2026-11-02T08:00:00+07:00")
        )

        val viewModel = history()
        val all = viewModel.uiState.value

        assertEquals(listOf(vehicle.id), all.options.map { it.id })
        assertEquals(listOf(2L, 1L), all.visibleTrips.map { it.id })
        assertEquals("Vios", all.vehicleNote(all.trips.last()))
        assertEquals(NO_VEHICLE_LABEL, all.vehicleNote(all.trips.first()))
        assertEquals(2, all.tripsByDay.size)

        viewModel.selectVehicle(vehicle.id)
        val filtered = viewModel.uiState.value

        assertEquals(listOf(1L), filtered.visibleTrips.map { it.id })
        assertNull(filtered.vehicleNote(filtered.visibleTrips.single()))
    }
}
