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
) {
    /**
     * Chỉ các loại app hiện còn phát ([ACTIVE_WARNING_TYPES]), sắp theo tổng giảm dần.
     * Loại đã bỏ (RED_LIGHT, OVER_SPEED) và dữ liệu thử cũ trong DB bị ẩn.
     */
    val activeByType: List<WarningTypeStat>
        get() = byType.orEmpty()
            .filter { it.warningType in ACTIVE_WARNING_TYPES }
            .sortedByDescending { it.total }

    /** Tổng cảnh báo của các loại đang dùng, khớp với [activeByType]. */
    val activeTotal: Int
        get() = activeByType.sumOf { it.total }
}

/** Loại cảnh báo app hiện còn phát (nhánh va chạm). */
val ACTIVE_WARNING_TYPES: Set<String> = setOf("COLLISION", "DISTANCE")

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
