package com.example.drivingassistant.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GpsDataTest {

    private val good =
        GpsData(
            speedKmh = 40f,
            accuracyMeters = 5f,
            status = GpsStatus.GOOD,
            fixElapsedMs = 10_000L,
            hasSpeed = true
        )

    @Test
    fun freshGoodFixIsTrusted() {
        assertEquals(40f, good.trustedSpeedKmh(nowElapsedMs = 12_000L)!!, 0f)
    }

    @Test
    fun staleFixIsNotTrusted() {
        // Mất tín hiệu: tốc độ cũ còn giữ nhưng đã quá 3 s
        assertNull(good.trustedSpeedKmh(nowElapsedMs = 13_500L))
    }

    @Test
    fun weakOrSpeedlessFixIsNotTrusted() {
        assertNull(good.copy(status = GpsStatus.WEAK).trustedSpeedKmh(11_000L))
        assertNull(good.copy(hasSpeed = false).trustedSpeedKmh(11_000L))
        assertNull(GpsData().trustedSpeedKmh(11_000L))
    }
}
