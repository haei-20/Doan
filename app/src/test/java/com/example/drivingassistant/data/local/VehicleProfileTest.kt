package com.example.drivingassistant.data.local

import com.example.drivingassistant.collision.CameraGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleProfileTest {

    private val calibrated = VehicleProfile(
        id = "v1",
        name = "Vios",
        cameraHeightMeters = 1.3,
        bumperOffsetMeters = 2.1,
        horizonOffsetPx = -40.0,
        horizonLandscape = true
    )

    @Test
    fun cameraGeometryNeedsHeightAndHorizon() {
        assertEquals(CameraGeometry(1.3, -40.0, true), calibrated.cameraGeometry)
        assertTrue(calibrated.isCalibrated)

        assertNull(calibrated.copy(cameraHeightMeters = null).cameraGeometry)
        assertNull(calibrated.copy(horizonOffsetPx = null).cameraGeometry)
        assertNull(calibrated.copy(horizonLandscape = null).cameraGeometry)
    }

    @Test
    fun editingNameOrBumperKeepsCalibration() {
        val edited = calibrated.edited("  Vios trắng ", 2.3)

        assertEquals("Vios trắng", edited.name)
        assertEquals(2.3, edited.bumperOffsetMeters, 1e-9)
        assertTrue(edited.isCalibrated)
    }

    @Test
    fun calibratedStoresHeightsAndHorizon() {
        val fresh = VehicleProfile("v2", "Morning", null, 1.9)
        assertFalse(fresh.isCalibrated)

        val saved = fresh.calibrated(1.25, 1.5, CameraGeometry(1.25, 12.0, true), 900.0, "may-a")

        assertEquals(CameraGeometry(1.25, 12.0, true), saved.cameraGeometry)
        assertEquals(1.5, saved.referenceHeightMeters!!, 1e-9)
        assertEquals(1.9, saved.bumperOffsetMeters, 1e-9)
        assertEquals(900.0, saved.usableFocalPx!!, 1e-9)
        assertEquals("may-a", saved.calibratedDeviceId)
    }

    /** Đường chân trời và tiêu cự chỉ đúng với camera của điện thoại đã hiệu chỉnh. */
    @Test
    fun calibrationFromAnotherPhoneIsNotUsedButKept() {
        val saved = calibrated.copy(calibratedFocalPx = 900.0, calibratedDeviceId = "may-a")

        assertTrue(saved.forDevice("may-a").isCalibrated)

        val elsewhere = saved.forDevice("may-b")
        assertTrue(elsewhere.calibratedElsewhere)
        assertFalse(elsewhere.isCalibrated)
        assertNull(elsewhere.usableFocalPx)

        // Đổi tên trên máy B không làm mất hiệu chỉnh của máy A
        assertEquals(-40.0, elsewhere.edited("Tên mới", 2.0).horizonOffsetPx!!, 1e-9)

        val again = elsewhere.calibrated(1.3, null, CameraGeometry(1.3, 5.0, true), null, "may-b")
        assertTrue(again.isCalibrated)
        assertFalse(again.calibratedElsewhere)
    }

    @Test
    fun withoutCalibrationKeepsEnteredHeights() {
        val cleared = calibrated.copy(referenceHeightMeters = 1.5).withoutCalibration()

        assertNull(cleared.cameraGeometry)
        // Giữ số đã nhập để lần hiệu chỉnh sau điền sẵn
        assertEquals(1.3, cleared.cameraHeightMeters!!, 1e-9)
        assertEquals(1.5, cleared.referenceHeightMeters!!, 1e-9)
    }

    @Test
    fun validateVehicleInput() {
        assertNull(VehicleProfile.validate("Vios", 2.0))

        assertEquals("Vui lòng nhập tên xe", VehicleProfile.validate("  ", 2.0))
        assertNotNull(VehicleProfile.validate("Vios", null))
        assertNotNull(VehicleProfile.validate("Vios", 6.0))
        assertNotNull(VehicleProfile.validate("x".repeat(41), 2.0))
    }

    @Test
    fun validateCalibrationInput() {
        assertNull(VehicleProfile.validateCalibration(1.3, null, true))
        assertNull(VehicleProfile.validateCalibration(1.3, 1.5, false))

        // Chiều cao camera bắt buộc
        assertNotNull(VehicleProfile.validateCalibration(null, null, true))
        assertNotNull(VehicleProfile.validateCalibration(0.2, null, true))

        assertNotNull(VehicleProfile.validateCalibration(1.3, null, false)) // nhập chữ
        assertNotNull(VehicleProfile.validateCalibration(1.3, 0.3, false))
        assertNotNull(VehicleProfile.validateCalibration(1.3, 6.0, false))
    }

    @Test
    fun parseMetersAcceptsComma() {
        assertEquals(1.3, VehicleProfile.parseMeters(" 1,3 ")!!, 1e-9)
        assertEquals(2.0, VehicleProfile.parseMeters("2")!!, 1e-9)
        assertNull(VehicleProfile.parseMeters("abc"))
    }
}
