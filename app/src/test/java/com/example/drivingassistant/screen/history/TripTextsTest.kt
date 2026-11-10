package com.example.drivingassistant.screen.history

import com.example.drivingassistant.network.TripResponse
import com.example.drivingassistant.network.VehicleCountsDto
import com.example.drivingassistant.network.orderedCounts
import com.example.drivingassistant.collision.VehicleClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TripTextsTest {

    private fun trip(counts: VehicleCountsDto?) = TripResponse(
        id = 1,
        startedAt = "2026-11-10T08:00:00+07:00",
        endedAt = "2026-11-10T08:45:00+07:00",
        startLatitude = null, startLongitude = null,
        endLatitude = null, endLongitude = null,
        distanceKm = 12.4, averageSpeedKmh = null, maxSpeedKmh = null,
        createdAt = "2026-11-10T08:00:00+07:00",
        vehicleCounts = counts
    )

    @Test
    fun subtitle_appendsVehicleTotal() {
        val text = tripSubtitle(trip(VehicleCountsDto(motorcycle = 5, car = 7)))
        assertTrue(text, text.endsWith(" · 12 xe"))
    }

    @Test
    fun subtitle_zeroVehiclesStillShown() {
        assertTrue(tripSubtitle(trip(VehicleCountsDto())).endsWith(" · 0 xe"))
    }

    @Test
    fun subtitle_nullCountsOmitsVehicles() {
        assertFalse(tripSubtitle(trip(null)).contains("xe"))
    }

    @Test
    fun orderedCounts_followsDisplayOrder() {
        val ordered = VehicleCountsDto(motorcycle = 1, car = 2, truck = 3, bus = 4, bicycle = 5)
            .orderedCounts()
        assertEquals(VehicleClass.counted, ordered.map { it.first })
        assertEquals(listOf(1, 2, 3, 4, 5), ordered.map { it.second })
    }
}
