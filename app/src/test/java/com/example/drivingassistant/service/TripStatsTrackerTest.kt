package com.example.drivingassistant.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TripStatsTrackerTest {

    // 1 độ vĩ độ ~ 111,195 km theo bán kính 6371 km
    private val metersPerDegreeLat = 111_195.0

    @Test
    fun haversineMatchesKnownDistance() {
        val meters =
            TripStatsTracker.haversineMeters(21.0, 105.8, 21.01, 105.8)

        assertEquals(0.01 * metersPerDegreeLat, meters, 1.0)
    }

    @Test
    fun accumulatesDistanceWhileMoving() {
        val tracker = TripStatsTracker(startTimeMs = 0L)

        // Đi thẳng lên phía bắc 10 đoạn x 0.0001 độ (~11 m), mỗi giây 1 điểm (~40 km/h)
        for (i in 0..10) {
            tracker.onLocation(
                latitude = 21.0 + i * 0.0001,
                longitude = 105.8,
                speedKmh = 40f,
                accuracyMeters = 5f,
                timestampMs = i * 1000L
            )
        }

        val stats = tracker.stats(nowMs = 10_000L)

        assertEquals(10 * 0.0001 * metersPerDegreeLat / 1000.0, stats.distanceKm, 0.001)
        assertEquals(40.0, stats.maxSpeedKmh!!, 0.01)
        // ~111 m trong 10 s ~ 40 km/h
        assertEquals(40.0, stats.averageSpeedKmh!!, 1.0)
    }

    @Test
    fun ignoresDriftWhenStopped() {
        val tracker = TripStatsTracker(startTimeMs = 0L)

        // Đứng yên, vị trí GPS trôi qua lại vài mét
        for (i in 0..20) {
            tracker.onLocation(
                latitude = 21.0 + (i % 2) * 0.00003,
                longitude = 105.8,
                speedKmh = 0.5f,
                accuracyMeters = 8f,
                timestampMs = i * 1000L
            )
        }

        val stats = tracker.stats(nowMs = 20_000L)

        assertEquals(0.0, stats.distanceKm, 0.0)
        assertNull(stats.averageSpeedKmh)
    }

    @Test
    fun ignoresInaccurateFixesAndJumps() {
        val tracker = TripStatsTracker(startTimeMs = 0L)

        tracker.onLocation(21.0, 105.8, 30f, 5f, 0L)

        // Sai số 80 m -> bỏ, kể cả tốc độ
        tracker.onLocation(21.001, 105.8, 150f, 80f, 1000L)

        // Nhảy ~1,1 km trong 1 s (~4000 km/h) -> không cộng quãng đường
        tracker.onLocation(21.01, 105.8, 30f, 5f, 2000L)

        // Đoạn bình thường sau cú nhảy vẫn được cộng (~11 m)
        tracker.onLocation(21.0101, 105.8, 30f, 5f, 3000L)

        val stats = tracker.stats(nowMs = 3000L)

        assertEquals(0.0001 * metersPerDegreeLat / 1000.0, stats.distanceKm, 0.001)
        assertEquals(30.0, stats.maxSpeedKmh!!, 0.01)
    }

    @Test
    fun emptyTripHasNoSpeeds() {
        val stats = TripStatsTracker(startTimeMs = 1000L).stats(nowMs = 61_000L)

        assertEquals(0.0, stats.distanceKm, 0.0)
        assertEquals(60_000L, stats.durationMs)
        assertNull(stats.averageSpeedKmh)
        assertNull(stats.maxSpeedKmh)
    }
}
