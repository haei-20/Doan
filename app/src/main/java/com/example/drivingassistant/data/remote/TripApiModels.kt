package com.example.drivingassistant.data.remote

import com.google.gson.annotations.SerializedName

data class TripCreateRequest(
    @SerializedName("started_at")
    val startedAt: String,

    @SerializedName("start_latitude")
    val startLatitude: Double? = null,

    @SerializedName("start_longitude")
    val startLongitude: Double? = null,

    // Xe đang chọn lúc bắt đầu (xe chỉ lưu trên điện thoại); null = chưa có xe
    @SerializedName("vehicle_id")
    val vehicleId: String? = null,

    @SerializedName("vehicle_name")
    val vehicleName: String? = null,

    // Điện thoại ghi hành trình (xe lưu riêng theo từng máy)
    @SerializedName("device_id")
    val deviceId: String? = null,

    @SerializedName("device_name")
    val deviceName: String? = null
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
    val createdAt: String,

    // null = hành trình cũ, tạo trước khi có hồ sơ xe
    @SerializedName("vehicle_id")
    val vehicleId: String? = null,

    @SerializedName("vehicle_name")
    val vehicleName: String? = null,

    // null = hành trình cũ, tạo trước khi có thông tin máy
    @SerializedName("device_id")
    val deviceId: String? = null,

    @SerializedName("device_name")
    val deviceName: String? = null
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

    @SerializedName("vehicle_id")
    val vehicleId: String? = null,

    @SerializedName("vehicle_name")
    val vehicleName: String? = null,

    @SerializedName("device_id")
    val deviceId: String? = null,

    @SerializedName("device_name")
    val deviceName: String? = null,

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