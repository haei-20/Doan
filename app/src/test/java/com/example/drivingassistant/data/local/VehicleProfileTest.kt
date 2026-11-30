package com.example.drivingassistant.data.local

import com.example.drivingassistant.collision.CameraGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleProfileTest {

    private val vehicle = VehicleProfile(
        id = "v1",
        name = "Vios",
        bumperOffsetMeters = 2.1
    )

    private val calibrated = vehicle.copy(
        cameraHeightMeters = 1.3,
        referenceHeightMeters = 1.5,
        horizonOffsetPx = -40.0,
        horizonLandscape = true
    )

    @Test
    fun editedTrimsNameAndUpdatesBumper() {
        val edited = vehicle.edited("  Vios trắng ", 2.3, null, null)

        assertEquals("v1", edited.id)
        assertEquals("Vios trắng", edited.name)
        assertEquals(2.3, edited.bumperOffsetMeters, 1e-9)
    }

    @Test
    fun geometryNeedsHeightAndHorizon() {
        assertEquals(CameraGeometry(1.3, -40.0, true), calibrated.cameraGeometry)

        assertNull(calibrated.copy(cameraHeightMeters = null).cameraGeometry)
        assertNull(calibrated.copy(horizonOffsetPx = null).cameraGeometry)
        assertNull(calibrated.copy(horizonLandscape = null).cameraGeometry)
    }

    @Test
    fun calibrationStatus() {
        assertEquals(CalibrationStatus.MISSING_CAMERA_HEIGHT, vehicle.calibration)
        assertEquals(
            CalibrationStatus.NOT_CALIBRATED,
            vehicle.copy(cameraHeightMeters = 1.3).calibration
        )
        assertEquals(CalibrationStatus.CALIBRATED, calibrated.calibration)
    }

    /** Đường chân trời tính từ hai chiều cao lúc hiệu chỉnh, đổi một trong hai thì hết đúng. */
    @Test
    fun editingHeightsClearsHorizon() {
        val camera = calibrated.edited("Vios", 2.1, 1.25, 1.5)
        assertEquals(1.25, camera.cameraHeightMeters!!, 1e-9)
        assertEquals(CalibrationStatus.NOT_CALIBRATED, camera.calibration)

        val reference = calibrated.edited("Vios", 2.1, 1.3, 1.45)
        assertEquals(1.45, reference.referenceHeightMeters!!, 1e-9)
        assertEquals(CalibrationStatus.NOT_CALIBRATED, reference.calibration)

        val blank = calibrated.edited("Vios", 2.1, 1.3, null)
        assertNull(blank.referenceHeightMeters)
        assertEquals(CalibrationStatus.NOT_CALIBRATED, blank.calibration)
    }

    @Test
    fun editingNameOrBumperKeepsHorizon() {
        val edited = calibrated.edited("Vios trắng", 2.3, 1.3, 1.5)

        assertEquals(calibrated.cameraGeometry, edited.cameraGeometry)
        assertEquals(CalibrationStatus.CALIBRATED, edited.calibration)
    }

    @Test
    fun recalibrationIsOnlyAskedForCalibratedVehicle() {
        assertFalse(calibrated.needsRecalibration(1.3, 1.5))
        assertTrue(calibrated.needsRecalibration(1.25, 1.5))
        assertTrue(calibrated.needsRecalibration(1.3, null))

        assertFalse(vehicle.needsRecalibration(1.25, 1.5))
    }

    @Test
    fun withGeometryStoresAndClearsCalibration() {
        val saved = vehicle.withGeometry(CameraGeometry(1.2, 12.0, true))
        assertEquals(CameraGeometry(1.2, 12.0, true), saved.cameraGeometry)

        val cleared = saved.withGeometry(null)
        assertEquals(CalibrationStatus.NOT_CALIBRATED, cleared.calibration)
        // Xoá hiệu chỉnh không xoá chiều cao camera người dùng đã nhập
        assertEquals(1.2, cleared.cameraHeightMeters!!, 1e-9)
    }

    @Test
    fun validateInput() {
        assertNull(VehicleProfile.validate("Vios", 2.0))
        assertNull(VehicleProfile.validate("Vios", 0.0))

        assertEquals("Vui lòng nhập tên xe", VehicleProfile.validate("  ", 2.0))
        assertNotNull(VehicleProfile.validate("Vios", null)) // nhập chữ ở ô mũi xe
        assertNotNull(VehicleProfile.validate("Vios", -1.0))
        assertNotNull(VehicleProfile.validate("Vios", 6.0))
        assertNotNull(VehicleProfile.validate("x".repeat(41), 2.0))
    }

    @Test
    fun validateHeights() {
        assertNull(VehicleProfile.validate("Vios", 2.0, 1.3, 1.5))
        assertNull(VehicleProfile.validate("Vios", 2.0, null, null))
        assertNull(VehicleProfile.validate("Vios", 2.0, 0.5, 0.8))
        assertNull(VehicleProfile.validate("Vios", 2.0, 3.0, 4.5))

        val camera = "Chiều cao camera từ 0,5 đến 3 m, hoặc để trống"
        assertEquals(camera, VehicleProfile.validate("Vios", 2.0, 0.49))
        assertEquals(camera, VehicleProfile.validate("Vios", 2.0, 3.01))
        assertEquals(camera, VehicleProfile.validate("Vios", 2.0, Double.NaN))

        val reference = "Chiều cao xe mẫu từ 0,8 đến 4,5 m, hoặc để trống"
        assertEquals(reference, VehicleProfile.validate("Vios", 2.0, 1.3, 0.79))
        assertEquals(reference, VehicleProfile.validate("Vios", 2.0, 1.3, 4.51))
        assertEquals(reference, VehicleProfile.validate("Vios", 2.0, 1.3, Double.NaN))
    }

    @Test
    fun parseMetersAcceptsComma() {
        assertEquals(1.3, VehicleProfile.parseMeters(" 1,3 ")!!, 1e-9)
        assertEquals(2.0, VehicleProfile.parseMeters("2")!!, 1e-9)
        assertNull(VehicleProfile.parseMeters("abc"))
    }

    @Test
    fun parseOptionalMeters() {
        assertNull(VehicleProfile.parseOptionalMeters("  "))
        assertEquals(1.3, VehicleProfile.parseOptionalMeters("1,3")!!, 0.0)
        assertEquals(1.35, VehicleProfile.parseOptionalMeters("1.346")!!, 0.0)
        assertTrue(VehicleProfile.parseOptionalMeters("abc")!!.isNaN())
    }
}
