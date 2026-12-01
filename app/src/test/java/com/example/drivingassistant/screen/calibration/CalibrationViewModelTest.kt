package com.example.drivingassistant.screen.calibration

import androidx.lifecycle.ViewModelStore
import com.example.drivingassistant.collision.CAMERA_HEIGHT_M
import com.example.drivingassistant.collision.CollisionPipeline
import com.example.drivingassistant.collision.CollisionSceneState
import com.example.drivingassistant.collision.DistanceMethod
import com.example.drivingassistant.collision.FOCAL_PX
import com.example.drivingassistant.collision.FRAME_H
import com.example.drivingassistant.collision.FRAME_W
import com.example.drivingassistant.collision.HORIZON_Y
import com.example.drivingassistant.collision.MotionState
import com.example.drivingassistant.collision.NormBox
import com.example.drivingassistant.collision.TrackedObject
import com.example.drivingassistant.collision.VehicleClass
import com.example.drivingassistant.collision.VehicleFrame
import com.example.drivingassistant.collision.detection
import com.example.drivingassistant.collision.frame
import com.example.drivingassistant.collision.groundBoxAt
import com.example.drivingassistant.data.local.AppSettings
import com.example.drivingassistant.data.local.CalibrationStatus
import com.example.drivingassistant.detection.CalibrationVision
import com.example.drivingassistant.testing.ViewModelRule
import com.example.drivingassistant.widget.CameraFrame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.Executor

class CalibrationViewModelTest {

    @get:Rule
    val rule = ViewModelRule()

    private class FakeVision(val listener: CalibrationVision.Listener) : CalibrationVision {
        override val executor = Executor { it.run() }

        var closed = false

        override fun analyze(frame: CameraFrame) = Unit

        override fun close() {
            closed = true
        }
    }

    private lateinit var vision: FakeVision

    private val viewModel =
        CalibrationViewModel { listener -> FakeVision(listener).also { vision = it } }

    private val message: String?
        get() = viewModel.uiState.value.message?.text

    private fun addVehicle(
        cameraHeight: Double? = CAMERA_HEIGHT_M,
        referenceHeight: Double? = null
    ) = AppSettings.addVehicle("Vios", 2.0, cameraHeight, referenceHeight)

    private fun car(
        box: NormBox,
        trackId: Int = 1,
        vehicleClass: VehicleClass = VehicleClass.CAR
    ) = TrackedObject(trackId, vehicleClass, 0.9f, box, true, MotionState())

    private fun see(
        vararg objects: TrackedObject,
        frames: Int = 1,
        lead: TrackedObject? = null,
        frame: VehicleFrame = frame(0L)
    ) = repeat(frames) {
        vision.listener.onVehicles(
            frame,
            CollisionSceneState(objects = objects.toList(), leadVehicle = lead)
        )
    }

    /** Xe mẫu cao [height] mét cách 10 m, chân trời thật ở [HORIZON_Y]. */
    private fun sample(height: Double = 1.5) = groundBoxAt(10.0, realHeight = height)

    private fun savedHorizon(): Double? =
        AppSettings.activeVehicle?.cameraGeometry
            ?.horizonY(FRAME_W, FRAME_H)
            ?.toDouble()

    private fun assertFails(text: String) {
        viewModel.calibrate()

        assertEquals(text, message)
        assertTrue(viewModel.uiState.value.message!!.isError)
        assertNull(savedHorizon())
    }

    @Test
    fun recoversHorizonAndSavesToActiveVehicle() {
        addVehicle()
        see(car(sample()), frames = 3)

        viewModel.calibrate()

        assertEquals("Đã hiệu chỉnh xong", message)
        assertFalse(viewModel.uiState.value.message!!.isError)
        assertEquals(HORIZON_Y.toDouble(), savedHorizon()!!, 1e-4)
        assertEquals(CalibrationStatus.CALIBRATED, viewModel.vehicle?.calibration)
    }

    /** Máy cầm dọc: ảnh camera dọc dù màn hình khoá ngang, hiệu chỉnh xong không dùng được. */
    @Test
    fun portraitFrameIsRejected() {
        addVehicle()
        see(
            car(sample()),
            frames = 3,
            frame = frame(0L).copy(frameWidth = FRAME_H, frameHeight = FRAME_W)
        )

        assertFails("Ảnh camera đang dọc, hãy gắn điện thoại nằm ngang như khi lái")
        assertNull(AppSettings.activeVehicle!!.cameraGeometry)
    }

    /** Xe mẫu cao 1,7 m: nhập đúng chiều cao thì ra đúng chân trời, để trống thì lệch. */
    @Test
    fun usesReferenceHeightWhenGiven() {
        addVehicle(referenceHeight = 1.7)
        see(car(sample(height = 1.7)), frames = 3)
        viewModel.calibrate()

        assertEquals(HORIZON_Y.toDouble(), savedHorizon()!!, 1e-4)

        addVehicle(referenceHeight = null)
        viewModel.calibrate()

        assertTrue(HORIZON_Y - savedHorizon()!! > 0.01)
    }

    /** Để trống chiều cao xe mẫu thì lấy trung bình theo loại của chính xe mẫu đó. */
    @Test
    fun blankReferenceUsesClassOfSample() {
        addVehicle()

        val bus = VehicleClass.BUS
        val box = groundBoxAt(18.0, realHeight = bus.realHeightMeters)

        see(car(box, vehicleClass = bus), frames = 3)
        viewModel.calibrate()

        assertEquals(HORIZON_Y.toDouble(), savedHorizon()!!, 1e-4)
    }

    @Test
    fun otherVehiclesKeepTheirCalibration() {
        val first = addVehicle()
        see(car(sample()), frames = 3)
        viewModel.calibrate()

        val second = addVehicle()

        fun calibration(id: String) = AppSettings.vehicles.first { it.id == id }.calibration

        assertEquals(CalibrationStatus.CALIBRATED, calibration(first.id))
        assertEquals(CalibrationStatus.NOT_CALIBRATED, calibration(second.id))
    }

    @Test
    fun needsVehicleWithCameraHeight() {
        see(car(sample()), frames = 3)
        assertFails("Hãy chọn xe và nhập chiều cao camera ở Trang chủ")

        addVehicle(cameraHeight = null)
        assertFails("Hãy chọn xe và nhập chiều cao camera ở Trang chủ")
    }

    @Test
    fun needsAVehicleInTheFrame() {
        addVehicle()

        val noVehicle = "Chưa thấy xe nào trong khung hình, hãy đưa xe mẫu vào khung"

        assertFails(noVehicle)

        see(frames = 3)
        assertFails(noVehicle)

        see(car(sample(), vehicleClass = VehicleClass.PERSON), frames = 3)
        assertFails(noVehicle)
    }

    @Test
    fun needsThreeFramesOfTheSameVehicle() {
        addVehicle()

        val tooFew = "Đang đo, hãy giữ yên điện thoại thêm một chút rồi bấm lại"

        see(car(sample()), frames = 2)
        assertFails(tooFew)

        // Đổi sang xe khác thì đo lại từ đầu
        see(car(sample(), trackId = 2), frames = 2)
        assertFails(tooFew)

        // Mất xe giữa chừng cũng vậy
        see()
        see(car(sample(), trackId = 2), frames = 2)
        assertFails(tooFew)

        see(car(sample(), trackId = 2))
        viewModel.calibrate()
        assertEquals("Đã hiệu chỉnh xong", message)
    }

    @Test
    fun vehicleCutByFrameEdgeIsRefused() {
        addVehicle()

        see(car(NormBox(0.3f, 0.5f, 0.7f, 1f)), frames = 3)

        assertFails("Xe bị cắt ở mép khung hình, hãy lùi xa hơn")
    }

    /** Nhập sai chiều cao: chân trời ra ngoài khung hình thì báo lỗi, giữ kết quả cũ. */
    @Test
    fun impossibleHorizonIsNotSaved() {
        addVehicle(cameraHeight = 3.0, referenceHeight = 0.8)
        see(car(NormBox(0.3f, 0.2f, 0.7f, 0.8f)), frames = 3)

        assertFails(
            "Đường chân trời tính ra nằm ngoài khung hình, hãy kiểm tra chiều cao camera " +
                    "và chiều cao xe mẫu (sửa ở Trang chủ). Chưa lưu gì"
        )
    }

    /** Nhiều xe trong khung: đo xe phía trước, không phải xe có hộp cao nhất. */
    @Test
    fun measuresTheLeadVehicle() {
        addVehicle()

        val lead = car(sample(), trackId = 1)
        val truck = car(NormBox(0.1f, 0.1f, 0.4f, 0.9f), trackId = 2, vehicleClass = VehicleClass.TRUCK)

        see(lead, truck, frames = 3, lead = lead)
        viewModel.calibrate()

        assertEquals(HORIZON_Y.toDouble(), savedHorizon()!!, 1e-4)
    }

    @Test
    fun resetClearsHorizonButKeepsHeights() {
        addVehicle(referenceHeight = 1.5)
        see(car(sample()), frames = 3)
        viewModel.calibrate()

        viewModel.reset()

        assertEquals("Đã xoá hiệu chỉnh", message)
        assertEquals(CalibrationStatus.NOT_CALIBRATED, viewModel.vehicle?.calibration)
        assertEquals(CAMERA_HEIGHT_M, viewModel.vehicle?.cameraHeightMeters)
        assertEquals(1.5, viewModel.vehicle?.referenceHeightMeters)
    }

    @Test
    fun showsFramesAndModelError() {
        assertNull(viewModel.uiState.value.vehicleFrame)

        val frame = frame(5L)
        see(car(sample()), frame = frame)
        vision.listener.onError("lỗi model")

        assertEquals(frame, viewModel.uiState.value.vehicleFrame)
        assertEquals(1, viewModel.uiState.value.scene?.objects?.size)
        assertEquals("lỗi model", viewModel.uiState.value.modelError)
    }

    @Test
    fun leavingScreenClosesTheModel() {
        ViewModelStore().apply {
            put("calibration", viewModel)
            clear()
        }

        assertTrue(vision.closed)
    }

    // ----- Từ hiệu chỉnh tới khoảng cách khi lái, qua CollisionPipeline thật -----

    private fun distanceOf(realHeight: Double, vehicleClass: VehicleClass, distance: Double): Double {
        val pipeline = CollisionPipeline()
        var state = CollisionSceneState()

        for (i in 0..10) {
            state = pipeline.process(
                frame(i * 100L, detection(groundBoxAt(distance, realHeight), vehicleClass)),
                calibratedFocalPx = FOCAL_PX,
                egoSpeedKmh = 0f,
                geometry = AppSettings.cameraGeometry
            )
        }

        return state.objects.single().motion.distanceMeters!!
    }

    /**
     * Trẻ em 1,1 m và xe 1,9 m ở cách 10 m: theo loại vật thì lệch nhiều (15 m và 7,9 m),
     * đo từng vật sau khi hiệu chỉnh thì ra 10 m.
     */
    @Test
    fun chosenMethodDecidesTheDistance() {
        addVehicle()
        see(car(sample()), frames = 3)
        viewModel.calibrate()

        // Mặc định: theo loại vật, dù xe đã hiệu chỉnh
        assertEquals(15.0, distanceOf(1.1, VehicleClass.PERSON, 10.0), 0.1)
        assertEquals(7.9, distanceOf(1.9, VehicleClass.CAR, 10.0), 0.1)

        AppSettings.updateDistanceMethod(DistanceMethod.OBJECT_HEIGHT)
        assertEquals(10.0, distanceOf(1.1, VehicleClass.PERSON, 10.0), 0.1)
        assertEquals(10.0, distanceOf(1.9, VehicleClass.CAR, 10.0), 0.1)

        // Chọn đo từng vật nhưng xe chưa hiệu chỉnh: quay về theo loại vật
        viewModel.reset()
        assertEquals(15.0, distanceOf(1.1, VehicleClass.PERSON, 10.0), 0.1)
    }
}
