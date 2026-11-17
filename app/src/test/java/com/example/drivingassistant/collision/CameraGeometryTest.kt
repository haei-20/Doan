package com.example.drivingassistant.collision

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraGeometryTest {

    @Test
    fun calibrationRecoversHorizonFromKnownCar() {
        // Ô tô cao 1,5 m ở 10 m, camera cao 1,3 m, chân trời thật ở y = 0,45
        val box = groundBoxAt(10.0, realHeight = 1.5)

        val geometry =
            CameraGeometry.fromCalibration(
                boxBottomPx = box.bottom.toDouble() * FRAME_H,
                boxHeightPx = box.height.toDouble() * FRAME_H,
                frameWidthPx = FRAME_W,
                frameHeightPx = FRAME_H,
                cameraHeightMeters = CAMERA_HEIGHT_M,
                vehicleHeightMeters = 1.5
            )!!

        assertTrue(geometry.landscape)
        assertEquals(HORIZON_Y.toDouble(), geometry.horizonY(FRAME_W, FRAME_H)!!.toDouble(), 1e-4)
    }

    @Test
    fun horizonKeepsPixelOffsetWhenPreviewCropChanges() {
        // Màn lái xe cắt khung thấp hơn màn hiệu chỉnh: chân trời vẫn cách tâm 24 px
        val y = TEST_GEOMETRY.horizonY(FRAME_W, 360)!!

        assertEquals(0.5 - 24.0 / 360.0, y.toDouble(), 1e-4)
    }

    @Test
    fun otherOrientationIsNotUsed() {
        assertNull(TEST_GEOMETRY.horizonY(FRAME_H, FRAME_W))
    }

    @Test
    fun impossibleInputGivesNoGeometry() {
        // Chân trời tính ra trên mép trên khung hình
        assertNull(
            CameraGeometry.fromCalibration(
                boxBottomPx = 100.0,
                boxHeightPx = 60.0,
                frameWidthPx = FRAME_W,
                frameHeightPx = FRAME_H,
                cameraHeightMeters = 2.0,
                vehicleHeightMeters = 1.0
            )
        )
    }
}
