package com.example.drivingassistant.data.remote

import com.example.drivingassistant.data.local.AuthSession
import com.example.drivingassistant.data.local.StoredTrip
import com.example.drivingassistant.data.local.TripStore
import com.example.drivingassistant.service.TripStats
import java.util.UUID

/**
 * Tóm tắt hành trình vừa kết thúc, để màn Tổng kết hiển thị.
 */
data class TripSummary(
    val stats: TripStats,
    val warningCount: Int,
    // Tự kết thúc vì rời app quá 1 phút, không phải người dùng bấm Kết thúc
    val autoEnded: Boolean = false
)

/**
 * Hành trình đang chạy, lưu qua [TripStore] để không mất khi app bị tắt.
 */
object TripSession {

    /**
     * Mã hành trình trên máy chủ. null khi không có hành trình
     * hoặc hành trình bắt đầu lúc mất mạng (chưa tạo được trên máy chủ).
     */
    val currentTripId: Long?
        get() = TripStore.active()?.serverId

    val hasActiveTrip: Boolean
        get() = TripStore.active() != null

    var lastSummary: TripSummary? = null
        private set

    fun startTrip(
        serverId: Long?,
        startedAt: String,
        vehicleId: String,
        startLatitude: Double? = null,
        startLongitude: Double? = null
    ) {
        TripStore.saveActive(
            StoredTrip(
                localId = UUID.randomUUID().toString(),
                userId = AuthSession.user?.id,
                serverId = serverId,
                startedAt = startedAt,
                startLatitude = startLatitude,
                startLongitude = startLongitude,
                vehicleId = vehicleId
            )
        )

        lastSummary = null
    }

    /**
     * Kết thúc trên điện thoại; việc gửi lên máy chủ do [com.example.drivingassistant.worker.TripSync] lo.
     */
    fun finishTrip(
        endRequest: TripEndRequest,
        summary: TripSummary
    ) {
        TripStore.finishActive(endRequest)
        lastSummary = summary
    }
}
