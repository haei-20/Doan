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
        assertNull(TrafficSignCatalog.speedLimitKmh("P.102"))
        assertNull(TrafficSignCatalog.speedLimitKmh("light_red"))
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
        assertEquals("Tốc độ tối đa 60 km/h", TrafficSignCatalog.displayName("P.127*60"))
        assertEquals("Cấm đi ngược chiều", TrafficSignCatalog.displayName("P.102"))
        assertEquals("Đèn đỏ", TrafficSignCatalog.displayName("light_red"))

        // Biển kèm phần phụ sau dấu *
        assertEquals("Cấm xe ô tô tải (Xe tải)", TrafficSignCatalog.displayName("P.106a*Xe tải"))

        // Mã chưa có tên -> đọc theo mã
        assertEquals("Biển B.8a", TrafficSignCatalog.displayName("B.8a"))
    }

    @Test
    fun stripsExtraPartFromCode() {
        assertEquals("P.106a", TrafficSignCatalog.signCode("P.106a*Xe tải"))
        assertEquals("P.127", TrafficSignCatalog.signCode("P.127*40"))
        assertEquals("Camera", TrafficSignCatalog.signCode("Camera"))
    }

    @Test
    fun ordersSignsByPriority() {
        val labels = listOf("I.409", "W.224", "P.102", "R.303", "P.127*60")

        assertEquals(
            listOf("P.127*60", "P.102", "W.224", "R.303", "I.409"),
            labels.sortedBy { TrafficSignCatalog.priority(it) }
        )
    }
}
