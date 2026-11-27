package com.example.drivingassistant.collision

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DistanceEstimatorTest {

    @Test
    fun pinholeDistanceMatchesFormula() {
        // h = 0.1 × 480 = 48 px, d = 500 × 1.5 / 48 = 15.625 m
        val box = NormBox(0.45f, 0.5f, 0.55f, 0.6f)

        val distance =
            DistanceEstimator.distanceMeters(box, FRAME_H, 1.5, FOCAL_PX)!!

        assertEquals(15.625, distance, 1e-3)
    }

    @Test
    fun boxCutAtFrameEdgeHasNoDistance() {
        val touchesBottom = NormBox(0.3f, 0.6f, 0.7f, 1.0f)
        val touchesTop = NormBox(0.3f, 0.0f, 0.7f, 0.5f)

        assertNull(DistanceEstimator.distanceMeters(touchesBottom, FRAME_H, 1.5, FOCAL_PX))
        assertNull(DistanceEstimator.distanceMeters(touchesTop, FRAME_H, 1.5, FOCAL_PX))
    }

    @Test
    fun tinyOrTooFarBoxHasNoDistance() {
        // 3 px
        val tiny = NormBox(0.5f, 0.5f, 0.51f, 0.50625f)

        assertNull(DistanceEstimator.distanceMeters(tiny, FRAME_H, 1.5, FOCAL_PX))
    }

    @Test
    fun calibrationRoundTripGivesKnownDistance() {
        val box = NormBox(0.45f, 0.5f, 0.55f, 0.58f)
        val boxHeightPx = box.height.toDouble() * FRAME_H

        val focal =
            DistanceEstimator.focalFromKnownDistance(
                knownDistanceMeters = 10.0,
                boxHeightPx = boxHeightPx,
                realHeightMeters = VehicleClass.CAR.realHeightMeters
            )

        val distance =
            DistanceEstimator.distanceMeters(box, FRAME_H, VehicleClass.CAR.realHeightMeters, focal)!!

        assertEquals(10.0, distance, 1e-6)
    }

    @Test
    fun defaultFocalIsMarkedUncalibrated() {
        val default = DistanceEstimator.focal(null, null, 640)
        val calibrated = DistanceEstimator.focal(null, 512.0, 640)

        assertFalse(default.calibrated)
        assertEquals(FocalSource.ESTIMATED, default.source)
        assertEquals(480.0, default.pixels, 1e-9)
        assertTrue(calibrated.calibrated)
        assertEquals(FocalSource.CALIBRATED, calibrated.source)
        assertEquals(512.0, calibrated.pixels, 1e-9)
    }

    @Test
    fun deviceFocalTakesPriorityOverCalibration() {
        val focal = DistanceEstimator.focal(530.0, 3000.0, 640)

        assertEquals(FocalSource.DEVICE, focal.source)
        assertEquals(530.0, focal.pixels, 1e-9)
    }

    @Test(expected = IllegalArgumentException::class)
    fun calibrationRejectsZeroDistance() {
        DistanceEstimator.focalFromKnownDistance(0.0, 40.0, 1.5)
    }
}
