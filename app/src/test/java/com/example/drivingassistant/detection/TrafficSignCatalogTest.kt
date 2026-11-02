package com.example.drivingassistant.detection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrafficSignCatalogTest {

    @Test
    fun readsSpeedLimitFromLabel() {
        assertEquals(50, TrafficSignCatalog.speedLimitKmh("P.127*50"))
        assertEquals(80, TrafficSignCatalog.speedLimitKmh("P.127*80"))
        assertEquals(120, TrafficSignCatalog.speedLimitKmh("P.127*120"))
        assertNull(TrafficSignCatalog.speedLimitKmh("P.102"))
        assertNull(TrafficSignCatalog.speedLimitKmh("DP.127"))
        assertNull(TrafficSignCatalog.speedLimitKmh("light_red"))
    }

    @Test
    fun recognisesEndOfSpeedLimitSigns() {
        assertTrue(TrafficSignCatalog.endsSpeedLimit("DP.127"))
        assertTrue(TrafficSignCatalog.endsSpeedLimit("DP.135"))
        assertFalse(TrafficSignCatalog.endsSpeedLimit("P.127*60"))
        assertEquals("Hết hạn chế tốc độ tối đa", TrafficSignCatalog.displayName("DP.127"))
    }

    @Test
    fun ignoresOtherSigns() {
        assertTrue(TrafficSignCatalog.isIgnored("sign_other"))
        assertFalse(TrafficSignCatalog.isIgnored("P.102"))
        assertFalse(TrafficSignCatalog.hasName("sign_other"))
    }

    @Test
    fun mapsTrafficLightColors() {
        assertTrue(TrafficSignCatalog.isTrafficLight("light_red"))
        assertFalse(TrafficSignCatalog.isTrafficLight("P.102"))

        assertEquals(TrafficLightColor.RED, TrafficSignCatalog.lightColor("light_red"))
        assertEquals(TrafficLightColor.YELLOW, TrafficSignCatalog.lightColor("light_yellow"))
        assertEquals(TrafficLightColor.GREEN, TrafficSignCatalog.lightColor("light_green"))
        assertNull(TrafficSignCatalog.lightColor("W.224"))
    }

    @Test
    fun buildsDisplayNames() {
        assertEquals("Giới hạn tốc độ (60km/h)", TrafficSignCatalog.displayName("P.127*60"))
        assertEquals("Cấm đi ngược chiều", TrafficSignCatalog.displayName("P.102"))
        assertEquals("Đèn đỏ", TrafficSignCatalog.displayName("light_red"))

        // Nhãn kèm phần phụ sau dấu * có tên riêng theo bộ dữ liệu
        assertEquals("Cấm xe tải", TrafficSignCatalog.displayName("P.106a*Xe tải"))
        assertEquals("Chỉ dành cho xe máy", TrafficSignCatalog.displayName("S.505a*Xe máy"))

        assertEquals("Cấm xe sơ-mi rơ-moóc", TrafficSignCatalog.displayName("B.8a"))

        // Mã chưa có tên -> không hiện / đọc mã khó hiểu
        assertEquals("Biển báo", TrafficSignCatalog.displayName("X.999"))
        assertFalse(TrafficSignCatalog.hasName("X.999"))
    }

    @Test
    fun everyModelLabelHasName() {
        // Unit test chạy trong thư mục module app
        val labels =
            java.io.File("src/main/assets/labels.txt")
                .readLines()
                .map { it.trim() }
                .filter { it.isNotEmpty() }

        // sign_other bị app bỏ qua nên không cần tên
        val missing =
            labels
                .filterNot { TrafficSignCatalog.isIgnored(it) }
                .filterNot { TrafficSignCatalog.hasName(it) }

        assertTrue("labels.txt thiếu sign_other", "sign_other" in labels)

        assertTrue("Nhãn chưa có tên: $missing", missing.isEmpty())
    }

    @Test
    fun stripsExtraPartFromCode() {
        assertEquals("P.106a", TrafficSignCatalog.signCode("P.106a*Xe tải"))
        assertEquals("P.127", TrafficSignCatalog.signCode("P.127*40"))
        assertEquals("Camera", TrafficSignCatalog.signCode("Camera"))
    }

    @Test
    fun ordersSignsByPriority() {
        val labels = listOf("I.409", "W.224", "P.102", "R.303", "P.127*60", "DP.127")

        assertEquals(
            listOf("P.127*60", "DP.127", "P.102", "W.224", "R.303", "I.409"),
            labels.sortedBy { TrafficSignCatalog.priority(it) }
        )
    }
}
