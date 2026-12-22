package com.example.drivingassistant.ui.history

import com.example.drivingassistant.data.local.VehicleProfile
import com.example.drivingassistant.testing.trip
import org.junit.Assert.assertEquals
import org.junit.Test

class VehicleFilterTest {

    private val car = VehicleProfile("a", "Vios", bumperOffsetMeters = 2.0)
    private val truck = VehicleProfile("b", "Tải", bumperOffsetMeters = 2.0)

    /** Xe vừa thêm ở điện thoại khác, máy này chưa đồng bộ, vẫn lọc được theo hành trình. */
    @Test
    fun options_savedFirstThenVehiclesOnlyInTrips() {
        val trips = listOf(
            trip(1, vehicleId = "p", vehicleName = "Xe máy"),
            trip(2, vehicleId = "a", vehicleName = "Vios"),
            trip(3, vehicleId = "p", vehicleName = "Xe máy")
        )

        assertEquals(
            listOf(
                VehicleOption("a", "Vios"),
                VehicleOption("b", "Tải"),
                VehicleOption("p", "Xe máy")
            ),
            vehicleOptions(listOf(car, truck), trips)
        )
    }

    @Test
    fun filter_nullMeansAllVehicles() {
        val trips = listOf(
            trip(1, vehicleId = "a", vehicleName = "Vios"),
            trip(2, vehicleId = "b", vehicleName = "Tải")
        )

        assertEquals(2, filterTripsByVehicle(trips, null).size)
        assertEquals(listOf(2L), filterTripsByVehicle(trips, "b").map { it.id })
    }

    @Test
    fun tripVehicleName_prefersNameOnThisPhone() {
        val saved = listOf(car.copy(name = "Vios mới"))

        assertEquals("Vios mới", tripVehicleName("a", "Vios", saved))
        assertEquals("Tải", tripVehicleName("b", "Tải", saved))
    }
}
