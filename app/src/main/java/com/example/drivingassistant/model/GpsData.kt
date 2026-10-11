package com.example.drivingassistant.model

enum class GpsStatus {
    WAITING,
    GOOD,
    WEAK,
    NO_PERMISSION
}

data class GpsData(
    val latitude: Double? = null,
    val longitude: Double? = null,
    val speedKmh: Float = 0f,
    val accuracyMeters: Float? = null,
    val status: GpsStatus = GpsStatus.WAITING
)