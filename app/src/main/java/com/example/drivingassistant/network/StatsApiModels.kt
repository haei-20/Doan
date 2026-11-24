package com.example.drivingassistant.network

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

/** Thống kê tổng hợp của màn lịch sử; lỗi thì null, không làm hỏng danh sách. */
data class HistoryStats(
    val warnings: WarningStatsResponse?
)
