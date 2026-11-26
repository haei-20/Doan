package com.example.drivingassistant.screen.history

import com.example.drivingassistant.data.local.VehicleProfile
import com.example.drivingassistant.network.TripResponse
import org.junit.Assert.assertEquals
import org.junit.Test

class VehicleFilterTest {

    private val car = VehicleProfile("a", "Vios", cameraHeightMeters = null, bumperOffsetMeters = 2.0)
    private val truck = VehicleProfile("b", "Tải", cameraHeightMeters = null, bumperOffsetMeters = 2.0)

    private fun trip(id: Long, vehicleId: String?, vehicleName: String?, day: Int = 10) = TripResponse(
        id = id,
        startedAt = "2026-11-%02dT08:00:00+07:00".format(day),
        endedAt = null,
        startLatitude = null, startLongitude = null,
        endLatitude = null, endLongitude = null,
        distanceKm = null, averageSpeedKmh = null, maxSpeedKmh = null,
        createdAt = "2026-11-10T08:00:00+07:00",
        vehicleId = vehicleId,
        vehicleName = vehicleName
    )

    @Test
    fun options_savedFirstThenDeletedWithLatestName() {
        val trips = listOf(
            trip(1, "x", "Xe cũ", day = 1),
            trip(2, "x", "Xe cũ đổi tên", day = 5),
            trip(3, "a", "Vios"),
            trip(4, null, null)
        )

        val options = vehicleOptions(listOf(car, truck), trips)

        assertEquals(
            listOf(
                VehicleOption("a", "Vios", deleted = false),
                VehicleOption("b", "Tải", deleted = false),
                VehicleOption("x", "Xe cũ đổi tên", deleted = true)
            ),
            options
        )
        assertEquals("Xe cũ đổi tên (đã xoá)", options[2].label())
    }

    @Test
    fun filter_nullMeansAllVehicles() {
        val trips = listOf(trip(1, "a", "Vios"), trip(2, "b", "Tải"), trip(3, null, null))

        assertEquals(3, filterTripsByVehicle(trips, null).size)
        assertEquals(listOf(2L), filterTripsByVehicle(trips, "b").map { it.id })
    }

    @Test
    fun tripVehicleName_prefersCurrentName() {
        val saved = listOf(car.copy(name = "Vios mới"))

        assertEquals("Vios mới", tripVehicleName("a", "Vios", saved))
        assertEquals("Tải (đã xoá)", tripVehicleName("b", "Tải", saved))
        assertEquals("Xe đã xoá", tripVehicleName("b", null, saved))
        assertEquals(NO_VEHICLE_LABEL, tripVehicleName(null, null, saved))
    }
}
