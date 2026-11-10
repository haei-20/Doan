package com.example.drivingassistant.collision

import com.example.drivingassistant.model.WarningSeverity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CollisionPipelineTest {

    @Test
    fun frontZoneKeepsOwnLaneOnly() {
        val zone = FrontZone()

        assertTrue(zone.contains(boxAt(15.0, centerX = 0.5f, bottom = 0.8f)))
        // Làn bên cạnh, gần xe
        assertFalse(zone.contains(boxAt(8.0, centerX = 0.12f, bottom = 0.95f)))
        // Đáy hộp trên đường chân trời
        assertFalse(zone.contains(boxAt(40.0, centerX = 0.5f, bottom = 0.3f)))
    }

    @Test
    fun approachingCarInFrontRaisesCollisionDanger() {
        val pipeline = CollisionPipeline()

        // Xe phía trước tiến lại gần 8 m/s, từ 16 m
        var state = CollisionSceneState()
        for (i in 0..10) {
            state =
                pipeline.process(
                    frame(i * 100L, detection(boxAt(16.0 - 0.8 * i))),
                    calibratedFocalPx = FOCAL_PX,
                    egoSpeedKmh = 30f
                )
        }

        val risk = state.collisionRisk

        assertNotNull(risk)
        // 8 m còn lại / 8 m/s ≈ 1 s < 1,5 s
        assertEquals(WarningSeverity.DANGER, risk!!.severity)
        assertEquals(1.0, risk.ttcSeconds, 0.3)
        assertEquals(state.leadVehicle!!.trackId, risk.target.trackId)
        assertTrue(state.focal!!.calibrated)
    }

    @Test
    fun steadyCarAheadHasNoCollisionRisk() {
        val pipeline = CollisionPipeline()

        var state = CollisionSceneState()
        for (i in 0..10) {
            state = pipeline.process(frame(i * 100L, detection(boxAt(12.0))), FOCAL_PX, 30f)
        }

        assertNull(state.collisionRisk)
        assertEquals(12.0, state.leadVehicle!!.motion.distanceMeters!!, 0.01)
    }

    @Test
    fun approachingCarInNextLaneIsNotACollisionTarget() {
        val pipeline = CollisionPipeline()

        var state = CollisionSceneState()
        for (i in 0..10) {
            state =
                pipeline.process(
                    frame(i * 100L, detection(boxAt(16.0 - 0.8 * i, centerX = 0.1f, bottom = 0.85f))),
                    FOCAL_PX,
                    30f
                )
        }

        assertNull(state.collisionRisk)
        assertNull(state.leadVehicle)
    }

    @Test
    fun closeLeadVehicleAtSpeedRaisesDistanceRisk() {
        val pipeline = CollisionPipeline()

        // 60 km/h -> an toàn 2 s = 33,3 m; xe phía trước ở 20 m
        var state = CollisionSceneState()
        for (i in 0..3) {
            state = pipeline.process(frame(i * 100L, detection(boxAt(20.0))), FOCAL_PX, 60f)
        }

        val risk = state.distanceRisk

        assertNotNull(risk)
        assertEquals(20.0, risk!!.distanceMeters, 0.01)
        assertEquals(33.33, risk.safeDistanceMeters, 0.01)
    }

    @Test
    fun noDistanceRiskWhenSlowOrFarEnough() {
        val slow = CollisionPipeline()
        val far = CollisionPipeline()

        var slowState = CollisionSceneState()
        var farState = CollisionSceneState()

        for (i in 0..3) {
            slowState = slow.process(frame(i * 100L, detection(boxAt(4.0))), FOCAL_PX, 5f)
            farState = far.process(frame(i * 100L, detection(boxAt(40.0))), FOCAL_PX, 60f)
        }

        assertNull(slowState.distanceRisk)
        assertNull(farState.distanceRisk)
    }

    @Test
    fun eachTrackIdIsCountedOnceAndPersonsAreNotCounted() {
        val pipeline = CollisionPipeline()

        val car = detection(boxAt(15.0, centerX = 0.3f))
        val bike = detection(boxAt(10.0, VehicleClass.MOTORCYCLE, centerX = 0.7f), VehicleClass.MOTORCYCLE)
        val person = detection(boxAt(10.0, VehicleClass.PERSON, centerX = 0.9f), VehicleClass.PERSON)

        var state = CollisionSceneState()
        for (i in 0..20) {
            state = pipeline.process(frame(i * 100L, car, bike, person), FOCAL_PX, 30f)
        }

        assertEquals(1, state.vehicleCounts[VehicleClass.CAR])
        assertEquals(1, state.vehicleCounts[VehicleClass.MOTORCYCLE])
        assertEquals(0, state.vehicleCounts[VehicleClass.TRUCK])
        assertFalse(state.vehicleCounts.containsKey(VehicleClass.PERSON))
        assertEquals(VehicleClass.counted.toSet(), state.vehicleCounts.keys)
    }

    @Test
    fun unconfirmedDetectionIsNotReportedOrCounted() {
        val pipeline = CollisionPipeline()

        val state = pipeline.process(frame(0L, detection(boxAt(15.0))), FOCAL_PX, 30f)

        assertTrue(state.objects.isEmpty())
        assertEquals(0, state.vehicleCounts.values.sum())
    }
}
