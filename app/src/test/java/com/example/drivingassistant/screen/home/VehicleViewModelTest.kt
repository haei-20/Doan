package com.example.drivingassistant.screen.home

import com.example.drivingassistant.collision.CameraGeometry
import com.example.drivingassistant.collision.DistanceMethod
import com.example.drivingassistant.data.local.AppSettings
import com.example.drivingassistant.data.local.CalibrationStatus
import com.example.drivingassistant.testing.ViewModelRule
import com.example.drivingassistant.ui.formatMeters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class VehicleViewModelTest {

    @get:Rule
    val rule = ViewModelRule()

    private val viewModel = VehicleViewModel()

    private fun save(
        id: String?,
        name: String,
        bumper: String,
        cameraHeight: String = "",
        referenceHeight: String = ""
    ) = viewModel.save(id, VehicleForm(name, bumper, cameraHeight, referenceHeight))

    @Test
    fun invalidInputIsNotSaved() {
        assertEquals("Vui lòng nhập tên xe", save(null, " ", "2"))
        assertEquals("Camera → mũi xe từ 0 đến 5 m", save(null, "Vios", "abc"))
        assertEquals("Camera → mũi xe từ 0 đến 5 m", save(null, "Vios", "5,1"))
        assertEquals(
            "Chiều cao camera từ 0,5 đến 3 m, hoặc để trống",
            save(null, "Vios", "2", cameraHeight = "abc")
        )
        assertEquals(
            "Chiều cao xe mẫu từ 0,8 đến 4,5 m, hoặc để trống",
            save(null, "Vios", "2", "1,3", referenceHeight = "15")
        )

        assertTrue(viewModel.vehicles.isEmpty())
    }

    @Test
    fun addSelectsNewVehicle() {
        assertNull(save(null, " Vios ", "1,8"))
        assertNull(save(null, "Xe tải", "0.9"))

        assertEquals(listOf("Vios", "Xe tải"), viewModel.vehicles.map { it.name })
        assertEquals(1.8, viewModel.vehicles[0].bumperOffsetMeters, 0.0)
        assertEquals(viewModel.vehicles[1].id, viewModel.activeVehicleId)
    }

    @Test
    fun editKeepsIdAndSelectsVehicle() {
        save(null, "Vios", "1.8")
        save(null, "Xe tải", "0.9")

        val id = viewModel.vehicles[0].id

        assertNull(save(id, "Vios trắng", "2"))

        assertEquals(listOf("Vios trắng", "Xe tải"), viewModel.vehicles.map { it.name })
        assertEquals(id, viewModel.vehicles[0].id)
        assertEquals(id, viewModel.activeVehicleId)
    }

    @Test
    fun selectAndDelete() {
        save(null, "Vios", "1.8")
        save(null, "Xe tải", "0.9")

        val (car, truck) = viewModel.vehicles

        viewModel.select(car.id)
        assertEquals(car.id, viewModel.activeVehicleId)

        viewModel.delete(car.id)
        assertEquals(listOf(truck), viewModel.vehicles)
        assertEquals(truck.id, viewModel.activeVehicleId)
    }

    /** Cách 1 (mặc định) không hỏi chiều cao hay hiệu chỉnh. */
    @Test
    fun calibrationIsOnlyForObjectHeight() {
        assertFalse(viewModel.needsCalibration)

        AppSettings.updateDistanceMethod(DistanceMethod.OBJECT_HEIGHT)
        assertTrue(viewModel.needsCalibration)
    }

    @Test
    fun heightsAreSaved() {
        save(null, "Vios", "2", "1,32", "1,48")

        assertEquals(1.32, viewModel.vehicles[0].cameraHeightMeters!!, 0.0)
        assertEquals(1.48, viewModel.vehicles[0].referenceHeightMeters!!, 0.0)

        save(viewModel.vehicles[0].id, "Vios", "2", "", "")

        assertNull(viewModel.vehicles[0].cameraHeightMeters)
        assertNull(viewModel.vehicles[0].referenceHeightMeters)
    }

    /** Mở hộp thoại rồi bấm Lưu mà không sửa chiều cao thì không mất hiệu chỉnh. */
    @Test
    fun savingUnchangedHeightsKeepsCalibration() {
        for (typed in listOf("1,3", "1,345", "0,999", "2", "1.10")) {
            save(null, "Vios", "2", typed, typed)

            val height = viewModel.vehicles.last().cameraHeightMeters!!
            AppSettings.updateCameraGeometry(CameraGeometry(height, -24.0, true))

            val vehicle = viewModel.vehicles.last()
            val shown = formatMeters(height)

            assertNull(save(vehicle.id, "Vios trắng", "2,2", shown, shown))
            assertEquals(typed, CalibrationStatus.CALIBRATED, viewModel.vehicles.last().calibration)
            assertEquals("Vios trắng", viewModel.vehicles.last().name)
        }
    }

    @Test
    fun changingHeightNeedsRecalibration() {
        save(null, "Vios", "2", "1,3", "1,5")
        AppSettings.updateCameraGeometry(CameraGeometry(1.3, -24.0, true))

        save(viewModel.vehicles[0].id, "Vios", "2", "1,31", "1,5")

        assertEquals(CalibrationStatus.NOT_CALIBRATED, viewModel.vehicles[0].calibration)
    }
}
