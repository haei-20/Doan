package com.example.drivingassistant.network

import com.example.drivingassistant.collision.VehicleClass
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
    val createdAt: String,

    // null: hành trình chưa đếm xe (bản app cũ hoặc model xe không chạy)
    @SerializedName("vehicle_counts")
    val vehicleCounts: VehicleCountsDto? = null
)

/**
 * Số phương tiện đếm được trong 1 hành trình, khớp `VehicleCounts` của backend.
 * Khoá trùng [com.example.drivingassistant.collision.VehicleClass.apiKey].
 */
data class VehicleCountsDto(
    val motorcycle: Int = 0,
    val car: Int = 0,
    val truck: Int = 0,
    val bus: Int = 0,
    val bicycle: Int = 0
) {
    /** Đủ 5 lớp theo thứ tự hiển thị [VehicleClass.counted]. */
    fun toMap(): Map<VehicleClass, Int> =
        mapOf(
            VehicleClass.MOTORCYCLE to motorcycle,
            VehicleClass.CAR to car,
            VehicleClass.TRUCK to truck,
            VehicleClass.BUS to bus,
            VehicleClass.BICYCLE to bicycle
        )

    val total: Int get() = motorcycle + car + truck + bus + bicycle

    companion object {
        fun from(counts: Map<VehicleClass, Int>) =
            VehicleCountsDto(
                motorcycle = counts[VehicleClass.MOTORCYCLE] ?: 0,
                car = counts[VehicleClass.CAR] ?: 0,
                truck = counts[VehicleClass.TRUCK] ?: 0,
                bus = counts[VehicleClass.BUS] ?: 0,
                bicycle = counts[VehicleClass.BICYCLE] ?: 0
            )
    }
}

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
    val maxSpeedKmh: Double? = null,

    // null: model xe không chạy trong hành trình này, backend để trống (không phải 0 xe)
    @SerializedName("vehicle_counts")
    val vehicleCounts: VehicleCountsDto? = null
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
    val warningsByType: Map<String, Int>? = null,

    @SerializedName("vehicle_counts")
    val vehicleCounts: VehicleCountsDto? = null
)