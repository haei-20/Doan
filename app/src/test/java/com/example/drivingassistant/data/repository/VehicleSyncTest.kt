package com.example.drivingassistant.data.repository

import com.example.drivingassistant.collision.CameraGeometry
import com.example.drivingassistant.data.local.AppSettings
import com.example.drivingassistant.data.local.AuthSession
import com.example.drivingassistant.data.local.TripStore
import com.example.drivingassistant.data.remote.TripSession
import com.example.drivingassistant.data.remote.VehicleResponse
import com.example.drivingassistant.testing.FakeApi
import com.example.drivingassistant.testing.MainDispatcherRule
import com.example.drivingassistant.testing.errorResponse
import com.example.drivingassistant.testing.offline
import com.example.drivingassistant.testing.serverError
import com.example.drivingassistant.testing.signIn
import com.example.drivingassistant.testing.testUser
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class VehicleSyncTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val api = FakeApi()

    private var scheduled = 0
    private val repository = VehicleRepository(api, scheduleSync = { scheduled++ })

    private val names get() = AppSettings.vehicles.map { it.name }

    @Before
    fun logIn() = signIn()

    @Test
    fun uploadsLocalChangesOnceAndKeepsActiveVehicle() = runTest {
        api.vehicles["xe-1"] = VehicleResponse("xe-1", "Xe tải", 1.0)
        val vios = repository.addVehicle("Vios", 1.8)
        repository.saveCalibration(1.3, 1.5, CameraGeometry(1.3, -20.0, true), 900.0)

        repository.syncOrLater()
        repository.syncOrLater()

        assertEquals(1, api.calls.count { it == "saveVehicle" })
        assertEquals(-20.0, api.vehicles[vios.id]!!.horizonOffsetPx!!, 1e-9)
        assertEquals(900.0, api.vehicles[vios.id]!!.calibratedFocalPx!!, 1e-9)
        assertEquals(listOf("Xe tải", "Vios"), names)
        assertEquals(vios.id, AppSettings.activeVehicleId)
        assertTrue(AppSettings.activeVehicle!!.isCalibrated)
        assertEquals(0, scheduled)
    }

    @Test
    fun offline_keepsChangeAndSendsLater() = runTest {
        api.error = offline
        repository.addVehicle("Vios", 1.8)

        repository.syncOrLater()

        assertEquals(1, scheduled)
        assertEquals(listOf("Vios"), names)

        api.error = null
        repository.syncOrLater()

        assertEquals(listOf("Vios"), api.vehicles.values.map { it.name })
    }

    /** Xe đã xoá ở điện thoại khác thì biến mất, xe chưa kịp gửi thì còn. */
    @Test
    fun serverListWins_exceptUnsyncedVehicles() = runTest {
        val old = repository.addVehicle("Xe cũ", 1.8)
        repository.syncOrLater()
        api.vehicles.remove(old.id)

        repository.addVehicle("Xe mới", 2.0)
        api.error = offline
        api.failOn = "saveVehicle"
        repository.syncOrLater()
        assertEquals(listOf("Xe cũ", "Xe mới"), names)

        api.error = null
        repository.syncOrLater()

        assertEquals(listOf("Xe mới"), names)
        assertEquals("Xe mới", AppSettings.activeVehicle?.name)
    }

    /** Hai điện thoại cùng thêm xe trùng tên lúc mất mạng: xe gửi sau được đánh số. */
    @Test
    fun nameTakenOnServer_isNumbered() = runTest {
        val vehicle = repository.addVehicle("Vios", 1.8)
        api.saveVehicleErrors += serverError(409, "Bạn đã có xe tên này")

        repository.syncOrLater()

        assertEquals("Vios (2)", api.vehicles[vehicle.id]?.name)
        assertEquals(listOf("Vios (2)"), names)
    }

    /** Mã xe đã thuộc tài khoản khác: đổi mã, hành trình đang giữ mã cũ đổi theo. */
    @Test
    fun idTakenByAnotherAccount_isReplacedEverywhere() = runTest {
        val vehicle = repository.addVehicle("Vios", 1.8)
        TripSession.startTrip(null, "2026-11-10T08:00:00+07:00", vehicle.id)
        api.saveVehicleErrors += serverError(403, "Mã xe đã thuộc tài khoản khác")

        repository.syncOrLater()

        val newId = AppSettings.vehicles.single().id
        assertNotEquals(vehicle.id, newId)
        assertEquals(setOf(newId), api.vehicles.keys)
        assertEquals(newId, AppSettings.activeVehicleId)
        assertEquals(newId, TripStore.active()?.vehicleId)
    }

    /** Xe thuộc tài khoản: đăng nhập tài khoản khác không thấy và không gửi xe của người trước. */
    @Test
    fun switchingAccount_hidesVehicles() = runTest {
        repository.addVehicle("Vios", 1.8)

        AuthSession.clear()
        assertTrue(names.isEmpty())
        assertNull(AppSettings.activeVehicleId)

        AuthSession.login("token-2", testUser.copy(id = 2, email = "b@example.com"))
        repository.syncOrLater()

        assertTrue(names.isEmpty())
        assertFalse("saveVehicle" in api.calls)
    }

    @Test
    fun deletingVehicleUnknownToServer_removesItLocally() = runTest {
        val vehicle = repository.addVehicle("Vios", 1.8)
        api.unitResponse = errorResponse(404, "Không tìm thấy xe")

        repository.deleteVehicle(vehicle.id)

        assertTrue(names.isEmpty())
    }
}
