package com.example.drivingassistant.ui.summary

import com.example.drivingassistant.data.remote.TripSummary

/** Trạng thái màn Hoàn thành hành trình. */
data class TripSummaryUiState(
    /** Số liệu chuyến vừa kết thúc; null nếu app vừa khởi động lại. */
    val summary: TripSummary? = null,
    /** Kết thúc lúc mất mạng thì hành trình còn nằm trong máy, chưa có trong Lịch sử. */
    val waitingToSync: Boolean = false
)
