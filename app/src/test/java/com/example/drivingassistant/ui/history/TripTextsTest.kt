package com.example.drivingassistant.ui.history

import com.example.drivingassistant.data.remote.TripResponse
import org.junit.Assert.assertEquals
import org.junit.Test

class TripTextsTest {

    private fun trip(endedAt: String?) = TripResponse(
        id = 1,
        startedAt = "2026-11-10T08:00:00+07:00",
        endedAt = endedAt,
        distanceKm = 12.4, averageSpeedKmh = null, maxSpeedKmh = null,
        vehicleId = "xe-1", vehicleName = "Xe 1"
    )

    @Test
    fun subtitle_unfinishedTrip() {
        assertEquals("Chưa kết thúc", tripSubtitle(trip(endedAt = null)))
    }

    @Test
    fun subtitle_startsWithDistance() {
        val text = tripSubtitle(trip(endedAt = "2026-11-10T08:45:00+07:00"))
        assertEquals("12,4 km", text.substringBefore(" · "))
    }
}
