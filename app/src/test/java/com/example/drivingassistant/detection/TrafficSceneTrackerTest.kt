package com.example.drivingassistant.detection

import android.graphics.RectF
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
    private fun TrafficSceneTracker.feed(vararg labels: String): TrafficSceneState {
        now += 100
        return update(frame(*labels), now)
    }

    @Test
    fun confirmsSignAfterConsecutiveFrames() {
        val tracker = TrafficSceneTracker()

        assertTrue(tracker.feed("P.127*60").currentSigns.isEmpty())

        val confirmed = tracker.feed("P.127*60")
        assertEquals(listOf("P.127*60"), confirmed.currentSigns.map { it.label })
        assertEquals(listOf("P.127*60"), confirmed.newSigns.map { it.label })

        // Khuất biển thì vẫn giữ thẻ một lúc, nhưng không báo là biển mới nữa
        val hidden = tracker.feed()
        assertEquals(listOf("P.127*60"), hidden.currentSigns.map { it.label })
        assertTrue(hidden.newSigns.isEmpty())
    }

    @Test
    fun confirmsLightColorAndClearsAfterHold() {
        val tracker = TrafficSceneTracker(lightHoldMs = 1500L)

        assertNull(tracker.feed("light_red").lightColor)
        assertEquals(TrafficLightColor.RED, tracker.feed("light_red").lightColor)

        now += 2000
        assertNull(tracker.feed().lightColor)
    }
}
