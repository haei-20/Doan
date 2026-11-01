package com.example.drivingassistant.service

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Số liệu của 1 hành trình tính từ GPS.
 */
data class TripStats(
    val distanceKm: Double,
    val durationMs: Long,
    val averageSpeedKmh: Double?,
    val maxSpeedKmh: Double?
)

/**
 * Cộng dồn quãng đường / tốc độ từ các điểm GPS trong lúc lái.
 *
 * GPS điện thoại có nhiễu nên:
 * - bỏ điểm có sai số lớn hơn [maxAccuracyMeters]
 * - xe gần như đứng yên (< [minMovingSpeedKmh]) thì không cộng quãng đường,
 *   tránh vị trí "trôi" làm tăng số km khi dừng đèn đỏ
 * - bỏ đoạn nhảy vị trí vô lý (tốc độ suy ra > [maxPlausibleSpeedKmh])
 */
class TripStatsTracker(
    private val startTimeMs: Long,
    private val maxAccuracyMeters: Float = 30f,
    private val minMovingSpeedKmh: Float = 3f,
    private val maxPlausibleSpeedKmh: Double = 200.0
) {

    // Ghi trên luồng chính (GPS), đọc thêm từ luồng phân tích ảnh
    @Volatile
    var distanceMeters = 0.0
        private set
    private var maxSpeedKmh: Float? = null

    private var lastLatitude: Double? = null
    private var lastLongitude: Double? = null
    private var lastTimeMs = 0L

    fun onLocation(
        latitude: Double?,
        longitude: Double?,
        speedKmh: Float,
        accuracyMeters: Float?,
        timestampMs: Long
    ) {
        if (
            latitude == null ||
            longitude == null ||
            accuracyMeters == null ||
            accuracyMeters > maxAccuracyMeters
        ) {
            return
        }

        if (speedKmh <= maxPlausibleSpeedKmh) {
            maxSpeedKmh = max(maxSpeedKmh ?: 0f, speedKmh)
        }

        val prevLatitude = lastLatitude
        val prevLongitude = lastLongitude

        if (prevLatitude != null && prevLongitude != null) {

            val segmentMeters =
                haversineMeters(prevLatitude, prevLongitude, latitude, longitude)

            val elapsedHours =
                (timestampMs - lastTimeMs) / 3_600_000.0

            val impliedSpeedKmh =
                if (elapsedHours > 0) segmentMeters / 1000.0 / elapsedHours else Double.MAX_VALUE

            if (
                speedKmh >= minMovingSpeedKmh &&
                impliedSpeedKmh <= maxPlausibleSpeedKmh
            ) {
                distanceMeters += segmentMeters
            }
        }

        // Luôn lấy điểm mới làm mốc, kể cả khi đoạn vừa rồi bị bỏ,
        // để 1 điểm nhiễu không làm hỏng các đoạn sau
        lastLatitude = latitude
        lastLongitude = longitude
        lastTimeMs = timestampMs
    }

    fun stats(nowMs: Long): TripStats {

        val durationMs = (nowMs - startTimeMs).coerceAtLeast(0L)
        val distanceKm = distanceMeters / 1000.0

        val averageSpeedKmh =
            if (durationMs > 0 && distanceKm > 0) {
                distanceKm / (durationMs / 3_600_000.0)
            } else {
                null
            }

        return TripStats(
            distanceKm = distanceKm,
            durationMs = durationMs,
            averageSpeedKmh = averageSpeedKmh,
            maxSpeedKmh = maxSpeedKmh?.toDouble()
        )
    }

    companion object {

        private const val EARTH_RADIUS_METERS = 6_371_000.0

        /**
         * Khoảng cách 2 điểm trên mặt đất (mét), công thức haversine.
         */
        fun haversineMeters(
            lat1: Double,
            lon1: Double,
            lat2: Double,
            lon2: Double
        ): Double {
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)

            val a =
                sin(dLat / 2) * sin(dLat / 2) +
                        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                        sin(dLon / 2) * sin(dLon / 2)

            return 2 * EARTH_RADIUS_METERS * asin(sqrt(a))
        }
    }
}
