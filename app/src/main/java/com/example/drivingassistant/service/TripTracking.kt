package com.example.drivingassistant.service

import android.content.Context
import android.os.SystemClock
import com.example.drivingassistant.data.local.TripStore
import com.example.drivingassistant.model.GpsData
import com.example.drivingassistant.network.TripEndRequest
import com.example.drivingassistant.network.TripSession
import com.example.drivingassistant.network.TripSummary
import com.example.drivingassistant.network.VehicleCountsDto
import com.example.drivingassistant.worker.TripSync
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.OffsetDateTime

/**
 * Theo dõi GPS và quãng đường của hành trình đang chạy.
 *
 * Nằm ngoài màn hình lái xe để không mất số liệu khi giao diện được dựng lại,
 * và chạy kèm [TripTrackingService] để vẫn nhận GPS khi người dùng
 * chuyển sang app khác (bản đồ, nghe điện thoại).
 * Camera và nhận diện biển báo thì vẫn dừng khi app không hiển thị.
 */
object TripTracking {

    // Lưu số liệu xuống máy mỗi ngần này, để app bị tắt vẫn còn số gần đúng
    private const val SNAPSHOT_INTERVAL_MS = 5000L

    private val _gpsData = MutableStateFlow(GpsData())
    val gpsData: StateFlow<GpsData> = _gpsData.asStateFlow()

    @Volatile
    var isRunning = false
        private set

    private var locationTracker: LocationTracker? = null

    private var statsTracker: TripStatsTracker? = null

    private var lastSnapshotAt = 0L

    /**
     * Gọi trên luồng chính. Đang chạy rồi thì không làm gì.
     */
    fun start(context: Context) {
        if (isRunning) {
            return
        }

        val appContext = context.applicationContext

        isRunning = true
        _gpsData.value = GpsData()
        statsTracker = TripStatsTracker(startTimeMs = SystemClock.elapsedRealtime())
        lastSnapshotAt = 0L

        locationTracker =
            LocationTracker(appContext).also { tracker ->
                tracker.start(::onLocation)
            }

        TripTrackingService.start(appContext)
    }

    private fun onLocation(data: GpsData) {
        _gpsData.value = data

        val now = SystemClock.elapsedRealtime()

        statsTracker?.onLocation(
            latitude = data.latitude,
            longitude = data.longitude,
            speedKmh = data.speedKmh,
            accuracyMeters = data.accuracyMeters,
            timestampMs = now
        )

        if (now - lastSnapshotAt >= SNAPSHOT_INTERVAL_MS) {
            lastSnapshotAt = now
            saveSnapshot(now)
        }
    }

    private fun saveSnapshot(nowMs: Long) {
        val trip = TripStore.active() ?: return
        val stats = statsTracker?.stats(nowMs) ?: return
        val gps = _gpsData.value

        TripStore.saveActive(
            trip.copy(
                distanceKm = stats.distanceKm,
                averageSpeedKmh = stats.averageSpeedKmh,
                maxSpeedKmh = stats.maxSpeedKmh,
                lastLatitude = gps.latitude ?: trip.lastLatitude,
                lastLongitude = gps.longitude ?: trip.lastLongitude,
                lastUpdatedAt = OffsetDateTime.now().toString()
            )
        )
    }

    /**
     * Kết thúc hành trình đang chạy: dừng GPS, lưu lại chờ gửi máy chủ.
     * Gửi lên máy chủ thì gọi [TripSync.syncNowOrLater] sau đó.
     */
    fun finish(
        context: Context,
        warningCount: Int,
        // null: model xe không chạy trong hành trình này (khác với 0 xe)
        vehicleCounts: VehicleCountsDto? = null
    ): TripSummary? {
        val stats =
            statsTracker?.stats(SystemClock.elapsedRealtime())

        val gps = _gpsData.value

        stop(context)

        if (stats == null || !TripSession.hasActiveTrip) {
            return null
        }

        val summary = TripSummary(
            stats = stats,
            warningCount = warningCount,
            vehicleCounts = vehicleCounts
        )

        TripSession.finishTrip(
            endRequest = TripEndRequest(
                endedAt = OffsetDateTime.now().toString(),
                endLatitude = gps.latitude,
                endLongitude = gps.longitude,
                distanceKm = stats.distanceKm,
                averageSpeedKmh = stats.averageSpeedKmh,
                maxSpeedKmh = stats.maxSpeedKmh,
                vehicleCounts = vehicleCounts
            ),
            summary = summary
        )

        return summary
    }

    private fun stop(context: Context) {
        isRunning = false

        locationTracker?.stop()
        locationTracker = null
        statsTracker = null

        TripTrackingService.stop(context.applicationContext)
    }

    /**
     * Mở app mà vẫn còn hành trình dang dở trong máy (lần trước app bị tắt
     * giữa chừng): kết thúc hành trình đó bằng số liệu đã lưu gần nhất.
     */
    fun recoverInterruptedTrip(context: Context) {
        if (isRunning) {
            return
        }

        val trip = TripStore.active() ?: return

        TripStore.finishActive(
            TripEndRequest(
                endedAt = trip.lastUpdatedAt ?: trip.startedAt,
                endLatitude = trip.lastLatitude,
                endLongitude = trip.lastLongitude,
                distanceKm = trip.distanceKm,
                averageSpeedKmh = trip.averageSpeedKmh,
                maxSpeedKmh = trip.maxSpeedKmh
            )
        )

        TripSync.schedule(context)
    }
}
