package com.example.drivingassistant.network

import com.example.drivingassistant.service.TripStats

/**
 * Tóm tắt hành trình vừa kết thúc, để màn Tổng kết hiển thị.
 */
data class TripSummary(
    val tripId: Long,
    val stats: TripStats,
    val warningCount: Int,
    // null: model xe không chạy trong hành trình này
    val vehicleCounts: VehicleCountsDto? = null
)

object TripSession {

    var currentTripId: Long? = null
        private set

    var lastSummary: TripSummary? = null
        private set

    fun startTrip(tripId: Long) {
        currentTripId = tripId
        lastSummary = null
    }

    fun finishTrip(summary: TripSummary) {
        lastSummary = summary
        currentTripId = null
    }
}
