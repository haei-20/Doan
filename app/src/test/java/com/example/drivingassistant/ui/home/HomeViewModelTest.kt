package com.example.drivingassistant.ui.home

import android.content.ContextWrapper
import androidx.lifecycle.viewModelScope
import com.example.drivingassistant.data.local.AppSettings
import com.example.drivingassistant.data.local.AuthSession
import com.example.drivingassistant.data.local.TripStore
import com.example.drivingassistant.data.model.GpsData
import com.example.drivingassistant.data.remote.TripCreateRequest
import com.example.drivingassistant.data.remote.TripEndRequest
import com.example.drivingassistant.data.remote.TripSession
import com.example.drivingassistant.data.remote.VehicleResponse
import com.example.drivingassistant.data.repository.AuthRepository
import com.example.drivingassistant.data.repository.TripRepository
import com.example.drivingassistant.data.repository.VehicleRepository
import com.example.drivingassistant.service.LocationSource
import com.example.drivingassistant.testing.FakeApi
import com.example.drivingassistant.testing.MainDispatcherRule
import com.example.drivingassistant.testing.offline
import com.example.drivingassistant.testing.serverError
import com.example.drivingassistant.testing.signIn
import com.example.drivingassistant.testing.trip
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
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
class HomeViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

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

    // Home không gọi hàm nào của TripRepository cần Context (theo dõi GPS, gửi nền)
    private val tripRepository = TripRepository(ContextWrapper(null), api)

    // Tạo khi test chạy (sau khi MainDispatcherRule đặt Dispatchers.Main), không tạo lúc khởi tạo lớp
    private val viewModel by lazy {
        HomeViewModel(
            locationSource = location,
            tripRepository = tripRepository,
            authRepository = AuthRepository(api),
            vehicleRepository = VehicleRepository(api),
            isTripRunning = { tripRunning }
        )
    }

    private val state get() = viewModel.uiState.value

    // Dừng coroutine lắng nghe của ViewModel, không để rò sang test sau
    @After
    fun tearDown() {
        viewModel.viewModelScope.cancel()
    }

    @Test
    fun shown_loadsThreeNewestTrips() {
        api.trips = listOf(
            trip(1, "2026-11-01T08:00:00+07:00"),
            trip(4, "2026-11-04T08:00:00+07:00"),
            trip(2, "2026-11-02T08:00:00+07:00"),
            trip(3, "2026-11-03T08:00:00+07:00")
        )

        assertNull(state.recentTrips)

        viewModel.onScreenShown()

        assertEquals(listOf(4L, 3L, 2L), state.recentTrips?.map { it.id })
        assertFalse(state.recentTripsFailed)
        assertFalse(state.openDriving)
    }

    @Test
    fun shown_offline_reportsFailureThenRetryLoads() {
        api.error = offline

        viewModel.onScreenShown()

        assertTrue(state.recentTripsFailed)
        assertNull(state.recentTrips)
        assertNull(state.errorMessage)

        api.error = null
        api.trips = listOf(trip(1))

        viewModel.retryRecentTrips()

        assertFalse(state.recentTripsFailed)
        assertEquals(listOf(1L), state.recentTrips?.map { it.id })
    }

    /** Quay lại Trang chủ sau khi lái xong: trạng thái lần trước bị xoá, tải lại chuyến mới. */
    @Test
    fun hiddenThenShownAgain_startsFresh() {
        api.trips = listOf(trip(1))
        viewModel.onScreenShown()
        viewModel.onPermissionDenied()

        viewModel.onScreenHidden()

        assertNull(state.recentTrips)
        assertNull(state.errorMessage)

        api.trips = listOf(trip(1), trip(2))
        viewModel.onScreenShown()

        assertEquals(2, state.recentTrips?.size)
        assertNull(state.errorMessage)
    }

    @Test
    fun pendingTripCount_followsStore() {
        assertEquals(0, state.pendingTripCount)

        TripSession.startTrip(
            serverId = null,
            startedAt = "2026-11-10T08:00:00+07:00",
            vehicleId = "xe-1"
        )
        TripStore.finishActive(endRequest())

        viewModel.onScreenShown()

        assertEquals(1, state.pendingTripCount)
    }

    @Test
    fun runningTrip_reopensDriving() {
        tripRunning = true

        viewModel.onScreenShown()

        assertTrue(state.openDriving)

        viewModel.onDrivingOpened()

        assertFalse(state.openDriving)
    }

    @Test
    fun startTrip_sendsLocationAndActiveVehicle() {
        val vehicle = AppSettings.addVehicle("Vios", 1.8)

        viewModel.startLocation()
        location.callback!!(GpsData(latitude = 21.0, longitude = 105.8))
        viewModel.startTrip()

        val request = api.lastRequest as TripCreateRequest
        assertEquals(21.0, request.startLatitude)
        assertEquals(105.8, request.startLongitude)
        assertEquals(vehicle.id, request.vehicleId)

        assertTrue(state.openDriving)
        assertFalse(state.isStartingTrip)
        assertNull(state.errorMessage)
        assertEquals(42L, TripSession.currentTripId)
    }

    /** Hành trình luôn thuộc 1 xe: chưa có xe thì nhắc thêm xe, không gọi máy chủ. */
    @Test
    fun startTrip_withoutVehicle_asksToAddOne() {
        viewModel.startTrip()

        assertEquals(HomeViewModel.NO_VEHICLE_MESSAGE, state.errorMessage)
        assertFalse(state.openDriving)
        assertFalse(state.isStartingTrip)
        assertTrue(api.calls.isEmpty())
        assertFalse(TripSession.hasActiveTrip)
    }

    /** Máy chủ phải có xe trước khi có hành trình của xe đó. */
    @Test
    fun startTrip_uploadsNewVehicleFirst() {
        signIn()
        val vehicle = AppSettings.addVehicle("Vios", 1.8)

        viewModel.startTrip()

        assertEquals(listOf("saveVehicle", "createTrip"), api.calls)
        assertEquals(setOf(vehicle.id), api.vehicles.keys)
        assertTrue(state.openDriving)
    }

    /** Mất mạng vẫn lái được: lưu hành trình trong máy, chưa có mã máy chủ. */
    @Test
    fun startTrip_offline_stillOpensDriving() {
        signIn()
        val vehicle = AppSettings.addVehicle("Vios", 1.8)
        api.error = offline

        viewModel.startLocation()
        location.callback!!(GpsData(latitude = 21.5, longitude = 105.5))
        viewModel.startTrip()

        assertTrue(state.openDriving)
        assertNull(state.errorMessage)

        val stored = TripStore.active()!!
        assertNull(stored.serverId)
        assertEquals(1L, stored.userId)
        assertEquals(vehicle.id, stored.vehicleId)
        assertEquals(21.5, stored.startLatitude)
        assertEquals(105.5, stored.startLongitude)
    }

    /** Mở Trang chủ thì thấy xe đã thêm ở điện thoại khác cùng tài khoản. */
    @Test
    fun shown_loadsVehiclesOfAccount() {
        signIn()
        api.vehicles["xe-1"] = VehicleResponse("xe-1", "Vios", 1.8)

        viewModel.onScreenShown()

        assertEquals("Vios", state.activeVehicleName)
    }

    @Test
    fun startTrip_serverError_staysOnHome() {
        AppSettings.addVehicle("Vios", 1.8)
        api.error = serverError(500, "Lỗi máy chủ")

        viewModel.startTrip()

        assertEquals("Lỗi máy chủ", state.errorMessage)
        assertFalse(state.openDriving)
        assertFalse(state.isStartingTrip)
        assertFalse(TripSession.hasActiveTrip)
    }

    @Test
    fun startTrip_doubleTap_startsOneTrip() = runTest {
        AppSettings.addVehicle("Vios", 1.8)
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
    fun leavingScreen_cancelsStart() = runTest {
        AppSettings.addVehicle("Vios", 1.8)
        val gate = CompletableDeferred<Unit>()
        api.gate = gate

        viewModel.startTrip()
        viewModel.onScreenHidden()

        gate.complete(Unit)
        runCurrent()

        assertFalse(state.openDriving)
        assertFalse(state.isStartingTrip)
        assertNull(state.errorMessage)
        assertFalse(TripSession.hasActiveTrip)
    }

    @Test
    fun permissionDenied_showsMessage() {
        viewModel.onPermissionDenied()

        assertEquals(
            "Ứng dụng cần quyền Camera và Vị trí để nhận diện biển báo và đo tốc độ.",
            state.errorMessage
        )
    }

    @Test
    fun startTrip_clearsPreviousError() {
        AppSettings.addVehicle("Vios", 1.8)
        viewModel.onPermissionDenied()

        viewModel.startTrip()

        assertNull(state.errorMessage)
    }

    /** Lời chào và tên xe tự cập nhật khi đăng nhập, đổi xe, đăng xuất. */
    @Test
    fun header_followsUserAndActiveVehicle() {
        assertNull(state.userFirstName)
        assertNull(state.activeVehicleName)

        signIn()
        val vios = AppSettings.addVehicle("Vios", 1.8)
        AppSettings.addVehicle("Xe tải", 0.9)

        assertEquals("A", state.userFirstName)
        assertEquals("Xe tải", state.activeVehicleName)

        AppSettings.selectVehicle(vios.id)
        assertEquals("Vios", state.activeVehicleName)

        // Xe thuộc tài khoản: đăng xuất là không còn thấy
        AuthSession.clear()
        assertNull(state.userFirstName)
        assertNull(state.activeVehicleName)
    }

    @Test
    fun stopLocation_stopsGps() {
        viewModel.startLocation()
        viewModel.stopLocation()

        assertNull(location.callback)
    }

    private fun endRequest() =
        TripEndRequest(endedAt = "2026-11-10T09:00:00+07:00")
}
