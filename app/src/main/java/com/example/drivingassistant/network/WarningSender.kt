package com.example.drivingassistant.network

import java.time.OffsetDateTime

object WarningSender {

    suspend fun sendWarning(
        warningType: String,
        severity: String,
        message: String,
        speedKmh: Double?,
        latitude: Double?,
        longitude: Double?,
        confidence: Double? = null,
        details: Map<String, Any>? = null
    ): Boolean {

        val tripId = TripSession.currentTripId
            ?: return false

        return try {

            RetrofitClient.api.createWarning(
                tripId = tripId,
                request = WarningCreateRequest(
                    warningType = warningType,
                    severity = severity,
                    message = message,
                    speedKmh = speedKmh,
                    latitude = latitude,
                    longitude = longitude,
                    confidence = confidence,
                    details = details,
                    occurredAt = OffsetDateTime.now().toString()
                )
            )

            true

        } catch (e: Exception) {
            false
        }
    }
}