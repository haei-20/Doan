package com.example.drivingassistant.screen.history

import androidx.lifecycle.SavedStateHandle
import com.example.drivingassistant.data.local.AppSettings
import com.example.drivingassistant.data.repository.TripRepository
import com.example.drivingassistant.testing.FakeApi
import com.example.drivingassistant.testing.ViewModelRule
import com.example.drivingassistant.testing.offline
import com.example.drivingassistant.testing.trip
import com.example.drivingassistant.testing.tripDetail
import com.example.drivingassistant.testing.warning
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModelsTest {

    @get:Rule
    val rule = ViewModelRule()

    private val api = FakeApi()
    private val repository = TripRepository(api)

    private fun history(handle: SavedStateHandle = SavedStateHandle()) =
        HistoryViewModel(handle, repository)

    // ---------- Lịch sử ----------

    @Test
    fun history_loadsNewestFirstWithStats() {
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
    }

    @Test
    fun history_loadingUntilServerAnswers() = runTest {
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
    fun history_errorThenReload() {
        api.error = offline
        val viewModel = history()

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
    }

    @Test
    fun history_statsErrorKeepsTrips() {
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
    fun history_selectingVehicleReloadsOnlyStats() {
        val vehicle = AppSettings.addVehicle("Vios", 1.8)
        val viewModel = history()

        viewModel.selectVehicle(vehicle.id)
        viewModel.selectVehicle(vehicle.id)

        assertEquals(vehicle.id, viewModel.uiState.value.selectedVehicleId)
        assertEquals(listOf(null, vehicle.id), api.statsVehicleIds)
        assertEquals(1, api.calls.count { it == "getTrips" })
    }

    @Test
    fun history_selectionIsRestored() {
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
    fun history_missingVehicleFallsBackToAll() {
        val handle = SavedStateHandle(mapOf("vehicle_id" to "xe-da-xoa"))

        api.trips = listOf(trip(1, vehicleId = "xe-da-xoa", vehicleName = "Vios"))
        assertEquals("xe-da-xoa", history(handle).uiState.value.selectedVehicleId)

        api.trips = listOf(trip(2))
        val viewModel = history(handle)

        assertNull(viewModel.uiState.value.selectedVehicleId)
        assertNull(api.statsVehicleIds.last())
        assertNull(handle.get<String>("vehicle_id"))
    }

    // ---------- Chi tiết hành trình ----------

    @Test
    fun detail_loadsTripAndNewestWarningsFirst() {
        api.tripDetail = tripDetail(7)
        api.warnings = listOf(
            warning(1, "2026-11-10T08:01:00+07:00"),
            warning(2, "2026-11-10T08:09:00+07:00")
        )

        val state = TripDetailViewModel(7, repository).uiState.value

        assertEquals(7L, state.trip?.id)
        assertEquals(listOf(2L, 1L), state.warnings.map { it.id })
        assertEquals(listOf("getTripDetail", "getTripWarnings"), api.calls)
        assertEquals(7L, api.lastRequest)
        assertFalse(state.isLoading)
    }

    @Test
    fun detail_errorThenRetry() {
        api.tripDetail = tripDetail(7)
        api.error = offline
        api.failOn = "getTripWarnings"

        val viewModel = TripDetailViewModel(7, repository)

        assertEquals(
            "Không tải được chi tiết hành trình.\nVui lòng kiểm tra kết nối mạng.",
            viewModel.uiState.value.errorMessage
        )
        assertFalse(viewModel.uiState.value.isLoading)

        api.error = null
        viewModel.reload()

        assertEquals(
            TripDetailUiState(trip = tripDetail(7), isLoading = false),
            viewModel.uiState.value
        )
    }
}
