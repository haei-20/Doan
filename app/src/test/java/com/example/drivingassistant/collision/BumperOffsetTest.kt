package com.example.drivingassistant.collision

import com.example.drivingassistant.data.model.WarningSeverity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/** Khoảng cách và TTC tính tới mũi xe mình thay vì tới camera. */
class BumperOffsetTest {

    private val approaching =
        MotionState(
            distanceMeters = 10.0,
            closingSpeedMps = 5.0,
            ttcSeconds = 2.0,
            ttcStatus = TtcStatus.VALID
        )

    @Test
    fun subtractsOffsetFromDistanceAndTtc() {
        val motion = approaching.fromBumper(2.0)

        assertEquals(8.0, motion.distanceMeters!!, 1e-9)
        // 8 m / 5 m/s
        assertEquals(1.6, motion.ttcSeconds!!, 1e-9)
        assertEquals(5.0, motion.closingSpeedMps!!, 1e-9)
        assertEquals(TtcStatus.VALID, motion.ttcStatus)
    }

    @Test
    fun offsetLongerThanDistanceClampsToZero() {
        val motion = approaching.fromBumper(12.0)

        assertEquals(0.0, motion.distanceMeters!!, 1e-9)
        assertEquals(0.0, motion.ttcSeconds!!, 1e-9)
    }

    @Test
    fun zeroOffsetKeepsCameraDistance() {
        assertSame(approaching, approaching.fromBumper(0.0))
    }

    @Test
    fun notApproachingKeepsNoTtc() {
        val steady =
            MotionState(
                distanceMeters = 12.0,
                closingSpeedMps = 0.1,
                ttcStatus = TtcStatus.NOT_APPROACHING
            ).fromBumper(2.0)

        assertEquals(10.0, steady.distanceMeters!!, 1e-9)
        assertNull(steady.ttcSeconds)
        assertEquals(TtcStatus.NOT_APPROACHING, steady.ttcStatus)
    }

    @Test
    fun noDistanceStaysEmpty() {
        assertEquals(MotionState(), MotionState().fromBumper(2.0))
    }

    @Test
    fun pipelineReportsDistanceToBumper() {
        val pipeline = CollisionPipeline()

        var state = CollisionSceneState()
        for (i in 0..10) {
            state =
                pipeline.process(
                    frame(i * 100L, detection(boxAt(12.0))),
                    calibratedFocalPx = FOCAL_PX,
                    egoSpeedKmh = 30f,
                    bumperOffsetMeters = 2.0
                )
        }

        assertEquals(10.0, state.leadVehicle!!.motion.distanceMeters!!, 0.01)
        assertEquals(2.0, state.bumperOffsetMeters, 1e-9)
    }

    @Test
    fun hoodOffsetTurnsLateAttentionIntoDanger() {

        // Xe phía trước tiến lại gần 4 m/s, từ 12 m: tới camera TTC ≈ 2,1 s (ATTENTION),
        // tới mũi xe (trừ 2 m) TTC ≈ 1,6 s (DANGER)
        fun run(offset: Double): CollisionSceneState {
            val pipeline = CollisionPipeline()
            var state = CollisionSceneState()
            for (i in 0..10) {
                state =
                    pipeline.process(
                        frame(i * 100L, detection(boxAt(12.0 - 0.4 * i))),
                        calibratedFocalPx = FOCAL_PX,
                        egoSpeedKmh = 30f,
                        bumperOffsetMeters = offset
                    )
            }
            return state
        }

        val fromCamera = run(0.0).collisionRisk!!
        val fromBumper = run(2.0).collisionRisk!!

        assertEquals(WarningSeverity.ATTENTION, fromCamera.severity)
        assertEquals(WarningSeverity.DANGER, fromBumper.severity)
        // Chênh đúng offset / tốc độ tiếp cận = 2 m / 4 m/s
        assertEquals(0.5, fromCamera.ttcSeconds - fromBumper.ttcSeconds, 0.05)
    }
}
