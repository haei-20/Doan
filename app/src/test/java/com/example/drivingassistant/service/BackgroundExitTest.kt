package com.example.drivingassistant.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundExitTest {

    private val exit =
        BackgroundExit(
            leftAtMs = 10_000L,
            exitedAt = "2026-12-22T08:00:00+07:00",
            stats = TripStats(3.2, 600_000L, 19.2, 45.0)
        )

    @Test
    fun returningWithinOneMinuteContinuesTrip() {
        assertFalse(exit.isExpired(10_000L))
        assertFalse(exit.isExpired(69_999L))
    }

    @Test
    fun afterOneMinuteTripEnds() {
        assertTrue(exit.isExpired(70_000L))
        assertTrue(exit.isExpired(3_600_000L))
    }
}
