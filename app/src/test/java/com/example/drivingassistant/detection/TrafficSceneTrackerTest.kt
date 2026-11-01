package com.example.drivingassistant.detection

import android.graphics.RectF
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TrafficSceneTrackerTest {

    private fun frame(vararg labels: String) =
        DetectionResult(
            detections = labels.map { Detection(0, it, 0.9f, RectF()) },
            frameWidth = 640,
            frameHeight = 480,
            inferenceTimeMs = 0L
        )

    private var now = 0L

    // Mỗi khung hình cách nhau 100 ms
    private fun TrafficSceneTracker.feed(
        vararg labels: String,
        odometerMeters: Double = 0.0
    ): TrafficSceneState {
        now += 100
        return update(frame(*labels), now, odometerMeters)
    }

    @Test
    fun setsSpeedLimitAfterConfirmedFrames() {
        val tracker = TrafficSceneTracker()

        assertNull(tracker.feed("P.127*60").speedLimitKmh)
        assertEquals(60, tracker.feed("P.127*60").speedLimitKmh)

        // Khuất biển thì vẫn giữ giới hạn
        assertEquals(60, tracker.feed().speedLimitKmh)
    }

    @Test
    fun endOfSpeedLimitSignClearsLimit() {
        for (endSign in listOf("DP.127", "DP.135")) {
            val tracker = TrafficSceneTracker()

            tracker.feed("P.127*60")
            tracker.feed("P.127*60")
            tracker.feed()

            tracker.feed(endSign)
            assertNull(endSign, tracker.feed(endSign).speedLimitKmh)
        }
    }

    @Test
    fun newLimitSeenWithEndSignWins() {
        val tracker = TrafficSceneTracker()

        tracker.feed("P.127*50")
        tracker.feed("P.127*50")

        tracker.feed("DP.127", "P.127*80")
        assertEquals(80, tracker.feed("DP.127", "P.127*80").speedLimitKmh)
    }

    @Test
    fun speedLimitExpiresAfterMaxDistance() {
        val tracker = TrafficSceneTracker(speedLimitMaxDistanceMeters = 2000.0)

        tracker.feed("P.127*60", odometerMeters = 500.0)
        tracker.feed("P.127*60", odometerMeters = 500.0)

        assertEquals(60, tracker.feed(odometerMeters = 2500.0).speedLimitKmh)
        assertNull(tracker.feed(odometerMeters = 2501.0).speedLimitKmh)
    }

    @Test
    fun newLimitResetsDistanceCounter() {
        val tracker = TrafficSceneTracker(speedLimitMaxDistanceMeters = 2000.0)

        tracker.feed("P.127*60", odometerMeters = 0.0)
        tracker.feed("P.127*60", odometerMeters = 0.0)

        // Biển 60 khuất hẳn (hết thời gian giữ) rồi mới gặp biển 40
        now += 10_000
        tracker.feed(odometerMeters = 1500.0)

        tracker.feed("P.127*40", odometerMeters = 1500.0)
        tracker.feed("P.127*40", odometerMeters = 1500.0)

        assertEquals(40, tracker.feed(odometerMeters = 3000.0).speedLimitKmh)
    }
}
