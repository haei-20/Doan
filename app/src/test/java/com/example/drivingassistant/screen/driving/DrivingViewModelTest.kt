package com.example.drivingassistant.screen.driving

import android.graphics.RectF
import androidx.lifecycle.ViewModelStore
import com.example.drivingassistant.collision.CameraGeometry
import com.example.drivingassistant.collision.CollisionRisk
import com.example.drivingassistant.collision.CollisionSceneState
import com.example.drivingassistant.collision.CollisionWarning
import com.example.drivingassistant.collision.DistanceMethod
import com.example.drivingassistant.collision.DistanceRisk
import com.example.drivingassistant.collision.MotionState
import com.example.drivingassistant.collision.TrackedObject
import com.example.drivingassistant.collision.TtcStatus
import com.example.drivingassistant.collision.VehicleClass
import com.example.drivingassistant.collision.VehicleFrame
import com.example.drivingassistant.collision.boxAt
import com.example.drivingassistant.collision.frame
import com.example.drivingassistant.data.local.AppSettings
import com.example.drivingassistant.data.repository.DrivingRepository
import com.example.drivingassistant.detection.Detection
import com.example.drivingassistant.detection.DetectionResult
import com.example.drivingassistant.detection.DrivingVision
import com.example.drivingassistant.detection.TrafficLightColor
import com.example.drivingassistant.detection.TrafficSceneState
import com.example.drivingassistant.model.GpsData
import com.example.drivingassistant.model.GpsStatus
import com.example.drivingassistant.model.WarningSeverity
import com.example.drivingassistant.service.WarningPlayer
import com.example.drivingassistant.testing.ViewModelRule
import com.example.drivingassistant.widget.CameraFrame
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.Executor

@OptIn(ExperimentalCoroutinesApi::class)
class DrivingViewModelTest {

    @get:Rule
    val rule = ViewModelRule()

    private class FakeRepository : DrivingRepository {
        override val gpsData = MutableStateFlow(GpsData(status = GpsStatus.GOOD, speedKmh = 40f))
        override var isTripRunning = false
        override var isLoggedIn = true

        val sent = mutableListOf<CollisionWarning>()
        val ended = mutableListOf<Int>()
        val endedLater = mutableListOf<Int>()

        var endError: Exception? = null
        var endGate: CompletableDeferred<Unit>? = null

        override fun startTracking() {
            isTripRunning = true
        }

        override suspend fun endTrip(warningCount: Int) {
            ended += warningCount
            endGate?.await()
            endError?.let { throw it }
            isTripRunning = false
        }

        override fun endTripLater(warningCount: Int) {
            endedLater += warningCount
            isTripRunning = false
        }

        override suspend fun sendWarning(warning: CollisionWarning) {
            sent += warning
        }
    }

    private data class Played(
        val key: String,
        val message: String,
        val severity: WarningSeverity,
        val cooldownMs: Long
    )

    private class FakePlayer : WarningPlayer {
        override var voiceEnabled = true

        val played = mutableListOf<Played>()
        var accepts = true
        var released = false

        override fun notifyWarning(
            warningKey: String,
            message: String,
            severity: WarningSeverity,
            cooldownMs: Long
        ): Boolean {
            played += Played(warningKey, message, severity, cooldownMs)
            return accepts
        }

        override fun release() {
            released = true
        }
    }

    private class FakeVision(val listener: DrivingVision.Listener) : DrivingVision {
        override val executor = Executor { it.run() }

        var closed = false

        override fun analyze(frame: CameraFrame) = Unit

        override fun close() {
            closed = true
        }
    }

    private val repository = FakeRepository()
    private val player = FakePlayer()
    private lateinit var vision: FakeVision

    private fun viewModel() =
        DrivingViewModel(repository, player) { listener ->
            FakeVision(listener).also { vision = it }
        }

    private val target =
        TrackedObject(
            trackId = 1,
            vehicleClass = VehicleClass.CAR,
            confidence = 0.9f,
            box = boxAt(12.0),
            inFrontZone = true,
            motion = MotionState(12.0, 8.0, 1.5, TtcStatus.VALID)
        )

    private val danger =
        CollisionSceneState(collisionRisk = CollisionRisk(target, 1.5, WarningSeverity.DANGER))

    private val tooClose =
        CollisionSceneState(distanceRisk = DistanceRisk(target, 12.0, 22.0))

    private fun sign(label: String) = Detection(0, label, 0.8f, RectF())

    private val signsResult = DetectionResult(emptyList(), 640, 480, 0L)

    private fun signsSeen(state: TrafficSceneState) = vision.listener.onSigns(signsResult, state)

    private fun vehiclesSeen(state: CollisionSceneState, frame: VehicleFrame = frame(0L)) =
        vision.listener.onVehicles(frame, state)

    @Test
    fun startsTrackingAndShowsGpsStatus() {
        val viewModel = viewModel()

        assertTrue(repository.isTripRunning)
        assertEquals(GpsStatus.GOOD, viewModel.uiState.value.hud.gpsStatus)

        repository.gpsData.value = GpsData(status = GpsStatus.WEAK)
        assertEquals(GpsStatus.WEAK, viewModel.uiState.value.hud.gpsStatus)
    }

    /** Model xe chưa xử lý khung nào thì không có gì để vẽ hộp xe. */
    @Test
    fun vehicleBoxesOnlyAfterFirstFrame() {
        val viewModel = viewModel()

        assertNull(viewModel.uiState.value.vehicleFrame)
        assertNull(viewModel.uiState.value.collision)

        val frame = frame(5L)
        val scene = CollisionSceneState(objects = listOf(target))
        vehiclesSeen(scene, frame)

        assertEquals(frame, viewModel.uiState.value.vehicleFrame)
        assertEquals(scene, viewModel.uiState.value.collision)
        assertTrue(player.played.isEmpty())
    }

    @Test
    fun collisionWarningIsPlayedShownAndSent() {
        val viewModel = viewModel()

        vehiclesSeen(danger)

        assertEquals(
            listOf(
                Played(
                    "collision_danger",
                    "Nguy hiểm! Sắp va chạm với ô tô phía trước",
                    WarningSeverity.DANGER,
                    4_000L
                )
            ),
            player.played
        )
        assertEquals(
            ActiveAlert("Nguy hiểm! Sắp va chạm với ô tô phía trước", WarningSeverity.DANGER),
            viewModel.uiState.value.hud.alert
        )
        assertEquals(listOf("COLLISION"), repository.sent.map { it.warningType })
    }

    /** WarningPlayer chặn lặp thì không hiện banner, không gửi, không đếm. */
    @Test
    fun repeatedWarningIsIgnored() {
        val viewModel = viewModel()

        player.accepts = false
        vehiclesSeen(danger)

        assertNull(viewModel.uiState.value.hud.alert)
        assertTrue(repository.sent.isEmpty())

        viewModel.endTrip()
        assertEquals(listOf(0), repository.ended)
    }

    @Test
    fun alertHidesAfterFourSeconds() = runTest {
        val viewModel = viewModel()

        vehiclesSeen(danger)
        advanceTimeBy(3_999L)
        assertEquals(WarningSeverity.DANGER, viewModel.uiState.value.hud.alert?.severity)

        advanceTimeBy(2L)
        assertNull(viewModel.uiState.value.hud.alert)
    }

    /** Cảnh báo mới thay banner cũ và được hiện đủ 4 giây, kể cả khi trùng nội dung. */
    @Test
    fun newAlertRestartsTimer() = runTest {
        val viewModel = viewModel()

        vehiclesSeen(danger)
        advanceTimeBy(3_000L)
        vehiclesSeen(danger)
        advanceTimeBy(3_000L)
        assertEquals(WarningSeverity.DANGER, viewModel.uiState.value.hud.alert?.severity)

        vehiclesSeen(tooClose)
        assertEquals(WarningSeverity.ATTENTION, viewModel.uiState.value.hud.alert?.severity)

        advanceTimeBy(4_001L)
        assertNull(viewModel.uiState.value.hud.alert)
    }

    @Test
    fun signsAndLightAreShown() {
        val viewModel = viewModel()
        val signs = listOf(sign("W.224"))

        signsSeen(TrafficSceneState(currentSigns = signs, lightColor = TrafficLightColor.GREEN))

        val state = viewModel.uiState.value
        assertEquals(signs, state.hud.signs)
        assertEquals(TrafficLightColor.GREEN, state.hud.lightColor)
        assertEquals(signsResult, state.detection)
        assertTrue(player.played.isEmpty())
    }

    /** Đọc tên biển mới (bỏ biển không có tên) và màu đèn mới; không tính là cảnh báo. */
    @Test
    fun newSignsAndLightAreRead() {
        val viewModel = viewModel()

        signsSeen(
            TrafficSceneState(
                newSigns = listOf(sign("W.224"), sign("khong_co_ten")),
                newLightColor = TrafficLightColor.RED
            )
        )

        assertEquals(
            listOf(
                Played(
                    "sign_W.224", "Đường người đi bộ cắt ngang",
                    WarningSeverity.ATTENTION, 15_000L
                ),
                Played("light_RED", "Đèn đỏ", WarningSeverity.ATTENTION, 10_000L)
            ),
            player.played
        )
        assertNull(viewModel.uiState.value.hud.alert)
        assertTrue(repository.sent.isEmpty())
    }

    @Test
    fun voiceFollowsSettings() {
        viewModel()

        AppSettings.updateVoiceAlerts(false)
        vehiclesSeen(danger)
        assertFalse(player.voiceEnabled)

        AppSettings.updateVoiceAlerts(true)
        vehiclesSeen(danger)
        assertTrue(player.voiceEnabled)
    }

    @Test
    fun modelErrorsAreShown() {
        val viewModel = viewModel()

        vision.listener.onSignsError("lỗi biển báo")
        vision.listener.onVehiclesError("lỗi xe")

        assertEquals("lỗi biển báo", viewModel.uiState.value.hud.detectionError)
        assertEquals("lỗi xe", viewModel.uiState.value.hud.vehicleError)
    }

    /** Chọn đo từng vật mà không đo được thì phải báo, không âm thầm đổi cách tính. */
    @Test
    fun tellsWhenDistanceFallsBackToClassHeight() {
        val viewModel = viewModel()
        val byClass = CollisionSceneState()
        val byObject = CollisionSceneState(geometryApplied = true)

        fun notice(state: CollisionSceneState): String? {
            vehiclesSeen(state)
            return viewModel.uiState.value.hud.distanceNotice
        }

        // Mặc định theo loại vật: không có gì để báo
        assertNull(notice(byClass))

        AppSettings.updateDistanceMethod(DistanceMethod.OBJECT_HEIGHT)
        val notCalibrated = "Xe chưa hiệu chỉnh, khoảng cách tính theo loại vật"
        assertEquals(notCalibrated, notice(byClass))

        AppSettings.addVehicle("Vios", 2.0, cameraHeightMeters = 1.3)
        assertEquals(notCalibrated, notice(byClass))

        AppSettings.updateCameraGeometry(CameraGeometry(1.3, -24.0, true))
        assertEquals(
            "Khung hình khác lúc hiệu chỉnh, khoảng cách tính theo loại vật",
            notice(byClass)
        )
        assertNull(notice(byObject))
    }

    @Test
    fun endTripReportsWarningCount() = runTest {
        val viewModel = viewModel()
        val gate = CompletableDeferred<Unit>()

        vehiclesSeen(danger)
        vehiclesSeen(tooClose)

        repository.endGate = gate
        viewModel.endTrip()
        viewModel.endTrip()

        assertTrue(viewModel.uiState.value.hud.isEndingTrip)
        assertFalse(viewModel.uiState.value.isTripEnded)

        gate.complete(Unit)
        runCurrent()

        assertEquals(listOf(2), repository.ended)
        assertFalse(viewModel.uiState.value.hud.isEndingTrip)
        assertTrue(viewModel.uiState.value.isTripEnded)
    }

    @Test
    fun endTripErrorStaysOnScreen() {
        val viewModel = viewModel()

        repository.endError = IllegalStateException()
        viewModel.endTrip()

        assertEquals("Không thể kết thúc hành trình", viewModel.uiState.value.hud.endTripError)
        assertFalse(viewModel.uiState.value.hud.isEndingTrip)
        assertFalse(viewModel.uiState.value.isTripEnded)

        repository.endError = null
        viewModel.endTrip()

        assertNull(viewModel.uiState.value.hud.endTripError)
        assertTrue(viewModel.uiState.value.isTripEnded)
    }

    private fun leaveScreen(viewModel: DrivingViewModel) {
        ViewModelStore().apply {
            put("driving", viewModel)
            clear()
        }
    }

    /** Phiên hết hạn khi đang lái: kết thúc chuyến trên máy, giữ số cảnh báo. */
    @Test
    fun signedOutWhileDrivingEndsTripLater() {
        val viewModel = viewModel()

        vehiclesSeen(danger)
        repository.isLoggedIn = false
        leaveScreen(viewModel)

        assertEquals(listOf(1), repository.endedLater)
        assertTrue(vision.closed)
        assertTrue(player.released)
    }

    /** Còn đăng nhập mà rời màn (vd. hệ thống dừng app): chuyến vẫn chạy, chỉ đóng model. */
    @Test
    fun leavingWhileSignedInKeepsTripRunning() {
        val viewModel = viewModel()

        leaveScreen(viewModel)

        assertTrue(repository.endedLater.isEmpty())
        assertTrue(repository.isTripRunning)
        assertTrue(vision.closed)
        assertTrue(player.released)
    }
}
