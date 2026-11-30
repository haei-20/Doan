package com.example.drivingassistant.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class VehicleProfileTest {

    private val vehicle = VehicleProfile(
        id = "v1",
        name = "Vios",
        cameraHeightMeters = 1.3,
        bumperOffsetMeters = 2.1
    )

    @Test
    fun editedTrimsNameAndUpdatesValues() {
        val edited = vehicle.edited("  Vios trắng ", 1.25, 2.3)

        assertEquals("v1", edited.id)
        assertEquals("Vios trắng", edited.name)
        assertEquals(1.25, edited.cameraHeightMeters!!, 1e-9)
        assertEquals(2.3, edited.bumperOffsetMeters, 1e-9)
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
    fun parseMetersAcceptsComma() {
        assertEquals(1.3, VehicleProfile.parseMeters(" 1,3 ")!!, 1e-9)
        assertEquals(2.0, VehicleProfile.parseMeters("2")!!, 1e-9)
        assertNull(VehicleProfile.parseMeters("abc"))
    }
}
