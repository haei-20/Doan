package com.example.drivingassistant.collision

import com.example.drivingassistant.data.model.WarningSeverity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CollisionWarningsTest {

    private fun target(
        vehicleClass: VehicleClass = VehicleClass.CAR,
        distance: Double? = 12.34,
        closing: Double? = 5.678,
        ttc: Double? = 2.345
    ) = TrackedObject(
        trackId = 7,
        vehicleClass = vehicleClass,
        confidence = 0.83f,
        box = boxAt(12.0),
        inFrontZone = true,
        motion = MotionState(distance, closing, ttc, TtcStatus.VALID)
    )

    private fun state(
        collision: CollisionRisk? = null,
        distance: DistanceRisk? = null,
        calibrated: Boolean = true
    ) = CollisionSceneState(
        collisionRisk = collision,
        distanceRisk = distance,
        focal = FocalLength(500.0, if (calibrated) FocalSource.DEVICE else FocalSource.ESTIMATED)
    )

    @Test
    fun noRiskGivesNoWarning() {
        assertNull(CollisionWarnings.decide(state(), 50f))
    }

    @Test
    fun collisionDangerMessageKeyAndDetails() {
        val t = target()

        val warning =
            CollisionWarnings.decide(
                state(collision = CollisionRisk(t, 1.2, WarningSeverity.DANGER)),
                50f
            )!!

        assertEquals("COLLISION", warning.warningType)
        assertEquals(WarningSeverity.DANGER, warning.severity)
        assertEquals("collision_danger", warning.key)
        assertEquals(4_000L, warning.cooldownMs)
        assertEquals("Nguy hiểm! Sắp va chạm với ô tô phía trước", warning.message)
        assertEquals(0.83f, warning.confidence)

        assertEquals(7, warning.details["track_id"])
        assertEquals("car", warning.details["class"])
        assertEquals(12.3, warning.details["distance_m"])
        assertEquals(1.2, warning.details["ttc_s"])
        assertEquals(5.68, warning.details["closing_speed_mps"])
        assertEquals(true, warning.details["focal_calibrated"])
    }

    @Test
    fun collisionAttentionUsesOwnKeyAndCooldown() {
        val warning =
            CollisionWarnings.decide(
                state(
                    collision = CollisionRisk(
                        target(VehicleClass.PERSON),
                        2.345,
                        WarningSeverity.ATTENTION
                    ),
                    calibrated = false
                ),
                30f
            )!!

        assertEquals("collision_attention", warning.key)
        assertEquals(6_000L, warning.cooldownMs)
        assertEquals("Chú ý, người đi bộ phía trước đang đến gần", warning.message)
        assertEquals(WarningSeverity.ATTENTION, warning.severity)
        assertEquals(2.35, warning.details["ttc_s"])
        assertEquals("person", warning.details["class"])
        assertEquals(false, warning.details["focal_calibrated"])
    }

    @Test
    fun collisionWinsOverDistance() {
        val t = target()

        val warning =
            CollisionWarnings.decide(
                state(
                    collision = CollisionRisk(t, 2.0, WarningSeverity.ATTENTION),
                    distance = DistanceRisk(t, 10.0, 20.0)
                ),
                72f
            )!!

        assertEquals("COLLISION", warning.warningType)
    }

    @Test
    fun distanceWarningDetails() {
        val t = target(distance = 9.96)

        val warning =
            CollisionWarnings.decide(
                state(distance = DistanceRisk(t, 9.96, 22.222)),
                40.04f
            )!!

        assertEquals("DISTANCE", warning.warningType)
        assertEquals(WarningSeverity.ATTENTION, warning.severity)
        assertEquals("distance", warning.key)
        assertEquals(10_000L, warning.cooldownMs)
        assertEquals("Giữ khoảng cách an toàn với xe phía trước", warning.message)

        assertEquals(10.0, warning.details["distance_m"])
        assertEquals(22.2, warning.details["safe_distance_m"])
        assertEquals(40.0, warning.details["speed_kmh"])
        assertEquals(7, warning.details["track_id"])
        assertFalse(warning.details.containsKey("ttc_s"))
        assertTrue(warning.details["focal_calibrated"] as Boolean)
    }

    @Test
    fun missingFocalCountsAsUncalibrated() {
        val t = target()

        val warning =
            CollisionWarnings.decide(
                CollisionSceneState(distanceRisk = DistanceRisk(t, 10.0, 20.0)),
                40f
            )!!

        assertEquals(false, warning.details["focal_calibrated"])
    }
}
