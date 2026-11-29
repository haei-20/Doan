package com.example.drivingassistant.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class VehicleProfileTest {

    private val vehicle = VehicleProfile(
        id = "v1",
        name = "Vios",
        bumperOffsetMeters = 2.1
    )

    @Test
    fun editedTrimsNameAndUpdatesBumper() {
        val edited = vehicle.edited("  Vios trắng ", 2.3)

        assertEquals("v1", edited.id)
        assertEquals("Vios trắng", edited.name)
        assertEquals(2.3, edited.bumperOffsetMeters, 1e-9)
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
    fun parseMetersAcceptsComma() {
        assertEquals(1.3, VehicleProfile.parseMeters(" 1,3 ")!!, 1e-9)
        assertEquals(2.0, VehicleProfile.parseMeters("2")!!, 1e-9)
        assertNull(VehicleProfile.parseMeters("abc"))
    }
}
