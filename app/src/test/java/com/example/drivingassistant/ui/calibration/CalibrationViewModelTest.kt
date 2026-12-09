package com.example.drivingassistant.ui.calibration

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.drivingassistant.collision.CAMERA_HEIGHT_M
import com.example.drivingassistant.collision.CollisionSceneState
import com.example.drivingassistant.collision.FOCAL_PX
import com.example.drivingassistant.collision.FRAME_H
import com.example.drivingassistant.collision.FRAME_W
import com.example.drivingassistant.collision.FocalLength
import com.example.drivingassistant.collision.FocalSource
import com.example.drivingassistant.collision.HORIZON_Y
import com.example.drivingassistant.collision.MotionState
import com.example.drivingassistant.collision.NormBox
import com.example.drivingassistant.collision.TEST_GEOMETRY
import com.example.drivingassistant.collision.TrackedObject
import com.example.drivingassistant.collision.VehicleClass
import com.example.drivingassistant.collision.VehicleFrame
import com.example.drivingassistant.collision.frame
import com.example.drivingassistant.collision.groundBoxAt
import com.example.drivingassistant.data.local.AppSettings
import com.example.drivingassistant.data.repository.SettingsRepository
import com.example.drivingassistant.data.repository.VehicleRepository
import com.example.drivingassistant.detection.CalibrationVision
import com.example.drivingassistant.testing.MainDispatcherRule
import com.example.drivingassistant.detection.CameraFrame
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.Executor

class CalibrationViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private class FakeVision(val listener: CalibrationVision.Listener) : CalibrationVision {
        override val executor = Executor { it.run() }

        var closed = false

        override fun analyze(frame: CameraFrame) = Unit

        override fun close() {
            closed = true
        }
    }

    private val vehicleRepository = VehicleRepository()
    private val settingsRepository = SettingsRepository()

    private lateinit var vision: FakeVision

    private val viewModels = mutableListOf<CalibrationViewModel>()

    private fun createViewModel() =
        CalibrationViewModel(vehicleRepository, settingsRepository) { listener ->
            FakeVision(listener).also { vision = it }
        }.also { viewModels += it }

    // Dừng coroutine lắng nghe của ViewModel, không để rò sang test sau
    @After
    fun tearDown() {
        viewModels.forEach { it.viewModelScope.cancel() }
    }

    private fun CalibrationViewModel.message(): String? = uiState.value.resultMessage?.text

    private fun addVehicle() = vehicleRepository.addVehicle("Vios", 2.0)

    /** Xe đã chọn + ViewModel đã nhập chiều cao camera [CAMERA_HEIGHT_M]. */
    private fun readyViewModel(referenceHeight: String = ""): CalibrationViewModel {
        addVehicle()

        return createViewModel().apply {
            onCameraHeightChange("1,3")
            onReferenceHeightChange(referenceHeight)
        }
    }

    private fun car(
        box: NormBox,
        trackId: Int = 1,
        vehicleClass: VehicleClass = VehicleClass.CAR
    ) = TrackedObject(trackId, vehicleClass, 0.9f, box, true, MotionState())

    private fun see(
        vararg objects: TrackedObject,
        frames: Int = 1,
        lead: TrackedObject? = null,
        focal: FocalLength? = null,
        frame: VehicleFrame = frame(0L)
    ) = repeat(frames) {
        vision.listener.onVehicles(
            frame,
            CollisionSceneState(objects = objects.toList(), leadVehicle = lead, focal = focal)
        )
    }

    /** Xe mẫu cao [height] mét cách 10 m, chân trời thật ở [HORIZON_Y]. */
    private fun sample(height: Double = 1.5) = groundBoxAt(10.0, realHeight = height)

    private fun savedHorizon(): Double? =
        vehicleRepository.cameraGeometry
            ?.horizonY(FRAME_W, FRAME_H)
            ?.toDouble()

    private fun CalibrationViewModel.assertFails(text: String) {
        calibrate()

        assertEquals(text, message())
        assertTrue(uiState.value.resultMessage!!.isError)
        assertNull(savedHorizon())
    }

    private val success = "Đã hiệu chỉnh xong. Kiểm tra khoảng cách trên khung xe rồi quay lại."

    @Test
    fun calibrate_savesHorizonAndFocalToActiveVehicle() {
        val viewModel = readyViewModel()
        see(car(sample()), frames = 3)

        viewModel.calibrate()

        assertEquals(success, viewModel.message())
        assertFalse(viewModel.uiState.value.resultMessage!!.isError)
        assertEquals(HORIZON_Y.toDouble(), savedHorizon()!!, 1e-4)
        // f = d × h / H với khoảng cách mặc định 10 m
        assertEquals(FOCAL_PX, AppSettings.calibratedFocalPx!!, 1e-3)
        assertEquals(CAMERA_HEIGHT_M, vehicleRepository.activeVehicle!!.cameraHeightMeters!!, 1e-9)
        assertNull(vehicleRepository.activeVehicle!!.referenceHeightMeters)

        // Trạng thái màn theo kịp dữ liệu vừa lưu
        assertTrue(viewModel.uiState.value.vehicle!!.isCalibrated)
        assertEquals(FOCAL_PX, viewModel.uiState.value.savedFocalPx!!, 1e-3)
        assertTrue(viewModel.uiState.value.hasSavedCalibration)
    }

    /** Máy báo tiêu cự: không cần khoảng cách, xoá f hiệu chỉnh cũ. */
    @Test
    fun deviceFocal_ignoresDistanceAndClearsSavedFocal() {
        settingsRepository.updateCalibratedFocalPx(700.0)

        val viewModel = readyViewModel()
        viewModel.onDistanceChange("abc")

        see(car(sample()), frames = 3, focal = FocalLength(FOCAL_PX, FocalSource.DEVICE))

        assertTrue(viewModel.uiState.value.deviceFocalInUse)

        viewModel.calibrate()

        assertEquals(success, viewModel.message())
        assertNull(AppSettings.calibratedFocalPx)
        assertEquals(HORIZON_Y.toDouble(), savedHorizon()!!, 1e-4)
    }

    @Test
    fun knownDistanceOutOfRange_isRejected() {
        val viewModel = readyViewModel()
        see(car(sample()), frames = 3)

        val error = "Nhập khoảng cách tới xe mẫu từ 2 đến 50 m"

        viewModel.onDistanceChange("1")
        viewModel.assertFails(error)

        viewModel.onDistanceChange("51")
        viewModel.assertFails(error)

        viewModel.onDistanceChange("")
        viewModel.assertFails(error)

        assertNull(AppSettings.calibratedFocalPx)
    }

    @Test
    fun prefillsHeightsFromActiveVehicle() {
        addVehicle()
        vehicleRepository.saveCalibration(1.3, 1.75, TEST_GEOMETRY)

        val state = createViewModel().uiState.value

        assertEquals("1,3", state.cameraHeightText)
        assertEquals("1,75", state.referenceHeightText)
        assertEquals("10", state.distanceText)
    }

    @Test
    fun noVehicle_cannotCalibrate() {
        val viewModel = createViewModel()

        assertEquals("Chưa chọn xe. Thêm xe ở Trang chủ.", viewModel.uiState.value.warning)
        assertFalse(viewModel.uiState.value.canCalibrate)
        assertEquals("", viewModel.uiState.value.cameraHeightText)

        viewModel.onCameraHeightChange("1,3")
        see(car(sample()), frames = 3)
        viewModel.assertFails("Chưa chọn xe. Thêm xe ở Trang chủ.")

        // Thêm xe ở màn khác thì màn này thấy ngay
        addVehicle()

        assertNull(viewModel.uiState.value.warning)
        assertTrue(viewModel.uiState.value.canCalibrate)
        assertEquals("Vios", viewModel.uiState.value.vehicle?.name)
    }

    @Test
    fun invalidHeights_areRejected() {
        val viewModel = readyViewModel()
        see(car(sample()), frames = 3)

        viewModel.onCameraHeightChange("")
        viewModel.assertFails("Chiều cao camera từ 0,5 đến 3 m")

        viewModel.onCameraHeightChange("3,5")
        viewModel.assertFails("Chiều cao camera từ 0,5 đến 3 m")

        viewModel.onCameraHeightChange("1,3")
        viewModel.onReferenceHeightChange("0,5")
        viewModel.assertFails("Chiều cao xe mẫu từ 0,8 đến 4,5 m, hoặc để trống")

        viewModel.onReferenceHeightChange("abc")
        viewModel.assertFails("Chiều cao xe mẫu từ 0,8 đến 4,5 m, hoặc để trống")
    }

    @Test
    fun heightChange_clearsMessage_distanceChangeKeepsIt() {
        val viewModel = readyViewModel()

        viewModel.calibrate()
        assertNotNull(viewModel.message())

        viewModel.onDistanceChange("12")
        assertNotNull(viewModel.message())
        assertEquals("12", viewModel.uiState.value.distanceText)

        viewModel.onCameraHeightChange("1,4")
        assertNull(viewModel.message())
        assertEquals("1,4", viewModel.uiState.value.cameraHeightText)

        viewModel.calibrate()
        viewModel.onReferenceHeightChange("1,6")
        assertNull(viewModel.message())
        assertEquals("1,6", viewModel.uiState.value.referenceHeightText)
    }

    /** Xe mẫu cao 1,7 m: nhập đúng chiều cao thì ra đúng chân trời, để trống thì lệch. */
    @Test
    fun usesReferenceHeightWhenGiven() {
        val viewModel = readyViewModel(referenceHeight = "1,7")
        see(car(sample(height = 1.7)), frames = 3)

        viewModel.calibrate()

        assertEquals(HORIZON_Y.toDouble(), savedHorizon()!!, 1e-4)
        assertEquals(1.7, vehicleRepository.activeVehicle!!.referenceHeightMeters!!, 1e-9)

        viewModel.onReferenceHeightChange("")
        viewModel.calibrate()

        assertTrue(HORIZON_Y - savedHorizon()!! > 0.01)
        assertNull(vehicleRepository.activeVehicle!!.referenceHeightMeters)
    }

    /** Để trống chiều cao xe mẫu thì lấy trung bình theo loại của chính xe mẫu đó. */
    @Test
    fun blankReferenceUsesClassOfSample() {
        val viewModel = readyViewModel()

        val bus = VehicleClass.BUS
        val box = groundBoxAt(18.0, realHeight = bus.realHeightMeters)

        see(car(box, vehicleClass = bus), frames = 3)
        viewModel.calibrate()

        assertEquals(HORIZON_Y.toDouble(), savedHorizon()!!, 1e-4)
    }

    @Test
    fun needsAVehicleInTheFrame() {
        val viewModel = readyViewModel()

        val noVehicle = "Chưa thấy xe nào trong khung hình, hãy đưa xe mẫu vào khung"

        viewModel.assertFails(noVehicle)

        see(frames = 3)
        viewModel.assertFails(noVehicle)

        see(car(sample(), vehicleClass = VehicleClass.PERSON), frames = 3)
        viewModel.assertFails(noVehicle)
    }

    @Test
    fun needsThreeFramesOfTheSameVehicle() {
        val viewModel = readyViewModel()

        val tooFew = "Đang đo, hãy giữ yên điện thoại thêm một chút rồi bấm lại"

        see(car(sample()), frames = 2)
        viewModel.assertFails(tooFew)

        // Đổi sang xe khác thì đo lại từ đầu
        see(car(sample(), trackId = 2), frames = 2)
        viewModel.assertFails(tooFew)

        // Mất xe giữa chừng cũng vậy
        see()
        see(car(sample(), trackId = 2), frames = 2)
        viewModel.assertFails(tooFew)

        see(car(sample(), trackId = 2))
        viewModel.calibrate()
        assertEquals(success, viewModel.message())
    }

    @Test
    fun vehicleCutByFrameEdgeIsRefused() {
        val viewModel = readyViewModel()

        see(car(NormBox(0.3f, 0.5f, 0.7f, 1f)), frames = 3)

        viewModel.assertFails("Xe bị cắt ở mép khung hình, hãy lùi xa hơn")
    }

    /** Nhập sai chiều cao: chân trời ra ngoài khung hình thì báo lỗi, không lưu gì. */
    @Test
    fun impossibleHorizonIsNotSaved() {
        addVehicle()
        val viewModel = createViewModel()
        viewModel.onCameraHeightChange("3")
        viewModel.onReferenceHeightChange("0,8")

        see(car(NormBox(0.3f, 0.2f, 0.7f, 0.8f)), frames = 3)

        viewModel.assertFails(
            "Đường chân trời tính ra nằm ngoài khung hình, hãy kiểm tra " +
                    "chiều cao camera và chiều cao xe mẫu. Chưa lưu gì"
        )
        assertNull(AppSettings.calibratedFocalPx)
        assertNull(vehicleRepository.activeVehicle!!.cameraHeightMeters)
    }

    /** Nhiều xe trong khung: đo xe phía trước, không phải xe có hộp cao nhất. */
    @Test
    fun measuresTheLeadVehicle() {
        val viewModel = readyViewModel()

        val lead = car(sample(), trackId = 1)
        val truck = car(NormBox(0.1f, 0.1f, 0.4f, 0.9f), trackId = 2, vehicleClass = VehicleClass.TRUCK)

        see(lead, truck, frames = 3, lead = lead)
        viewModel.calibrate()

        assertEquals(HORIZON_Y.toDouble(), savedHorizon()!!, 1e-4)
    }

    @Test
    fun resetClearsFocalAndHorizonButKeepsHeights() {
        val viewModel = readyViewModel(referenceHeight = "1,5")
        see(car(sample()), frames = 3)
        viewModel.calibrate()

        viewModel.reset()

        assertEquals(
            "Đã xoá hiệu chỉnh. Khi lái sẽ dùng chiều cao trung bình cho tới khi hiệu chỉnh lại",
            viewModel.message()
        )
        assertFalse(viewModel.uiState.value.resultMessage!!.isError)
        assertNull(AppSettings.calibratedFocalPx)
        assertNull(savedHorizon())
        assertFalse(viewModel.uiState.value.hasSavedCalibration)
        assertEquals(CAMERA_HEIGHT_M, vehicleRepository.activeVehicle!!.cameraHeightMeters!!, 1e-9)
        assertEquals(1.5, vehicleRepository.activeVehicle!!.referenceHeightMeters!!, 1e-9)
    }

    @Test
    fun showsFramesAndModelError() {
        val viewModel = readyViewModel()

        assertNull(viewModel.uiState.value.vehicleFrame)
        assertTrue(viewModel.uiState.value.canCalibrate)

        val frame = frame(5L)
        see(car(sample()), frame = frame)
        vision.listener.onError("lỗi model")

        assertEquals(frame, viewModel.uiState.value.vehicleFrame)
        assertEquals(1, viewModel.uiState.value.scene.objects.size)
        assertEquals("lỗi model", viewModel.uiState.value.modelError)
        assertEquals("lỗi model", viewModel.uiState.value.warning)
        assertFalse(viewModel.uiState.value.canCalibrate)
    }

    /** Camera chạy phân tích trên executor của bộ phân tích ảnh mà ViewModel giữ. */
    @Test
    fun frameExecutor_isTheVisionExecutor() {
        val viewModel = createViewModel()

        assertSame(vision.executor, viewModel.frameExecutor)
    }

    @Test
    fun leavingScreenClosesTheModel() {
        val store = ViewModelStore()

        val factory = viewModelFactory {
            initializer { createViewModel() }
        }

        ViewModelProvider(store, factory)[CalibrationViewModel::class.java]

        store.clear()

        assertTrue(vision.closed)
    }
}
