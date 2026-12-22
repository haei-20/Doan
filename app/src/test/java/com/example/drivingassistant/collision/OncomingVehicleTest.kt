package com.example.drivingassistant.collision

import com.example.drivingassistant.data.model.WarningSeverity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Lọc xe ngược chiều trên đường 2 chiều: xe cùng chiều có tốc độ tiếp cận không quá
 * v_mình, xe ngược chiều thì bằng tổng tốc độ 2 xe.
 */
class OncomingVehicleTest {

    // Đáy hộp 0,5: còn ở xa, đỉnh hình thang (nửa bề rộng ~0,1 quanh tâm 0,5)
    private val farBottom = 0.5f

    /**
     * Mỗi 100 ms xe kia lại gần [closingMps] × 0,1 m, bắt đầu ở [startDistance].
     * Trả về trạng thái sau khung hình cuối.
     */
    private fun run(
        closingMps: Double,
        centerX: Float,
        trustedEgoSpeedKmh: Float?,
        startDistance: Double = 60.0,
        frames: Int = 11,
        vehicleClass: VehicleClass = VehicleClass.CAR,
        bottom: Float = farBottom
    ): CollisionSceneState {
        val pipeline = CollisionPipeline()

        var state = CollisionSceneState()

        for (i in 0 until frames) {
            val distance = startDistance - closingMps * 0.1 * i

            state =
                pipeline.process(
                    frame(
                        i * 100L,
                        detection(boxAt(distance, vehicleClass, centerX = centerX, bottom = bottom), vehicleClass)
                    ),
                    calibratedFocalPx = FOCAL_PX,
                    egoSpeedKmh = trustedEgoSpeedKmh ?: 40f,
                    trustedEgoSpeedKmh = trustedEgoSpeedKmh
                )
        }

        return state
    }

    @Test
    fun oncomingCarOnLeftIsIgnored() {
        // Mình 40 km/h, xe ngược chiều 40 km/h: tiếp cận ~22 m/s, TTC < 2 s nếu không lọc
        val state = run(closingMps = 22.2, centerX = 0.45f, trustedEgoSpeedKmh = 40f)

        assertTrue(state.objects.single().inFrontZone)
        assertTrue(state.objects.single().oncoming)
        assertNull(state.collisionRisk)
        assertNull(state.leadVehicle)
    }

    @Test
    fun withoutTrustedGpsOncomingCarStillWarns() {
        // Không có tốc độ GPS tin được thì không lọc (đây cũng là lỗi báo nhầm ban đầu)
        val state = run(closingMps = 22.2, centerX = 0.45f, trustedEgoSpeedKmh = null)

        assertFalse(state.objects.single().oncoming)
        assertEquals(WarningSeverity.DANGER, state.collisionRisk?.severity)
    }

    @Test
    fun oncomingCarInOwnLaneStillWarns() {
        // Xe ngược chiều lấn sang giữa làn mình: nguy hiểm thật, phải cảnh báo
        val state = run(closingMps = 22.2, centerX = 0.52f, trustedEgoSpeedKmh = 40f)

        assertFalse(state.objects.single().oncoming)
        assertEquals(WarningSeverity.DANGER, state.collisionRisk?.severity)
    }

    @Test
    fun stoppedEgoStillWarns() {
        // Xe mình đứng yên: xe nào lại gần cũng có tốc độ tiếp cận > v_mình , không lọc
        val state = run(closingMps = 11.0, centerX = 0.45f, trustedEgoSpeedKmh = 0f, startDistance = 30.0)

        assertFalse(state.objects.single().oncoming)
        assertNotNull(state.collisionRisk)
    }

    @Test
    fun sameDirectionCarBrakingHardStillWarns() {
        // Mình 40 km/h (11,1 m/s), xe trước phanh gấp gần như đứng lại: tiếp cận ≈ v_mình,
        // vẫn dưới v_mình + 15 km/h nên là xe cùng chiều
        val state =
            run(
                closingMps = 11.1,
                centerX = 0.45f,
                trustedEgoSpeedKmh = 40f,
                startDistance = 30.0,
                bottom = 0.8f
            )

        assertFalse(state.objects.single().oncoming)
        assertEquals(WarningSeverity.DANGER, state.collisionRisk?.severity)
        assertNotNull(state.leadVehicle)
    }

    @Test
    fun pedestrianIsNeverTreatedAsOncoming() {
        val evaluator = CollisionRiskEvaluator()

        val motion =
            MotionState(
                distanceMeters = 20.0,
                closingSpeedMps = 25.0,
                ttcSeconds = 0.8,
                ttcStatus = TtcStatus.VALID
            )

        val box = boxAt(20.0, VehicleClass.PERSON, centerX = 0.4f)

        assertFalse(evaluator.isOncoming(VehicleClass.PERSON, box, motion, trustedEgoSpeedKmh = 40f))
        assertTrue(evaluator.isOncoming(VehicleClass.CAR, box, motion, trustedEgoSpeedKmh = 40f))
    }

    @Test
    fun marginBoundary() {
        val evaluator = CollisionRiskEvaluator()
        val box = boxAt(30.0, centerX = 0.4f)

        fun oncoming(closingKmh: Double) =
            evaluator.isOncoming(
                VehicleClass.CAR,
                box,
                MotionState(30.0, closingKmh / 3.6, 1.0, TtcStatus.VALID),
                trustedEgoSpeedKmh = 40f
            )

        // v_mình 40 + biên 15 = 55 km/h
        assertFalse(oncoming(54.0))
        assertTrue(oncoming(56.0))
    }
}
