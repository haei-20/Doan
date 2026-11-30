package com.example.drivingassistant.preview

import com.example.drivingassistant.data.local.VehicleProfile
import com.example.drivingassistant.network.TripDetailResponse
import com.example.drivingassistant.network.TripResponse
import com.example.drivingassistant.network.TripSummary
import com.example.drivingassistant.network.WarningResponse
import com.example.drivingassistant.network.WarningStatsResponse
import com.example.drivingassistant.network.WarningTypeStat
import com.example.drivingassistant.service.TripStats

/**
 * Dữ liệu mẫu cho @Preview. App không dùng nên R8 bỏ khỏi bản release.
 * Mọi số liệu ở đây là giả, chỉ để xem bố cục.
 */
internal object PreviewData {

    val fullName = "Nguyễn Văn A"
    val email = "nguyenvana@example.com"

    // Xe đã hiệu chỉnh camera; xe tải chưa nhập chiều cao camera
    private val car =
        VehicleProfile(
            id = "car",
            name = "Toyota Vios",
            bumperOffsetMeters = 1.8,
            cameraHeightMeters = 1.25,
            referenceHeightMeters = 1.48,
            horizonOffsetPx = -12.0,
            horizonLandscape = true
        )

    private val truck = VehicleProfile(id = "truck", name = "Xe tải nhỏ", bumperOffsetMeters = 0.9)

    val vehicles = listOf(car, truck)

    val summary =
        TripSummary(
            stats = TripStats(
                distanceKm = 18.4,
                durationMs = 45 * 60_000L,
                averageSpeedKmh = 24.5,
                maxSpeedKmh = 62.0
            ),
            warningCount = 4
        )

    /** Mới nhất trước, giống thứ tự app hiển thị. */
    val trips =
        listOf(
            trip(1, "2026-11-29T17:40:00+07:00", "2026-11-29T18:25:00+07:00", 18.4, 24.5, 62.0, car),
            trip(2, "2026-11-29T07:15:00+07:00", "2026-11-29T07:52:00+07:00", 12.1, 19.6, 54.0, car),
            trip(3, "2026-11-27T13:05:00+07:00", "2026-11-27T15:20:00+07:00", 86.7, 38.5, 78.0, truck)
        )

    val stats =
        WarningStatsResponse(
            totalTrips = 3,
            totalWarnings = 9,
            byType = listOf(
                WarningTypeStat("DISTANCE", total = 5, attention = 5, danger = 0),
                WarningTypeStat("COLLISION", total = 4, attention = 3, danger = 1)
            )
        )

    val tripDetail =
        trips.first().let { trip ->
            TripDetailResponse(
                id = trip.id,
                startedAt = trip.startedAt,
                endedAt = trip.endedAt,
                startLatitude = null,
                startLongitude = null,
                endLatitude = null,
                endLongitude = null,
                distanceKm = trip.distanceKm,
                averageSpeedKmh = trip.averageSpeedKmh,
                maxSpeedKmh = trip.maxSpeedKmh,
                createdAt = trip.createdAt,
                vehicleId = trip.vehicleId,
                vehicleName = trip.vehicleName,
                totalWarnings = 4,
                attentionWarnings = 3,
                dangerWarnings = 1,
                warningsByType = mapOf("COLLISION" to 2, "DISTANCE" to 2)
            )
        }

    val warnings =
        listOf(
            warning(4, "COLLISION", "DANGER", "Nguy hiểm! Sắp va chạm với ô tô phía trước", 41.0, "18:12:30"),
            warning(3, "DISTANCE", "ATTENTION", "Giữ khoảng cách an toàn với xe phía trước", 46.0, "18:04:10"),
            warning(2, "COLLISION", "ATTENTION", "Chú ý, xe máy phía trước đang đến gần", 28.0, "17:58:45"),
            warning(1, "DISTANCE", "ATTENTION", "Giữ khoảng cách an toàn với xe phía trước", 37.0, "17:49:20")
        )

    private fun trip(
        id: Long,
        startedAt: String,
        endedAt: String,
        distanceKm: Double,
        averageSpeedKmh: Double,
        maxSpeedKmh: Double,
        vehicle: VehicleProfile
    ) = TripResponse(
        id = id,
        startedAt = startedAt,
        endedAt = endedAt,
        startLatitude = null,
        startLongitude = null,
        endLatitude = null,
        endLongitude = null,
        distanceKm = distanceKm,
        averageSpeedKmh = averageSpeedKmh,
        maxSpeedKmh = maxSpeedKmh,
        createdAt = startedAt,
        vehicleId = vehicle.id,
        vehicleName = vehicle.name
    )

    private fun warning(
        id: Long,
        type: String,
        severity: String,
        message: String,
        speedKmh: Double,
        time: String
    ) = WarningResponse(
        id = id,
        tripId = 1,
        warningType = type,
        severity = severity,
        message = message,
        speedKmh = speedKmh,
        latitude = null,
        longitude = null,
        confidence = 0.86,
        details = null,
        occurredAt = "2026-11-29T$time+07:00"
    )
}
