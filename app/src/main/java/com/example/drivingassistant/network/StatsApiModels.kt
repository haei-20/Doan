package com.example.drivingassistant.network

import com.example.drivingassistant.collision.VehicleClass
import com.google.gson.annotations.SerializedName

/** Kết quả `GET /stats/warnings`. */
data class WarningStatsResponse(
    @SerializedName("total_trips")
    val totalTrips: Int,

    @SerializedName("total_warnings")
    val totalWarnings: Int,

    // Đã sắp theo tổng giảm dần
    @SerializedName("by_type")
    val byType: List<WarningTypeStat>? = null
)

data class WarningTypeStat(
    @SerializedName("warning_type")
    val warningType: String,

    val total: Int,
    val attention: Int,
    val danger: Int
)

/** Kết quả `GET /stats/vehicles`. */
data class VehicleStatsResponse(
    // Số hành trình có đếm xe (khác số hành trình tổng)
    @SerializedName("counted_trips")
    val countedTrips: Int,

    val totals: VehicleCountsDto = VehicleCountsDto()
)

/** Thống kê tổng hợp của màn lịch sử; mỗi phần lỗi riêng, không làm hỏng danh sách. */
data class HistoryStats(
    val warnings: WarningStatsResponse?,
    val vehicles: VehicleStatsResponse?
) {
    val hasError: Boolean get() = warnings == null || vehicles == null
}

/** Số xe theo lớp hiển thị theo thứ tự [VehicleClass.counted]. */
fun VehicleCountsDto.orderedCounts(): List<Pair<VehicleClass, Int>> {
    val map = toMap()
    return VehicleClass.counted.map { it to (map[it] ?: 0) }
}
