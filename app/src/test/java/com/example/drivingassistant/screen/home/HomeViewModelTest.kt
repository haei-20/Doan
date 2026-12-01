package com.example.drivingassistant.screen.home

import com.example.drivingassistant.data.local.AppSettings
import com.example.drivingassistant.data.local.TripStore
import com.example.drivingassistant.data.repository.AuthRepository
import com.example.drivingassistant.data.repository.TripRepository
import com.example.drivingassistant.model.GpsData
import com.example.drivingassistant.network.TripCreateRequest
import com.example.drivingassistant.network.TripSession
import com.example.drivingassistant.service.LocationSource
import com.example.drivingassistant.testing.FakeApi
import com.example.drivingassistant.testing.ViewModelRule
import com.example.drivingassistant.testing.offline
import com.example.drivingassistant.testing.serverError
import com.example.drivingassistant.testing.signIn
import com.example.drivingassistant.testing.trip
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    @get:Rule
    val rule = ViewModelRule()

    private class FakeLocation : LocationSource {
        var callback: ((GpsData) -> Unit)? = null

        override fun start(onLocationUpdate: (GpsData) -> Unit) {
            callback = onLocationUpdate
        }

        override fun stop() {
            callback = null
        }
    }

    private val api = FakeApi()
    private val location = FakeLocation()
    private var tripRunning = false

    private val viewModel =
        HomeViewModel(
            location = location,
            trips = TripRepository(api),
            auth = AuthRepository(api),
            isTripRunning = { tripRunning }
        )

    private val state get() = viewModel.uiState.value

    @Test
    fun shownLoadsThreeNewestTrips() {
        api.trips = listOf(
            trip(1, "2026-11-01T08:00:00+07:00"),
            trip(4, "2026-11-04T08:00:00+07:00"),
            trip(2, "2026-11-02T08:00:00+07:00"),
            trip(3, "2026-11-03T08:00:00+07:00")
        )

        assertNull(state.recentTrips)
        viewModel.onScreenShown()

        assertEquals(listOf(4L, 3L, 2L), state.recentTrips?.map { it.id })
        assertFalse(state.openDriving)
    }

    /** Quay lại Trang chủ sau khi lái xong phải thấy chuyến mới. */
    @Test
    fun shownAgainReloadsAndClearsError() {
        api.trips = listOf(trip(1))
        viewModel.onScreenShown()
        viewModel.onPermissionDenied()

        api.trips = listOf(trip(1), trip(2))
        viewModel.onScreenShown()

        assertEquals(2, state.recentTrips?.size)
        assertNull(state.errorMessage)
    }

    @Test
    fun recentTripsAreHiddenWhenOffline() {
        api.trips = listOf(trip(1))
        viewModel.onScreenShown()

        api.error = offline
        viewModel.onScreenShown()

        assertNull(state.recentTrips)
        assertNull(state.errorMessage)
    }

    @Test
    fun runningTripReopensDriving() {
        tripRunning = true
        viewModel.onScreenShown()

        assertTrue(state.openDriving)

        viewModel.onDrivingOpened()
        assertFalse(state.openDriving)
    }

    @Test
    fun startTripSendsLocationAndActiveVehicle() {
        val vehicle = AppSettings.addVehicle("Vios", 1.8)

        viewModel.startLocation()
        location.callback!!(GpsData(latitude = 21.0, longitude = 105.8))
        viewModel.startTrip()

        val request = api.lastRequest as TripCreateRequest
        assertEquals(21.0, request.startLatitude)
        assertEquals(105.8, request.startLongitude)
        assertEquals(vehicle.id, request.vehicleId)
        assertEquals("Vios", request.vehicleName)

        assertTrue(state.openDriving)
        assertFalse(state.isStartingTrip)
        assertEquals(42L, TripSession.currentTripId)
    }

    /** Mất mạng vẫn lái được: lưu hành trình trong máy với vị trí mới nhất, chưa có mã máy chủ. */
    @Test
    fun startTripOfflineStillOpensDriving() = runTest {
        signIn()
        api.error = offline
        val gate = CompletableDeferred<Unit>()
        api.gate = gate

        viewModel.startLocation()
        viewModel.startTrip()
        location.callback!!(GpsData(latitude = 21.5, longitude = 105.5))

        gate.complete(Unit)
        runCurrent()

        assertTrue(state.openDriving)
        assertNull(state.errorMessage)

        val stored = TripStore.active()!!
        assertNull(stored.serverId)
        assertEquals(1L, stored.userId)
        assertEquals(21.5, stored.startLatitude)
    }

    @Test
    fun startTripServerErrorStaysOnHome() {
        api.error = serverError(500, "Lỗi máy chủ")
        viewModel.startTrip()

        assertEquals("Lỗi máy chủ", state.errorMessage)
        assertFalse(state.openDriving)
        assertFalse(state.isStartingTrip)
        assertFalse(TripSession.hasActiveTrip)
    }

    @Test
    fun doubleTapStartsOneTrip() = runTest {
        val gate = CompletableDeferred<Unit>()
        api.gate = gate

        viewModel.startTrip()
        assertTrue(state.isStartingTrip)
        viewModel.startTrip()

        gate.complete(Unit)
        runCurrent()

        assertEquals(listOf("createTrip"), api.calls)
    }

    /** Sang màn khác khi chưa bắt đầu xong: không được tự nhảy sang màn lái xe. */
    @Test
    fun leavingScreenCancelsStart() = runTest {
        val gate = CompletableDeferred<Unit>()
        api.gate = gate

        viewModel.startTrip()
        viewModel.onScreenHidden()

        gate.complete(Unit)
        runCurrent()

        assertEquals(HomeUiState(), state)
        assertFalse(TripSession.hasActiveTrip)
    }

    @Test
    fun permissionDeniedMessage() {
        viewModel.onPermissionDenied()

        assertEquals(
            "Ứng dụng cần quyền Camera và Vị trí để nhận diện biển báo và đo tốc độ.",
            state.errorMessage
        )
    }

    @Test
    fun headerShowsUserAndVehicle() {
        assertNull(viewModel.userFullName)
        assertNull(viewModel.activeVehicleName)

        signIn()
        AppSettings.addVehicle("Vios", 1.8)

        assertEquals("Nguyễn Văn A", viewModel.userFullName)
        assertEquals("Vios", viewModel.activeVehicleName)
    }

    @Test
    fun stopLocationStopsGps() {
        viewModel.startLocation()
        viewModel.stopLocation()

        assertNull(location.callback)
    }
}
