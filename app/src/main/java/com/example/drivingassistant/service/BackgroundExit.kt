package com.example.drivingassistant.service

import com.example.drivingassistant.data.model.GpsData

/**
 * Lúc người dùng rời app khi đang có hành trình. Quay lại trong [graceMs] thì hành trình
 * chạy tiếp; quá hạn thì hành trình kết thúc bằng [stats] và [exitedAt] lúc rời app,
 * không tính quãng đường sau đó.
 *
 * leftAtMs: SystemClock.elapsedRealtime() lúc rời app, tính cả khi máy ngủ.
 */
data class BackgroundExit(
    val leftAtMs: Long,
    val exitedAt: String,
    val stats: TripStats,
    // Vị trí lúc rời app: điểm cuối nếu hành trình tự kết thúc
    val gps: GpsData = GpsData(),
    val graceMs: Long = GRACE_MS
) {

    fun isExpired(nowMs: Long): Boolean = nowMs - leftAtMs >= graceMs

    companion object {
        const val GRACE_MS = 60_000L
    }
}
