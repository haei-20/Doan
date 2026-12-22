package com.example.drivingassistant.data.remote

import com.google.gson.annotations.SerializedName

data class TripCreateRequest(
    @SerializedName("started_at")
    val startedAt: String,

    // null khi chưa có GPS
    @SerializedName("start_latitude")
    val startLatitude: Double? = null,

    @SerializedName("start_longitude")
    val startLongitude: Double? = null,

    // Xe đang chọn lúc bắt đầu; phải có trên máy chủ trước
    @SerializedName("vehicle_id")
    val vehicleId: String
)

data class TripResponse(
    val id: Long,

    @SerializedName("started_at")
    val startedAt: String,

    @SerializedName("ended_at")
    val endedAt: String?,

    @SerializedName("vehicle_id")
    val vehicleId: String,

    // Tên hiện tại của xe
    @SerializedName("vehicle_name")
    val vehicleName: String,

    @SerializedName("start_latitude")
    val startLatitude: Double? = null,

    @SerializedName("start_longitude")
    val startLongitude: Double? = null,

    @SerializedName("end_latitude")
    val endLatitude: Double? = null,

    @SerializedName("end_longitude")
    val endLongitude: Double? = null,

    @SerializedName("distance_km")
    val distanceKm: Double?,

    // Máy chủ tính từ quãng đường và thời gian, không lưu trong CSDL
    @SerializedName("average_speed_kmh")
    val averageSpeedKmh: Double?,

    @SerializedName("max_speed_kmh")
    val maxSpeedKmh: Double?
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

    @SerializedName("max_speed_kmh")
    val maxSpeedKmh: Double? = null
)

data class TripDetailResponse(
    val id: Long,

    @SerializedName("started_at")
    val startedAt: String,

    @SerializedName("ended_at")
    val endedAt: String?,

    @SerializedName("vehicle_id")
    val vehicleId: String,

    // Tên hiện tại của xe
    @SerializedName("vehicle_name")
    val vehicleName: String,

    @SerializedName("start_latitude")
    val startLatitude: Double? = null,

    @SerializedName("start_longitude")
    val startLongitude: Double? = null,

    @SerializedName("end_latitude")
    val endLatitude: Double? = null,

    @SerializedName("end_longitude")
    val endLongitude: Double? = null,

    @SerializedName("distance_km")
    val distanceKm: Double?,

    // Máy chủ tính từ quãng đường và thời gian, không lưu trong CSDL
    @SerializedName("average_speed_kmh")
    val averageSpeedKmh: Double?,

    @SerializedName("max_speed_kmh")
    val maxSpeedKmh: Double?,

    @SerializedName("total_warnings")
    val totalWarnings: Int,

    @SerializedName("attention_warnings")
    val attentionWarnings: Int,

    @SerializedName("danger_warnings")
    val dangerWarnings: Int,

    // Số cảnh báo theo loại, ví dụ {"COLLISION": 2, "DISTANCE": 1}.
    // Backend cũ không có trường này -> null
    @SerializedName("warnings_by_type")
    val warningsByType: Map<String, Int>? = null
)
