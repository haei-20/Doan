package com.example.drivingassistant

import com.example.drivingassistant.detection.DistanceDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class DistanceDetectorNamesTest {

    @Test
    fun parsesUltralyticsNamesMetadata() {
        val raw =
            "{0: 'Pedestrian', 1: 'Car', 2: 'Van', 3: 'Truck', " +
                    "4: 'Person_sitting', 5: 'Cyclist', 6: 'Tram'}"

        assertEquals(
            listOf("Pedestrian", "Car", "Van", "Truck", "Person_sitting", "Cyclist", "Tram"),
            DistanceDetector.parseNames(raw)
        )
    }

    @Test
    fun rejectsMissingOrGappedIds() {
        assertThrows(IllegalArgumentException::class.java) {
            DistanceDetector.parseNames("{}")
        }

        assertThrows(IllegalArgumentException::class.java) {
            DistanceDetector.parseNames("{0: 'Car', 2: 'Truck'}")
        }
    }
}
