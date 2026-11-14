package com.example.drivingassistant.collision

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalibrationMeasurementTest {

    private fun box(height: Float, bottom: Float = 0.8f) =
        NormBox(0.4f, bottom - height, 0.6f, bottom)

    @Test
    fun emptyHasNoSample() {
        assertEquals(HeightMeasurement.NoSample, BoxHeightAverager().measure())
    }

    @Test
    fun averagesHeightInPixels() {
        val averager = BoxHeightAverager()

        averager.add(1, box(0.2f), 500)
        averager.add(1, box(0.3f), 500)

        val result = averager.measure() as HeightMeasurement.Height

        assertEquals(125.0, result.averagePx, 1e-3)
        assertEquals(2, result.frames)
        // Đáy hộp ở y = 0,8 của khung cao 500 px
        assertEquals(400.0, result.averageBottomPx, 1e-3)
    }

    @Test
    fun keepsOnlyLastFrames() {
        val averager = BoxHeightAverager(maxFrames = 3)

        averager.add(1, box(0.1f), 1000)
        repeat(3) { averager.add(1, box(0.2f), 1000) }

        val result = averager.measure() as HeightMeasurement.Height

        assertEquals(3, result.frames)
        assertEquals(200.0, result.averagePx, 1e-3)
    }

    @Test
    fun newTrackRestarts() {
        val averager = BoxHeightAverager()

        averager.add(1, box(0.1f), 1000)
        averager.add(2, box(0.2f), 1000)

        val result = averager.measure() as HeightMeasurement.Height

        assertEquals(2, averager.trackId)
        assertEquals(1, result.frames)
        assertEquals(200.0, result.averagePx, 1e-3)
    }

    @Test
    fun cutOffAtBottomOrTopIsRefused() {
        val bottomCut = BoxHeightAverager()
        bottomCut.add(1, box(0.3f, bottom = 1.0f), 500)
        assertEquals(HeightMeasurement.CutOff, bottomCut.measure())

        val topCut = BoxHeightAverager()
        topCut.add(1, NormBox(0.4f, 0f, 0.6f, 0.3f), 500)
        assertEquals(HeightMeasurement.CutOff, topCut.measure())
    }

    @Test
    fun cutOffClearsOnceEdgeFramesLeaveWindow() {
        val averager = BoxHeightAverager(maxFrames = 2)

        averager.add(1, box(0.3f, bottom = 1.0f), 500)
        averager.add(1, box(0.3f), 500)
        assertEquals(HeightMeasurement.CutOff, averager.measure())

        averager.add(1, box(0.3f), 500)
        assertTrue(averager.measure() is HeightMeasurement.Height)
    }

    @Test
    fun resetClearsEverything() {
        val averager = BoxHeightAverager()
        averager.add(1, box(0.2f), 500)
        averager.reset()

        assertNull(averager.trackId)
        assertEquals(HeightMeasurement.NoSample, averager.measure())
    }

    private fun obj(id: Int, cls: VehicleClass, height: Float) =
        TrackedObject(id, cls, 0.9f, box(height), false, MotionState())

    @Test
    fun targetPrefersLeadVehicle() {
        val lead = obj(1, VehicleClass.CAR, 0.1f)
        val state =
            CollisionSceneState(
                objects = listOf(lead, obj(2, VehicleClass.TRUCK, 0.5f)),
                leadVehicle = lead
            )

        assertEquals(1, selectCalibrationTarget(state)?.trackId)
    }

    @Test
    fun targetFallsBackToTallestVehicleNotPerson() {
        val state =
            CollisionSceneState(
                objects = listOf(
                    obj(1, VehicleClass.PERSON, 0.6f),
                    obj(2, VehicleClass.CAR, 0.2f),
                    obj(3, VehicleClass.BUS, 0.3f)
                )
            )

        assertEquals(3, selectCalibrationTarget(state)?.trackId)
    }

    @Test
    fun noVehicleGivesNoTarget() {
        val state =
            CollisionSceneState(objects = listOf(obj(1, VehicleClass.PERSON, 0.6f)))

        assertNull(selectCalibrationTarget(state))
    }
}
