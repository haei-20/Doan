package com.example.drivingassistant.data.repository

import com.example.drivingassistant.data.local.VehicleProfile
import com.example.drivingassistant.model.GpsData
import com.example.drivingassistant.network.ApiService
import com.example.drivingassistant.network.TripCreateRequest
import com.example.drivingassistant.network.TripDetailResponse
import com.example.drivingassistant.network.TripResponse
import com.example.drivingassistant.network.TripSession
import com.example.drivingassistant.network.TripSummary
import com.example.drivingassistant.network.WarningResponse
import com.example.drivingassistant.network.WarningStatsResponse
import java.io.IOException
import java.time.OffsetDateTime

/** Hành trình: bắt đầu chuyến mới, xem lại các chuyến đã đi. */
class TripRepository(
    private val api: ApiService
) {

    /** Tóm tắt chuyến vừa kết thúc; null nếu app vừa khởi động lại. */
    val lastSummary: TripSummary?
        get() = TripSession.lastSummary

    /** Tất cả hành trình, mới nhất trước. */
    suspend fun getTrips(): List<TripResponse> =
        api.getTrips().sortedByDescending { it.startedAt }

    suspend fun getTripDetail(tripId: Long): TripDetailResponse =
        api.getTripDetail(tripId)

    /** Cảnh báo của 1 hành trình, mới nhất trước. */
    suspend fun getTripWarnings(tripId: Long): List<WarningResponse> =
        api.getTripWarnings(tripId).sortedByDescending { it.occurredAt }

    /** vehicleId = null: thống kê tất cả xe. */
    suspend fun getWarningStats(vehicleId: String?): WarningStatsResponse =
        api.getWarningStats(vehicleId)

    /**
     * Bắt đầu hành trình của xe [vehicle] (null = chưa có xe). Mất mạng vẫn bắt đầu được:
     * hành trình lưu trong máy và tự gửi lên máy chủ khi có mạng. Máy chủ trả lỗi thì ném ra.
     *
     * location: vị trí gần nhất. Đọc lại sau khi gọi máy chủ, vì chờ mạng lâu thì GPS
     * có thể đã bắt được vị trí tốt hơn.
     */
    suspend fun startTrip(
        vehicle: VehicleProfile?,
        location: () -> GpsData
    ) {
        val startedAt = OffsetDateTime.now().toString()

        val serverId: Long? =
            try {
                val start = location()

                api.createTrip(
                    TripCreateRequest(
                        startedAt = startedAt,
                        startLatitude = start.latitude,
                        startLongitude = start.longitude,
                        vehicleId = vehicle?.id,
                        vehicleName = vehicle?.name
                    )
                ).id
            } catch (e: IOException) {
                null
            }

        val start = location()

        TripSession.startTrip(
            serverId = serverId,
            startedAt = startedAt,
            startLatitude = start.latitude,
            startLongitude = start.longitude,
            vehicleId = vehicle?.id,
            vehicleName = vehicle?.name
        )
    }
}
