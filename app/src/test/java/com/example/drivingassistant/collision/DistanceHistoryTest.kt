package com.example.drivingassistant.collision

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DistanceHistoryTest {

    @Test
    fun approachingAtConstantSpeedGivesTtc() {
        val history = DistanceHistory()
        var state = MotionState()

        // Tiến lại gần 5 m/s từ 20 m, 10 khung hình / giây, trong 1 giây
        for (i in 0..10) {
            state = history.update(i * 100L, 20.0 - 0.5 * i)
        }

        assertEquals(TtcStatus.VALID, state.ttcStatus)
        assertEquals(5.0, state.closingSpeedMps!!, 0.05)
        assertEquals(state.distanceMeters!! / state.closingSpeedMps!!, state.ttcSeconds!!, 1e-9)
        // EMA trễ một chút so với 15 m thật
        assertEquals(15.0, state.distanceMeters!!, 1.0)
    }

    @Test
    fun droppedFramesUseRealTimestamps() {
        val history = DistanceHistory()
        var state = MotionState()

        // Cũng 5 m/s nhưng khung hình cách nhau không đều
        listOf(0L, 90L, 250L, 300L, 520L, 600L, 830L).forEach { t ->
            state = history.update(t, 20.0 - 5.0 * t / 1000.0)
        }

        assertEquals(TtcStatus.VALID, state.ttcStatus)
        assertEquals(5.0, state.closingSpeedMps!!, 0.05)
    }

    @Test
    fun steadyOrRecedingObjectHasNoTtc() {
        val steady = DistanceHistory()
        val receding = DistanceHistory()

        var steadyState = MotionState()
        var recedingState = MotionState()

        for (i in 0..10) {
            steadyState = steady.update(i * 100L, 12.0)
            recedingState = receding.update(i * 100L, 12.0 + 0.3 * i)
        }

        assertEquals(TtcStatus.NOT_APPROACHING, steadyState.ttcStatus)
        assertNull(steadyState.ttcSeconds)
        assertEquals(TtcStatus.NOT_APPROACHING, recedingState.ttcStatus)
        assertNull(recedingState.ttcSeconds)
    }

    @Test
    fun needsEnoughHistoryBeforeTtc() {
        val history = DistanceHistory()

        assertEquals(TtcStatus.INSUFFICIENT_HISTORY, history.update(0L, 20.0).ttcStatus)
        assertEquals(TtcStatus.INSUFFICIENT_HISTORY, history.update(100L, 19.5).ttcStatus)
        assertEquals(TtcStatus.INSUFFICIENT_HISTORY, history.update(200L, 19.0).ttcStatus)
        // 4 mẫu nhưng mới 300 ms
        assertEquals(TtcStatus.INSUFFICIENT_HISTORY, history.update(300L, 18.5).ttcStatus)
    }

    @Test
    fun longGapResetsHistory() {
        val history = DistanceHistory()

        for (i in 0..10) {
            history.update(i * 100L, 20.0 - 0.5 * i)
        }

        // Mất mẫu 1 giây rồi thấy lại: không dùng chuỗi cũ để tính TTC
        val state = history.update(2000L, 14.0)

        assertEquals(TtcStatus.INSUFFICIENT_HISTORY, state.ttcStatus)
        assertEquals(14.0, state.distanceMeters!!, 1e-9)
    }

    @Test
    fun singleOutlierIsIgnored() {
        val history = DistanceHistory()

        for (i in 0..5) {
            history.update(i * 100L, 10.0)
        }

        // 1 khung hình đo nhầm 30 m
        val state = history.update(600L, 30.0)

        assertEquals(10.0, state.distanceMeters!!, 1e-9)
    }

    @Test
    fun repeatedOutliersRestartAtNewDistance() {
        val history = DistanceHistory()

        for (i in 0..5) {
            history.update(i * 100L, 10.0)
        }

        history.update(600L, 30.0)
        history.update(700L, 30.0)
        val state = history.update(800L, 30.0)

        assertEquals(30.0, state.distanceMeters!!, 1e-9)
        assertEquals(TtcStatus.INSUFFICIENT_HISTORY, state.ttcStatus)
    }

    @Test
    fun noMeasurementMeansNoDistance() {
        val state = DistanceHistory().update(0L, null)

        assertEquals(TtcStatus.NO_DISTANCE, state.ttcStatus)
        assertNull(state.distanceMeters)
    }

    @Test
    fun rescaleKeepsTtcAndScalesDistance() {
        val history = DistanceHistory()
        var state = MotionState()

        for (i in 0..10) {
            state = history.update(i * 100L, 20.0 - 0.5 * i)
        }

        val before = state

        // H của đối tượng đổi từ 1,65 m sang 1,1 m: mọi khoảng cách cũ nhân 2/3
        history.rescale(1.1 / 1.65)
        val after = history.state

        assertEquals(before.distanceMeters!! * 1.1 / 1.65, after.distanceMeters!!, 1e-9)
        assertEquals(before.closingSpeedMps!! * 1.1 / 1.65, after.closingSpeedMps!!, 1e-9)
        assertEquals(before.ttcSeconds!!, after.ttcSeconds!!, 1e-9)

        // Mẫu tiếp theo theo H mới nối liền chuỗi cũ, tốc độ tiếp cận không nhảy
        val next = history.update(1100L, (20.0 - 0.5 * 11) * 1.1 / 1.65)
        assertEquals(5.0 * 1.1 / 1.65, next.closingSpeedMps!!, 0.05)
    }
}
