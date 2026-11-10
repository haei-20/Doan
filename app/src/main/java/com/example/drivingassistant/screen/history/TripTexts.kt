package com.example.drivingassistant.screen.history

import com.example.drivingassistant.network.TripResponse
import com.example.drivingassistant.ui.durationBetween
import com.example.drivingassistant.ui.formatDayLabel
import com.example.drivingassistant.ui.formatDecimal
import com.example.drivingassistant.ui.formatDuration
import com.example.drivingassistant.ui.formatTime
import com.example.drivingassistant.ui.parseDateTime

/**
 * Tiêu đề 1 dòng hành trình.
 * withDay = true: "Hôm nay, 08:30"; false: "08:30 – 09:15".
 */
fun tripTitle(trip: TripResponse, withDay: Boolean): String {
    val start = parseDateTime(trip.startedAt)
    val end = parseDateTime(trip.endedAt)

    if (withDay) {
        val day = start?.toLocalDate()?.let { formatDayLabel(it) } ?: "--"
        return "$day, ${formatTime(start)}"
    }

    return if (end != null) {
        "${formatTime(start)} – ${formatTime(end)}"
    } else {
        formatTime(start)
    }
}

/**
 * Dòng phụ: "12,4 km · 45 phút" hoặc "Chưa kết thúc".
 */
fun tripSubtitle(trip: TripResponse): String {
    val start = parseDateTime(trip.startedAt)
    val end = parseDateTime(trip.endedAt) ?: return "Chưa kết thúc"

    return listOfNotNull(
        trip.distanceKm?.let { "${formatDecimal(it)} km" },
        formatDuration(durationBetween(start, end)),
        trip.vehicleCounts?.let { "${it.total} xe" }
    ).joinToString(" · ")
}
