package com.example.drivingassistant.collision

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackHeightEstimatorTest {

    private fun TrackHeightEstimator.add(box: NormBox, horizonY: Float = HORIZON_Y) =
        addSample(box, horizonY, CAMERA_HEIGHT_M, FOCAL_PX, FRAME_H)

    @Test
    fun measuresChildHeightFromGroundGeometry() {
        val estimator = TrackHeightEstimator()

        repeat(5) { assertTrue(estimator.add(groundBoxAt(10.0, realHeight = 1.1))) }

        val height = estimator.height(VehicleClass.PERSON)

        assertEquals(HeightSource.MEASURED, height.source)
        assertEquals(1.1, height.meters, 0.01)
    }

    @Test
    fun usesClassDefaultUntilEnoughSamples() {
        val estimator = TrackHeightEstimator()

        repeat(4) { estimator.add(groundBoxAt(10.0, realHeight = 1.1)) }

        val height = estimator.height(VehicleClass.PERSON)

        assertEquals(HeightSource.CLASS_DEFAULT, height.source)
        assertEquals(VehicleClass.PERSON.realHeightMeters, height.meters, 1e-9)
    }

    @Test
    fun refusesFramesOutsideGroundRangeOrCutOrAboveHorizon() {
        val estimator = TrackHeightEstimator()

        // Ngoài tầm 4–20 m: lệch góc nghiêng làm sai quá nhiều, hoặc đáy có thể bị nắp capo che
        assertFalse(estimator.add(groundBoxAt(30.0, realHeight = 1.5)))
        assertFalse(estimator.add(groundBoxAt(3.0, realHeight = 1.5)))

        // Đáy hộp trên đường chân trời
        assertFalse(estimator.add(NormBox(0.45f, 0.30f, 0.55f, 0.44f)))

        // Hộp chạm mép dưới
        assertFalse(estimator.add(NormBox(0.40f, 0.60f, 0.60f, 1.0f)))

        assertEquals(0, estimator.sampleCount)
    }

    @Test
    fun medianIgnoresOccasionalPitchedFrame() {
        val estimator = TrackHeightEstimator()

        repeat(4) { estimator.add(groundBoxAt(10.0, realHeight = 1.1)) }

        // 1 khung hình lúc xe chúi đầu: đường chân trời thật thấp hơn 30 px
        val pitched = groundBoxAt(10.0, realHeight = 1.1, horizonY = HORIZON_Y + 30f / FRAME_H)
        assertTrue(estimator.add(pitched))

        assertEquals(1.1, estimator.height(VehicleClass.PERSON).meters, 0.01)
    }

    @Test
    fun samplesOutsideClassRangeAreIgnored() {
        val estimator = TrackHeightEstimator()

        repeat(5) { estimator.add(groundBoxAt(10.0, realHeight = 2.6)) }

        // 2,6 m không hợp lý cho người, hợp lý cho xe tải (lớp của track có thể đổi)
        assertEquals(HeightSource.CLASS_DEFAULT, estimator.height(VehicleClass.PERSON).source)
        assertEquals(2.6, estimator.height(VehicleClass.TRUCK).meters, 0.01)
    }

    @Test
    fun distanceWithMeasuredHeightMatchesTruth() {
        val estimator = TrackHeightEstimator()
        val box = groundBoxAt(12.0, realHeight = 1.1)

        repeat(5) { estimator.add(box) }

        val measured = estimator.height(VehicleClass.PERSON).meters

        val withMeasured = DistanceEstimator.distanceMeters(box, FRAME_H, measured, FOCAL_PX)!!
        val withDefault =
            DistanceEstimator.distanceMeters(
                box, FRAME_H, VehicleClass.PERSON.realHeightMeters, FOCAL_PX
            )!!

        assertEquals(12.0, withMeasured, 0.1)
        // H mặc định 1,65 m: em bé 1,1 m bị đo xa gấp 1,5 lần
        assertEquals(18.0, withDefault, 0.1)
    }
}
