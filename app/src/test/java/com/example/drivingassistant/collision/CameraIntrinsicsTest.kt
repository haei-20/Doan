package com.example.drivingassistant.collision

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CameraIntrinsicsTest {

    // Cảm biến 4032 × 3024, 5,6 × 4,2 mm (1,389 µm/pixel), ống kính 4,7 mm
    private val intrinsics =
        CameraIntrinsics(
            focalLengthMm = 4.7,
            sensorWidthMm = 5.6,
            sensorHeightMm = 4.2,
            pixelArrayWidth = 4032,
            pixelArrayHeight = 3024,
            activeWidth = 4032,
            activeHeight = 3024
        )

    // f trên cảm biến = 4,7 / (5,6 / 4032) = 3384 px
    private val sensorFocalPx = 4.7 * 4032 / 5.6

    @Test
    fun scalesFocalToSameAspectImage() {
        assertEquals(sensorFocalPx * 640 / 4032, intrinsics.focalPx(640, 480)!!, 1e-6)
    }

    @Test
    fun rotatedImageGivesSameFocal() {
        assertEquals(intrinsics.focalPx(640, 480)!!, intrinsics.focalPx(480, 640)!!, 1e-9)
    }

    @Test
    fun widerImageIsCroppedVerticallyAndKeepsWidthScale() {
        // 16:9 lấy hết chiều ngang của cảm biến 4:3, cắt bớt chiều dọc
        assertEquals(sensorFocalPx * 1280 / 4032, intrinsics.focalPx(1280, 720)!!, 1e-6)
    }

    @Test
    fun implausibleOrMissingValuesGiveNull() {
        assertNull(intrinsics.copy(focalLengthMm = 0.0).focalPx(640, 480))
        // Máy báo sai tiêu cự gấp 10 lần
        assertNull(intrinsics.copy(focalLengthMm = 47.0).focalPx(640, 480))
    }
}
