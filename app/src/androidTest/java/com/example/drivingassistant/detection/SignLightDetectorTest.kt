package com.example.drivingassistant.detection

import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Chạy model thật (assets của app) trên 1 ảnh cố định
 * để kiểm tra luồng nạp model -> tiền xử lý -> suy luận -> hậu xử lý.
 *
 * Ảnh test_speed_limit_40.jpg (960x720) là ảnh tổng hợp:
 * biển P.127 "40" có tâm ở khoảng (0.72, 0.30) của khung hình.
 * Script Python dùng cùng pipeline cho kết quả P.127*40, confidence ~0.97.
 */
@RunWith(AndroidJUnit4::class)
class SignLightDetectorTest {

    private lateinit var detector: SignLightDetector

    @Before
    fun setUp() {
        val appContext =
            InstrumentationRegistry.getInstrumentation().targetContext

        detector = SignLightDetector(appContext)
    }

    @After
    fun tearDown() {
        detector.close()
    }

    @Test
    fun loadsModelWithAllLabels() {
        assertEquals(55, detector.labels.size)
        assertEquals("light_yellow", detector.labels.last())
    }

    @Test
    fun detectsSpeedLimit40OnFixedImage() {
        // Ảnh test nằm trong assets của androidTest, không phải của app
        val testContext =
            InstrumentationRegistry.getInstrumentation().context

        val bitmap =
            testContext.assets.open("test_speed_limit_40.jpg").use {
                BitmapFactory.decodeStream(it)
            }

        val result = detector.detect(bitmap)

        assertTrue(
            "Không nhận ra đối tượng nào",
            result.detections.isNotEmpty()
        )

        val best = result.detections.first()

        assertEquals("P.127*40", best.label)
        assertTrue("Confidence thấp: ${best.confidence}", best.confidence > 0.8f)

        // Box phải nằm đúng chỗ biển trong ảnh
        assertEquals(0.72f, best.box.centerX(), 0.05f)
        assertEquals(0.30f, best.box.centerY(), 0.05f)

        assertEquals(40, TrafficSignCatalog.speedLimitKmh(best.label))
    }
}
