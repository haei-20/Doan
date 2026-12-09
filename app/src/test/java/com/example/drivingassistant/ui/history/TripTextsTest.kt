package com.example.drivingassistant.ui.history

import com.example.drivingassistant.data.remote.TripResponse
import org.junit.Assert.assertEquals
import org.junit.Test

class TripTextsTest {

    private fun trip(endedAt: String?) = TripResponse(
        id = 1,
        startedAt = "2026-11-10T08:00:00+07:00",
        endedAt = endedAt,
        startLatitude = null, startLongitude = null,
        endLatitude = null, endLongitude = null,
        distanceKm = 12.4, averageSpeedKmh = null, maxSpeedKmh = null,
        createdAt = "2026-11-10T08:00:00+07:00"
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
