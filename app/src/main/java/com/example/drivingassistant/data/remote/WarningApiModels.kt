package com.example.drivingassistant.data.remote

import com.google.gson.annotations.SerializedName

data class WarningCreateRequest(
    @SerializedName("warning_type")
    val warningType: String,

    val severity: String,

    val message: String? = null,

    @SerializedName("speed_kmh")
    val speedKmh: Double? = null,

    val latitude: Double? = null,

    val longitude: Double? = null,

    val confidence: Double? = null,

    val details: Map<String, Any>? = null,

    @SerializedName("occurred_at")
    val occurredAt: String? = null
)

data class WarningResponse(
    val id: Long,

    @SerializedName("trip_id")
    val tripId: Long,

    @SerializedName("warning_type")
    val warningType: String,

    val severity: String,

    val message: String?,

    @SerializedName("speed_kmh")
    val speedKmh: Double?,

    val latitude: Double?,

    val longitude: Double?,

    val confidence: Double?,

    val details: Map<String, Any>?,

    @SerializedName("occurred_at")
    val occurredAt: String
)