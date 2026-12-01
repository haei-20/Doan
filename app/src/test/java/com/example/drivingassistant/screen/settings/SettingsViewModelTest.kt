package com.example.drivingassistant.screen.settings

import com.example.drivingassistant.collision.CameraGeometry
import com.example.drivingassistant.collision.DistanceMethod
import com.example.drivingassistant.data.local.AppSettings
import com.example.drivingassistant.testing.ViewModelRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SettingsViewModelTest {

    @get:Rule
    val rule = ViewModelRule()

    private val viewModel = SettingsViewModel()

    private val geometry = CameraGeometry(1.3, -24.0, true)

    /** Mặc định là cách 1, không cần hiệu chỉnh. */
    @Test
    fun classHeightIsTheDefault() {
        assertEquals(DistanceMethod.CLASS_HEIGHT, DistanceMethod.DEFAULT)
        assertEquals(DistanceMethod.CLASS_HEIGHT, DistanceMethod.fromName(null))
        assertEquals(DistanceMethod.CLASS_HEIGHT, DistanceMethod.fromName("cách lạ"))

        for (method in DistanceMethod.entries) {
            assertEquals(method, DistanceMethod.fromName(method.name))
        }
    }

    @Test
    fun chosenMethodIsKept() {
        viewModel.updateDistanceMethod(DistanceMethod.OBJECT_HEIGHT)
        assertEquals(DistanceMethod.OBJECT_HEIGHT, viewModel.distanceMethod)

        viewModel.updateDistanceMethod(DistanceMethod.CLASS_HEIGHT)
        assertEquals(DistanceMethod.CLASS_HEIGHT, viewModel.distanceMethod)
    }

    /** Chỉ mở màn Hiệu chỉnh khi hiệu chỉnh được: có xe, có chiều cao camera, chưa làm. */
    @Test
    fun opensCalibrationOnlyWhenItCanBeDone() {
        assertFalse(viewModel.updateDistanceMethod(DistanceMethod.OBJECT_HEIGHT))

        AppSettings.addVehicle("Vios", 2.0)
        assertFalse(viewModel.updateDistanceMethod(DistanceMethod.OBJECT_HEIGHT))

        AppSettings.addVehicle("Vios", 2.0, cameraHeightMeters = 1.3)
        assertTrue(viewModel.updateDistanceMethod(DistanceMethod.OBJECT_HEIGHT))
        assertFalse(viewModel.updateDistanceMethod(DistanceMethod.CLASS_HEIGHT))

        AppSettings.updateCameraGeometry(geometry)
        assertFalse(viewModel.updateDistanceMethod(DistanceMethod.OBJECT_HEIGHT))
    }

    /** Khi lái chỉ dùng hiệu chỉnh nếu chọn cách 2 và đúng xe đang chọn đã hiệu chỉnh. */
    @Test
    fun geometryNeedsBothMethodAndCalibratedVehicle() {
        val calibrated = AppSettings.addVehicle("Vios", 2.0, cameraHeightMeters = 1.3)
        AppSettings.updateCameraGeometry(geometry)
        val other = AppSettings.addVehicle("Xe tải", 1.0, cameraHeightMeters = 1.9)

        AppSettings.selectVehicle(calibrated.id)
        assertNull(AppSettings.cameraGeometry)

        viewModel.updateDistanceMethod(DistanceMethod.OBJECT_HEIGHT)
        assertEquals(geometry, AppSettings.cameraGeometry)

        AppSettings.selectVehicle(other.id)
        assertNull(AppSettings.cameraGeometry)

        // Đổi về cách 1 không làm mất hiệu chỉnh đã có
        viewModel.updateDistanceMethod(DistanceMethod.CLASS_HEIGHT)
        viewModel.updateDistanceMethod(DistanceMethod.OBJECT_HEIGHT)
        AppSettings.selectVehicle(calibrated.id)
        assertEquals(geometry, AppSettings.cameraGeometry)
    }
}
