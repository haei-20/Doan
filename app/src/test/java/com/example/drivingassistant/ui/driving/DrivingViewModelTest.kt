package com.example.drivingassistant.ui.driving

import android.graphics.RectF
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewModelScope
import com.example.drivingassistant.collision.CollisionRisk
import com.example.drivingassistant.collision.CollisionSceneState
import com.example.drivingassistant.collision.DistanceRisk
import com.example.drivingassistant.collision.MotionState
import com.example.drivingassistant.collision.TrackedObject
import com.example.drivingassistant.collision.TtcStatus
import com.example.drivingassistant.collision.VehicleClass
import com.example.drivingassistant.collision.VehicleFrame
import com.example.drivingassistant.collision.boxAt
import com.example.drivingassistant.collision.frame
import com.example.drivingassistant.data.local.AuthSession
import com.example.drivingassistant.data.model.GpsData
import com.example.drivingassistant.data.model.GpsStatus
import com.example.drivingassistant.data.model.WarningSeverity
import com.example.drivingassistant.data.repository.AuthRepository
import com.example.drivingassistant.data.repository.SettingsRepository
import com.example.drivingassistant.detection.Detection
import com.example.drivingassistant.detection.DetectionResult
import com.example.drivingassistant.detection.DrivingVision
import com.example.drivingassistant.detection.TrafficLightColor
import com.example.drivingassistant.detection.TrafficSceneState
import com.example.drivingassistant.service.WarningPlayer
import com.example.drivingassistant.testing.FakeApi
import com.example.drivingassistant.testing.MainDispatcherRule
import com.example.drivingassistant.testing.signIn
import com.example.drivingassistant.detection.CameraFrame
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.Executor

@OptIn(ExperimentalCoroutinesApi::class)
class DrivingViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private data class Sent(
        val warningType: String,
        val severity: String,
        val message: String,
        val speedKmh: Double?,
        val latitude: Double?,
        val longitude: Double?,
        val details: Map<String, Any>?
    )

    private class FakeTrip : DrivingTrip {
        override val gpsData =
            MutableStateFlow(
                GpsData(latitude = 21.0, longitude = 105.8, speedKmh = 40f, status = GpsStatus.GOOD)
            )

        override var isTracking = false
        override var warningCount = 0
        override val autoEnded = MutableStateFlow(false)

        val sent = mutableListOf<Sent>()
        val finished = mutableListOf<Int>()
        val finishedLater = mutableListOf<Int>()

        var finishError: Exception? = null
        var finishGate: CompletableDeferred<Unit>? = null

        override fun startTracking() {
            isTracking = true
        }

        override suspend fun finishTrip(warningCount: Int) {
            finished += warningCount
            finishGate?.await()
            finishError?.let { throw it }
            isTracking = false
        }

        override fun finishTripLater(warningCount: Int) {
            finishedLater += warningCount
            isTracking = false
        }

        override suspend fun sendWarning(
            warningType: String,
            severity: String,
            message: String,
            speedKmh: Double?,
            latitude: Double?,
            longitude: Double?,
            details: Map<String, Any>?
        ): Boolean {
            sent += Sent(warningType, severity, message, speedKmh, latitude, longitude, details)
            return true
        }
    }

    private data class Played(
        val key: String,
        val message: String,
        val severity: WarningSeverity,
        val cooldownMs: Long,
        val voiceEnabled: Boolean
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
            played += Played(warningKey, message, severity, cooldownMs, voiceEnabled)
            return accepts
        }

        override fun release() {
            released = true
        }
    }

    private class FakeVision(val listener: DrivingVision.Listener) : DrivingVision {
        override val executor = Executor { it.run() }

        var closed = false

        override var needsFrame = true

        override fun analyze(frame: CameraFrame) = Unit

        override fun close() {
            closed = true
        }
    }

    private val trip = FakeTrip()
    private val player = FakePlayer()
    private val settingsRepository = SettingsRepository()
    private val authRepository = AuthRepository(FakeApi())
    private lateinit var vision: FakeVision

    private val viewModels = mutableListOf<DrivingViewModel>()

    private fun createViewModel() =
        DrivingViewModel(trip, authRepository, settingsRepository, player) { listener ->
            FakeVision(listener).also { vision = it }
        }.also { viewModels += it }

    @Before
    fun setUp() {
        signIn()
    }

    // Dừng coroutine lắng nghe GPS của ViewModel, không để rò sang test sau
    @After
    fun tearDown() {
        viewModels.forEach { it.viewModelScope.cancel() }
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

    private fun leaveScreen(viewModel: DrivingViewModel) {
        ViewModelStore().apply {
            put("driving", viewModel)
            clear()
        }
    }

    @Test
    fun startsTrackingAndFollowsGpsStatus() {
        val viewModel = createViewModel()

        assertTrue(trip.isTracking)
        assertEquals(GpsStatus.GOOD, viewModel.uiState.value.gpsStatus)

        trip.gpsData.value = GpsData(status = GpsStatus.WEAK)

        assertEquals(GpsStatus.WEAK, viewModel.uiState.value.gpsStatus)
    }

    /** Camera gửi ảnh trên luồng nhận ảnh của vision và bỏ khung khi mọi model đang bận. */
    @Test
    fun frameExecutorComesFromVision() {
        val viewModel = createViewModel()

        assertEquals(vision.executor, viewModel.frameExecutor)
        assertTrue(viewModel.needsFrame())

        vision.needsFrame = false
        assertFalse(viewModel.needsFrame())
    }

    @Test
    fun showDetectionsFollowsSettings() {
        val viewModel = createViewModel()

        assertTrue(viewModel.showDetections.value)

        settingsRepository.updateShowDetections(false)

        assertFalse(viewModel.showDetections.value)
    }

    /** Model xe chưa xử lý khung nào thì không có gì để vẽ hộp xe. */
    @Test
    fun vehicleProcessedOnlyAfterFirstFrame() {
        val viewModel = createViewModel()

        assertFalse(viewModel.uiState.value.vehicleProcessed)
        assertNull(viewModel.uiState.value.vehicleFrame)

        val frame = frame(5L)
        val scene = CollisionSceneState(objects = listOf(target))
        vehiclesSeen(scene, frame)

        val state = viewModel.uiState.value
        assertTrue(state.vehicleProcessed)
        assertEquals(frame, state.vehicleFrame)
        assertEquals(scene, state.collisionState)
        assertTrue(player.played.isEmpty())
        assertTrue(trip.sent.isEmpty())
    }

    @Test
    fun collisionWarningIsPlayedAndSentWithGps() {
        createViewModel()

        vehiclesSeen(danger)

        assertEquals(
            listOf(
                Played(
                    "collision_danger",
                    "Nguy hiểm! Sắp va chạm với ô tô phía trước",
                    WarningSeverity.DANGER,
                    4_000L,
                    true
                )
            ),
            player.played
        )

        assertEquals(1, trip.sent.size)
        val sent = trip.sent.single()
        assertEquals("COLLISION", sent.warningType)
        assertEquals("DANGER", sent.severity)
        assertEquals("Nguy hiểm! Sắp va chạm với ô tô phía trước", sent.message)
        assertEquals(40.0, sent.speedKmh!!, 1e-9)
        assertEquals(21.0, sent.latitude!!, 1e-9)
        assertEquals(105.8, sent.longitude!!, 1e-9)
        assertEquals(8.0, sent.details!!["closing_speed_mps"])
    }

    @Test
    fun distanceWarningIsPlayedAndSent() {
        createViewModel()

        vehiclesSeen(tooClose)

        assertEquals(
            listOf(
                Played(
                    "distance",
                    "Giữ khoảng cách an toàn với xe phía trước",
                    WarningSeverity.ATTENTION,
                    10_000L,
                    true
                )
            ),
            player.played
        )
        assertEquals(listOf("DISTANCE"), trip.sent.map { it.warningType })
    }

    /** Cảnh báo vừa phát hiện lên banner; hết giờ thì ẩn, trừ khi đã có cảnh báo mới thay. */
    @Test
    fun playedWarningShowsBannerUntilTimeout() {
        val viewModel = createViewModel()

        vehiclesSeen(danger)

        val first = viewModel.uiState.value.activeAlert!!
        assertEquals("Nguy hiểm! Sắp va chạm với ô tô phía trước", first.message)
        assertEquals(WarningSeverity.DANGER, first.severity)

        vehiclesSeen(tooClose)

        val second = viewModel.uiState.value.activeAlert!!
        assertEquals("Giữ khoảng cách an toàn với xe phía trước", second.message)
        assertTrue(second.id != first.id)

        // Hẹn giờ của banner cũ hết: không ẩn banner mới
        viewModel.onAlertTimeout(first.id)
        assertEquals(second, viewModel.uiState.value.activeAlert)

        viewModel.onAlertTimeout(second.id)
        assertEquals(null, viewModel.uiState.value.activeAlert)
    }

    /** WarningPlayer chặn lặp (cooldown) thì không hiện banner. */
    @Test
    fun ignoredWarningShowsNoBanner() {
        val viewModel = createViewModel()

        player.accepts = false
        vehiclesSeen(danger)

        assertEquals(null, viewModel.uiState.value.activeAlert)
    }

    /** Va chạm ưu tiên trước khoảng cách, tối đa 1 cảnh báo mỗi khung hình. */
    @Test
    fun oneWarningPerFrame() {
        createViewModel()

        vehiclesSeen(danger.copy(distanceRisk = tooClose.distanceRisk))

        assertEquals(listOf("collision_danger"), player.played.map { it.key })
        assertEquals(listOf("COLLISION"), trip.sent.map { it.warningType })
    }

    /** WarningPlayer chặn lặp (cooldown) thì không gửi, không đếm. */
    @Test
    fun repeatedWarningIsIgnored() {
        val viewModel = createViewModel()

        player.accepts = false
        vehiclesSeen(danger)

        assertEquals(1, player.played.size)
        assertTrue(trip.sent.isEmpty())

        viewModel.endTrip()

        assertEquals(listOf(0), trip.finished)
    }

    @Test
    fun signsAndLightAreShown() {
        val viewModel = createViewModel()
        val signs = listOf(sign("W.224"))
        val scene = TrafficSceneState(currentSigns = signs, lightColor = TrafficLightColor.GREEN)

        signsSeen(scene)

        val state = viewModel.uiState.value
        assertEquals(scene, state.sceneState)
        assertEquals(signsResult, state.detectionResult)
        assertTrue(player.played.isEmpty())
    }

    /** Đọc tên biển mới (bỏ biển không có tên) và màu đèn mới; không tính là cảnh báo. */
    @Test
    fun newSignsAndLightAreRead() {
        val viewModel = createViewModel()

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
                    WarningSeverity.ATTENTION, 15_000L, true
                ),
                Played("light_RED", "Đèn đỏ", WarningSeverity.ATTENTION, 10_000L, true)
            ),
            player.played
        )
        assertTrue(trip.sent.isEmpty())

        viewModel.endTrip()

        assertEquals(listOf(0), trip.finished)
    }

    @Test
    fun voiceFollowsSettings() {
        createViewModel()

        settingsRepository.updateVoiceAlerts(false)
        vehiclesSeen(danger)

        settingsRepository.updateVoiceAlerts(true)
        signsSeen(TrafficSceneState(newLightColor = TrafficLightColor.YELLOW))

        assertEquals(listOf(false, true), player.played.map { it.voiceEnabled })
    }

    @Test
    fun modelErrorsAreShown() {
        val viewModel = createViewModel()

        vision.listener.onSignsError("lỗi biển báo")
        vision.listener.onVehiclesError("lỗi xe")

        assertEquals("lỗi biển báo", viewModel.uiState.value.detectionError)
        assertEquals("lỗi xe", viewModel.uiState.value.vehicleError)
    }

    @Test
    fun endTripReportsWarningCount() = runTest {
        val viewModel = createViewModel()
        val gate = CompletableDeferred<Unit>()

        vehiclesSeen(danger)
        vehiclesSeen(tooClose)

        trip.finishGate = gate
        viewModel.endTrip()
        viewModel.endTrip()

        assertTrue(viewModel.uiState.value.isEndingTrip)
        assertFalse(viewModel.uiState.value.tripEnded)

        gate.complete(Unit)
        runCurrent()

        assertEquals(listOf(2), trip.finished)
        assertFalse(viewModel.uiState.value.isEndingTrip)
        assertTrue(viewModel.uiState.value.tripEnded)

        viewModel.onNavigated()

        assertFalse(viewModel.uiState.value.tripEnded)
    }

    /** Rời app quá 1 phút: hành trình đã tự kết thúc, màn lái xe chuyển sang Tổng kết. */
    @Test
    fun autoEndedTripOpensSummaryWithoutFinishingAgain() {
        val viewModel = createViewModel()
        assertFalse(viewModel.uiState.value.tripEnded)

        trip.isTracking = false
        trip.autoEnded.value = true

        assertTrue(viewModel.uiState.value.tripEnded)
        assertTrue(trip.finished.isEmpty())
        assertTrue(trip.finishedLater.isEmpty())
    }

    /** Màn lái xe bị dựng lại giữa chuyến thì số cảnh báo vẫn đếm tiếp. */
    @Test
    fun warningCountSurvivesNewViewModel() {
        leaveScreen(createViewModel().also { vehiclesSeen(danger) })

        val viewModel = createViewModel()
        vehiclesSeen(danger)
        viewModel.endTrip()

        assertEquals(listOf(2), trip.finished)
    }

    @Test
    fun endTripErrorStaysOnScreen() {
        val viewModel = createViewModel()

        trip.finishError = IllegalStateException()
        viewModel.endTrip()

        assertEquals(DrivingViewModel.END_TRIP_ERROR, viewModel.uiState.value.endTripError)
        assertEquals("Không thể kết thúc hành trình", DrivingViewModel.END_TRIP_ERROR)
        assertFalse(viewModel.uiState.value.isEndingTrip)
        assertFalse(viewModel.uiState.value.tripEnded)

        trip.finishError = null
        viewModel.endTrip()

        assertNull(viewModel.uiState.value.endTripError)
        assertTrue(viewModel.uiState.value.tripEnded)
    }

    /** Phiên hết hạn khi đang lái: kết thúc chuyến trên máy, giữ số cảnh báo. */
    @Test
    fun signedOutWhileDrivingFinishesTripLater() {
        val viewModel = createViewModel()

        vehiclesSeen(danger)
        AuthSession.clear()
        leaveScreen(viewModel)

        assertEquals(listOf(1), trip.finishedLater)
        assertTrue(vision.closed)
        assertTrue(player.released)
    }

    /** Còn đăng nhập mà rời màn (vd. hệ thống dừng app): chuyến vẫn chạy, chỉ đóng model. */
    @Test
    fun leavingWhileSignedInKeepsTripRunning() {
        val viewModel = createViewModel()

        leaveScreen(viewModel)

        assertTrue(trip.finishedLater.isEmpty())
        assertTrue(trip.isTracking)
        assertTrue(vision.closed)
        assertTrue(player.released)
    }

    /** Đã kết thúc bằng nút rồi mới rời màn (kể cả sau khi đăng xuất): không kết thúc lần nữa. */
    @Test
    fun leavingAfterEndTripDoesNotFinishAgain() {
        val viewModel = createViewModel()

        viewModel.endTrip()
        AuthSession.clear()
        leaveScreen(viewModel)

        assertEquals(listOf(0), trip.finished)
        assertTrue(trip.finishedLater.isEmpty())
    }
}
