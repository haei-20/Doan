package com.example.drivingassistant.network

import com.google.gson.annotations.SerializedName

data class TripCreateRequest(
    @SerializedName("started_at")
    val startedAt: String,

    @SerializedName("start_latitude")
    val startLatitude: Double? = null,

    @SerializedName("start_longitude")
    val startLongitude: Double? = null
)

data class TripResponse(
    val id: Long,

    @SerializedName("started_at")
    val startedAt: String,

    @SerializedName("ended_at")
    val endedAt: String?,

    @SerializedName("start_latitude")
    val startLatitude: Double?,

    @SerializedName("start_longitude")
    val startLongitude: Double?,

    @SerializedName("end_latitude")
    val endLatitude: Double?,

    @SerializedName("end_longitude")
    val endLongitude: Double?,

    @SerializedName("distance_km")
    val distanceKm: Double?,

    @SerializedName("average_speed_kmh")
    val averageSpeedKmh: Double?,

    @SerializedName("max_speed_kmh")
    val maxSpeedKmh: Double?,

    @SerializedName("created_at")
    val createdAt: String
)

data class TripEndRequest(
    @SerializedName("ended_at")
    val endedAt: String,

    @SerializedName("end_latitude")
    val endLatitude: Double? = null,

    @SerializedName("end_longitude")
    val endLongitude: Double? = null,

    @SerializedName("distance_km")
    val distanceKm: Double? = null,

    @SerializedName("average_speed_kmh")
    val averageSpeedKmh: Double? = null,

    @SerializedName("max_speed_kmh")
    val maxSpeedKmh: Double? = null
)

data class TripDetailResponse(
    val id: Long,

    @SerializedName("started_at")
    val startedAt: String,

    @SerializedName("ended_at")
    val endedAt: String?,

    @SerializedName("start_latitude")
    val startLatitude: Double?,

    @SerializedName("start_longitude")
    val startLongitude: Double?,

    @SerializedName("end_latitude")
    val endLatitude: Double?,

    @SerializedName("end_longitude")
    val endLongitude: Double?,

    @SerializedName("distance_km")
    val distanceKm: Double?,

    @SerializedName("average_speed_kmh")
    val averageSpeedKmh: Double?,

    @SerializedName("max_speed_kmh")
    val maxSpeedKmh: Double?,

    @SerializedName("created_at")
    val createdAt: String,

    @SerializedName("total_warnings")
    val totalWarnings: Int,

    @SerializedName("attention_warnings")
    val attentionWarnings: Int,

    @SerializedName("danger_warnings")
    val dangerWarnings: Int,

    // Số cảnh báo theo loại, ví dụ {"RED_LIGHT": 2, "OVER_SPEED": 1}.
    // Backend cũ không có trường này -> null
    @SerializedName("warnings_by_type")
    val warningsByType: Map<String, Int>? = null
)