package com.example.drivingassistant.data.remote

import org.junit.Assert.assertEquals
import org.junit.Test

class WarningStatsResponseTest {

    private fun stat(type: String, total: Int) = WarningTypeStat(type, total, total, 0)

    private val stats = WarningStatsResponse(
        totalTrips = 4,
        totalWarnings = 18,
        byType = listOf(
            stat("RED_LIGHT", 6),
            stat("DISTANCE", 2),
            stat("TEST_WARNING", 1),
            stat("COLLISION", 5),
            stat("OVER_SPEED", 3),
            stat("SPEED_LIMIT", 1)
        )
    )

    @Test
    fun activeByType_keepsOnlyCurrentTypesSortedByTotal() {
        assertEquals(listOf("COLLISION", "DISTANCE"), stats.activeByType.map { it.warningType })
    }

    @Test
    fun activeTotal_countsOnlyCurrentTypes() {
        assertEquals(7, stats.activeTotal)
    }

    @Test
    fun missingByType_isEmpty() {
        val empty = WarningStatsResponse(totalTrips = 0, totalWarnings = 0, byType = null)
        assertEquals(0, empty.activeTotal)
        assertEquals(emptyList<WarningTypeStat>(), empty.activeByType)
    }
}
