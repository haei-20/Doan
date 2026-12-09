package com.example.drivingassistant.ui.history

import com.example.drivingassistant.data.local.VehicleProfile
import com.example.drivingassistant.data.remote.TripResponse
import org.junit.Assert.assertEquals
import org.junit.Test

class VehicleFilterTest {

    private val car = VehicleProfile("a", "Vios", bumperOffsetMeters = 2.0)
    private val truck = VehicleProfile("b", "Tải", bumperOffsetMeters = 2.0)

    private val thisDevice = "may-nay"

    private fun trip(
        id: Long,
        vehicleId: String?,
        vehicleName: String?,
        day: Int = 10,
        deviceId: String? = thisDevice,
        deviceName: String? = "Máy này"
    ) = TripResponse(
        id = id,
        startedAt = "2026-11-%02dT08:00:00+07:00".format(day),
        endedAt = null,
        startLatitude = null, startLongitude = null,
        endLatitude = null, endLongitude = null,
        distanceKm = null, averageSpeedKmh = null, maxSpeedKmh = null,
        createdAt = "2026-11-10T08:00:00+07:00",
        vehicleId = vehicleId,
        vehicleName = vehicleName,
        deviceId = deviceId,
        deviceName = deviceName
    )

    @Test
    fun options_savedFirstThenOthersWithLatestNames() {
        val trips = listOf(
            trip(1, "x", "Xe cũ", day = 1),
            trip(2, "x", "Xe cũ đổi tên", day = 5),
            trip(3, "a", "Vios"),
            trip(4, null, null),
            trip(5, "p", "Xe máy", day = 2, deviceId = "poco", deviceName = "POCO X8 Pro"),
            trip(6, "p", "Xe máy", day = 6, deviceId = "poco", deviceName = "Máy của Hà"),
            trip(7, "old", "Xe trước đây", day = 3, deviceId = null, deviceName = null)
        )

        val options = vehicleOptions(listOf(car, truck), trips, thisDevice)

        assertEquals(
            listOf(
                VehicleOption("a", "Vios"),
                VehicleOption("b", "Tải"),
                VehicleOption("p", "Xe máy", note = "Máy của Hà"),
                VehicleOption("x", "Xe cũ đổi tên", note = "đã xoá"),
                VehicleOption("old", "Xe trước đây")
            ),
            options
        )
        assertEquals("Xe máy (Máy của Hà)", options[2].label())
        assertEquals("Xe cũ đổi tên (đã xoá)", options[3].label())
        assertEquals("Xe trước đây", options[4].label())
    }

    @Test
    fun filter_nullMeansAllVehicles() {
        val trips = listOf(trip(1, "a", "Vios"), trip(2, "b", "Tải"), trip(3, null, null))

        assertEquals(3, filterTripsByVehicle(trips, null).size)
        assertEquals(listOf(2L), filterTripsByVehicle(trips, "b").map { it.id })
    }

    @Test
    fun tripVehicleName_savedUsesCurrentName() {
        val saved = listOf(car.copy(name = "Vios mới"))

        assertEquals("Vios mới", tripVehicleName("a", "Vios", thisDevice, "Máy này", saved, thisDevice))
        assertEquals(NO_VEHICLE_LABEL, tripVehicleName(null, null, null, null, saved, thisDevice))
    }

    @Test
    fun tripVehicleName_notSaved_dependsOnDevice() {
        val saved = listOf(car)

        // Ghi từ chính máy này mà xe không còn -> đã xoá
        assertEquals("Tải (đã xoá)", tripVehicleName("b", "Tải", thisDevice, "Máy này", saved, thisDevice))

        // Ghi từ máy khác cùng tài khoản -> kèm tên máy đó
        assertEquals("Tải (POCO X8 Pro)", tripVehicleName("b", "Tải", "poco", "POCO X8 Pro", saved, thisDevice))
        assertEquals("Tải (máy khác)", tripVehicleName("b", "Tải", "poco", null, saved, thisDevice))

        // Hành trình cũ không rõ máy -> chỉ tên xe
        assertEquals("Tải", tripVehicleName("b", "Tải", null, null, saved, thisDevice))

        // Không có tên xe
        assertEquals("Xe (đã xoá)", tripVehicleName("b", null, thisDevice, null, saved, thisDevice))
    }
}
