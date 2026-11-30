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
    fun editingCameraHeightClearsHorizon() {
        // Đường chân trời tính từ chiều cao camera lúc hiệu chỉnh, đổi chiều cao thì không còn đúng
        val edited = calibrated.edited("Vios", 1.25, 2.1)

        assertEquals(1.25, edited.cameraHeightMeters!!, 1e-9)
        assertNull(edited.horizonOffsetPx)
        assertFalse(edited.isCalibrated)
    }

    @Test
    fun editingNameOrBumperKeepsHorizon() {
        val edited = calibrated.edited("  Vios trắng ", 1.3, 2.3)

        assertEquals("Vios trắng", edited.name)
        assertEquals(2.3, edited.bumperOffsetMeters, 1e-9)
        assertTrue(edited.isCalibrated)
    }

    @Test
    fun withGeometryStoresAndClearsCalibration() {
        val fresh = calibrated.copy(horizonOffsetPx = null, horizonLandscape = null)

        val saved = fresh.withGeometry(CameraGeometry(1.3, 12.0, true))
        assertNotNull(saved.cameraGeometry)
        assertEquals(12.0, saved.horizonOffsetPx!!, 1e-9)

        val cleared = saved.withGeometry(null)
        assertNull(cleared.cameraGeometry)
        // Xoá hiệu chỉnh không xoá chiều cao camera người dùng đã nhập
        assertEquals(1.3, cleared.cameraHeightMeters!!, 1e-9)
    }

    @Test
    fun validateInput() {
        assertNull(VehicleProfile.validate("Vios", 1.3, false, 2.0))
        assertNull(VehicleProfile.validate("Vios", null, true, 2.0))

        assertEquals("Vui lòng nhập tên xe", VehicleProfile.validate("  ", 1.3, false, 2.0))
        assertNotNull(VehicleProfile.validate("Vios", null, false, 2.0)) // nhập chữ ở ô chiều cao
        assertNotNull(VehicleProfile.validate("Vios", 0.2, false, 2.0))
        assertNotNull(VehicleProfile.validate("Vios", 1.3, false, null))
        assertNotNull(VehicleProfile.validate("Vios", 1.3, false, 6.0))
        assertNotNull(VehicleProfile.validate("x".repeat(41), 1.3, false, 2.0))
    }

    @Test
    fun editingReferenceHeightClearsHorizon() {
        // Đường chân trời tính từ chiều cao xe mẫu lúc hiệu chỉnh
        val withReference = calibrated.copy(referenceHeightMeters = 1.5)

        assertTrue(withReference.edited("Vios", 1.3, 2.1, 1.5).isCalibrated)

        val edited = withReference.edited("Vios", 1.3, 2.1, 1.45)
        assertEquals(1.45, edited.referenceHeightMeters!!, 1e-9)
        assertFalse(edited.isCalibrated)
    }

    @Test
    fun validateReferenceHeight() {
        assertNull(VehicleProfile.validate("Vios", 1.3, false, 2.0, null, true))
        assertNull(VehicleProfile.validate("Vios", 1.3, false, 2.0, 1.5, false))

        assertNotNull(VehicleProfile.validate("Vios", 1.3, false, 2.0, null, false)) // nhập chữ
        assertNotNull(VehicleProfile.validate("Vios", 1.3, false, 2.0, 0.3, false))
        assertNotNull(VehicleProfile.validate("Vios", 1.3, false, 2.0, 6.0, false))
    }

    @Test
    fun parseMetersAcceptsComma() {
        assertEquals(1.3, VehicleProfile.parseMeters(" 1,3 ")!!, 1e-9)
        assertEquals(2.0, VehicleProfile.parseMeters("2")!!, 1e-9)
        assertNull(VehicleProfile.parseMeters("abc"))
    }
}
