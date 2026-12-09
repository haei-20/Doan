package com.example.drivingassistant.ui.summary

import android.content.ContextWrapper
import com.example.drivingassistant.data.local.TripStore
import com.example.drivingassistant.data.remote.TripEndRequest
import com.example.drivingassistant.data.remote.TripSession
import com.example.drivingassistant.data.remote.TripSummary
import com.example.drivingassistant.data.repository.TripRepository
import com.example.drivingassistant.service.TripStats
import com.example.drivingassistant.testing.FakeApi
import com.example.drivingassistant.testing.MainDispatcherRule
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class TripSummaryViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    // lastSummary và pendingTrips không dùng Context
    private val tripRepository = TripRepository(ContextWrapper(null), FakeApi())

    private val summary =
        TripSummary(
            stats = TripStats(
                distanceKm = 12.4,
                durationMs = 45 * 60_000L,
                averageSpeedKmh = 30.0,
                maxSpeedKmh = 60.0
            ),
            warningCount = 2
        )

    private fun startTrip() {
        TripSession.startTrip(
            serverId = 1,
            startedAt = "2026-11-10T08:00:00+07:00",
            startLatitude = null,
            startLongitude = null,
            vehicleId = null,
            vehicleName = null,
            deviceId = null,
            deviceName = null
        )
    }

    /** Kết thúc chuyến trên máy: có tóm tắt và 1 hành trình chờ gửi. */
    private fun finishTrip() {
        startTrip()
        TripSession.finishTrip(TripEndRequest(endedAt = "2026-11-10T08:45:00+07:00"), summary)
    }

    // TripSession.lastSummary dùng chung cả tiến trình test: bắt đầu chuyến mới để xoá nó,
    // rồi bỏ chuyến đó (MainDispatcherRule xoá tiếp danh sách chờ gửi)
    @After
    fun tearDown() {
        startTrip()
        TripStore.saveActive(null)
    }

    @Test
    fun noSummaryAfterRestart() {
        startTrip()
        TripStore.saveActive(null)

        val state = TripSummaryViewModel(tripRepository).uiState.value

        assertNull(state.summary)
        assertFalse(state.waitingToSync)
    }

    @Test
    fun finishedOfflineIsWaitingToSync() {
        finishTrip()

        val state = TripSummaryViewModel(tripRepository).uiState.value

        assertEquals(summary, state.summary)
        assertTrue(state.waitingToSync)
    }

    @Test
    fun sentTripIsNotWaiting() {
        finishTrip()
        TripStore.pending().forEach { TripStore.removePending(it.localId) }

        val state = TripSummaryViewModel(tripRepository).uiState.value

        assertEquals(2, state.summary?.warningCount)
        assertFalse(state.waitingToSync)
    }

    /** Đọc 1 lần lúc mở màn, giống `remember { }` trước đây. */
    @Test
    fun readOnceWhenOpened() {
        finishTrip()
        val viewModel = TripSummaryViewModel(tripRepository)

        TripStore.pending().forEach { TripStore.removePending(it.localId) }

        assertTrue(viewModel.uiState.value.waitingToSync)
    }
}
