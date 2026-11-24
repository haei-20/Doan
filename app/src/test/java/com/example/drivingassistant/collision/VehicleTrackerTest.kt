package com.example.drivingassistant.collision

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleTrackerTest {

    private val car = detection(boxAt(15.0))

    @Test
    fun sameObjectKeepsTrackIdAndConfirmsAfterThreeHits() {
        val tracker = VehicleTracker()

        // Track là object dùng lại giữa các khung hình: đọc trạng thái ngay sau mỗi lần update
        val first = tracker.update(listOf(car), 0L).visible.single()
        val id = first.id
        assertFalse(first.confirmed)

        assertFalse(tracker.update(listOf(car), 100L).visible.single().confirmed)

        val third = tracker.update(listOf(car), 200L).visible.single()
        assertEquals(id, third.id)
        assertTrue(third.confirmed)

        // Đã xác nhận thì giữ nguyên, cùng ID
        val fourth = tracker.update(listOf(car), 300L).visible.single()
        assertEquals(id, fourth.id)
        assertTrue(fourth.confirmed)
    }

    @Test
    fun separateObjectsGetSeparateIds() {
        val tracker = VehicleTracker()

        val left = detection(boxAt(15.0, centerX = 0.2f))
        val right = detection(boxAt(15.0, centerX = 0.8f))

        val ids = tracker.update(listOf(left, right), 0L).visible.map { it.id }

        assertEquals(2, ids.toSet().size)
    }

    @Test
    fun trackLostTooLongIsDroppedAndReappearsWithNewId() {
        val tracker = VehicleTracker()

        val id = tracker.update(listOf(car), 0L).visible.single().id

        // Mất 600 ms: vẫn cùng ID
        tracker.update(emptyList(), 300L)
        assertEquals(id, tracker.update(listOf(car), 600L).visible.single().id)

        // Mất hơn 1 giây: bị xoá, thấy lại là xe mới
        tracker.update(emptyList(), 1700L)
        assertEquals(0, tracker.trackCount)
        assertNotEquals(id, tracker.update(listOf(car), 1800L).visible.single().id)
    }

    @Test
    fun labelFlipBetweenCarAndTruckKeepsTrack() {
        val tracker = VehicleTracker()

        val box = boxAt(15.0)

        val id = tracker.update(listOf(detection(box, VehicleClass.CAR, 0.9f)), 0L).visible.single().id
        tracker.update(listOf(detection(box, VehicleClass.CAR, 0.9f)), 100L)

        val track =
            tracker.update(listOf(detection(box, VehicleClass.TRUCK, 0.5f)), 200L).visible.single()

        assertEquals(id, track.id)
        // Lớp của track theo tổng confidence: vẫn là ô tô
        assertEquals(VehicleClass.CAR, track.vehicleClass)
    }

    @Test
    fun personIsNotMergedIntoOverlappingCar() {
        val tracker = VehicleTracker()

        val box = boxAt(15.0)

        tracker.update(listOf(detection(box, VehicleClass.CAR)), 0L)

        val result =
            tracker.update(listOf(detection(box, VehicleClass.PERSON)), 100L)

        assertEquals(VehicleClass.PERSON, result.visible.single().vehicleClass)
        assertEquals(2, tracker.trackCount)
    }

    @Test
    fun approachingCarKeepsIdAt10Fps() {
        val tracker = VehicleTracker()

        val ids =
            (0..10).map { i ->
                tracker.update(listOf(detection(boxAt(20.0 - 0.5 * i))), i * 100L).visible.single().id
            }

        assertEquals(1, ids.toSet().size)
    }
}
