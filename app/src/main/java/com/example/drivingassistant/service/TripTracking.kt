package com.example.drivingassistant.service

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.example.drivingassistant.data.local.TripStore
import com.example.drivingassistant.data.model.GpsData
import com.example.drivingassistant.data.remote.TripEndRequest
import com.example.drivingassistant.data.remote.TripSession
import com.example.drivingassistant.data.remote.TripSummary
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
 * chuyển sang app khác trong chốc lát (nghe điện thoại).
 * Camera và nhận diện biển báo thì vẫn dừng khi app không hiển thị.
 *
 * Rời app quá 1 phút thì hành trình tự kết thúc tại lúc rời ([BackgroundExit]).
 */
object TripTracking {

    // Lưu số liệu xuống máy mỗi ngần này, để app bị tắt vẫn còn số gần đúng
    private const val SNAPSHOT_INTERVAL_MS = 5000L

    private val _gpsData = MutableStateFlow(GpsData())
    val gpsData: StateFlow<GpsData> = _gpsData.asStateFlow()

    @Volatile
    var isRunning = false
        private set

    /** Số cảnh báo đã phát trong hành trình đang chạy. */
    var warningCount = 0

    private val _autoEnded = MutableStateFlow(false)

    /** Hành trình đã tự kết thúc (rời app quá lâu), màn lái xe phải chuyển sang Tổng kết. */
    val autoEnded: StateFlow<Boolean> = _autoEnded.asStateFlow()

    private var appContext: Context? = null

    // Khác null khi app đang ở nền
    private var backgroundExit: BackgroundExit? = null

    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

    private val endIfExpired = Runnable { finishIfExpired() }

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

        // Màn lái xe được hệ thống dựng lại sau khi hành trình đã kết thúc: không có gì để theo dõi
        if (!TripSession.hasActiveTrip) {
            _autoEnded.value = true
            return
        }

        val appContext = context.applicationContext
        this.appContext = appContext

        isRunning = true
        warningCount = 0
        backgroundExit = null
        _autoEnded.value = false
        _gpsData.value = GpsData()
        statsTracker = TripStatsTracker(startTimeMs = SystemClock.elapsedRealtime())
        lastSnapshotAt = 0L

        locationTracker =
            LocationTracker(appContext).also { tracker ->
                tracker.start(::onLocation)
            }

        TripTrackingService.start(appContext)
    }

    /** App xuống nền (chuyển app khác, về màn hình chính, tắt màn hình). Gọi trên luồng chính. */
    fun onAppBackground() {
        val context = appContext

        if (!isRunning || backgroundExit != null || context == null) {
            return
        }

        val now = SystemClock.elapsedRealtime()
        val exit =
            BackgroundExit(
                leftAtMs = now,
                exitedAt = OffsetDateTime.now().toString(),
                stats = statsTracker?.stats(now) ?: return,
                gps = _gpsData.value
            )

        backgroundExit = exit

        // Lưu ngay để app bị hệ thống tắt lúc ở nền vẫn kết thúc đúng thời điểm rời app
        saveSnapshot(exit.stats, exit.gps, exit.exitedAt)

        mainHandler.postDelayed(endIfExpired, exit.graceMs)
        TripTrackingService.updateNotification(context, leavingApp = true)
    }

    /** App hiện lại: còn trong hạn thì chạy tiếp hành trình, quá hạn thì kết thúc. */
    fun onAppForeground() {
        if (backgroundExit == null || finishIfExpired()) {
            return
        }

        mainHandler.removeCallbacks(endIfExpired)
        backgroundExit = null

        appContext?.let { TripTrackingService.updateNotification(it, leavingApp = false) }
    }

    /** true nếu đã kết thúc hành trình vì rời app quá hạn. */
    private fun finishIfExpired(): Boolean {
        val context = appContext ?: return false
        val exit = backgroundExit ?: return false

        if (!isRunning || !exit.isExpired(SystemClock.elapsedRealtime())) {
            return false
        }

        finish(context, warningCount, autoEnded = true)
        TripSync.schedule(context)

        _autoEnded.value = true
        return true
    }

    private fun onLocation(data: GpsData) {
        // Máy ngủ thì hẹn giờ có thể chạy trễ, nên kiểm tra cả khi có GPS mới
        if (finishIfExpired()) {
            return
        }

        _gpsData.value = data

        val now = SystemClock.elapsedRealtime()

        statsTracker?.onLocation(
            latitude = data.latitude,
            longitude = data.longitude,
            speedKmh = data.speedKmh,
            accuracyMeters = data.accuracyMeters,
            timestampMs = now
        )

        // Ở nền thì giữ nguyên số liệu lúc rời app
        if (backgroundExit == null && now - lastSnapshotAt >= SNAPSHOT_INTERVAL_MS) {
            lastSnapshotAt = now
            statsTracker?.let { saveSnapshot(it.stats(now), data, OffsetDateTime.now().toString()) }
        }
    }

    private fun saveSnapshot(stats: TripStats, gps: GpsData, updatedAt: String) {
        val trip = TripStore.active() ?: return

        TripStore.saveActive(
            trip.copy(
                distanceKm = stats.distanceKm,
                maxSpeedKmh = stats.maxSpeedKmh,
                lastLatitude = gps.latitude ?: trip.lastLatitude,
                lastLongitude = gps.longitude ?: trip.lastLongitude,
                lastUpdatedAt = updatedAt
            )
        )
    }

    /**
     * Kết thúc hành trình đang chạy: dừng GPS, lưu lại chờ gửi máy chủ.
     * Đang ở nền thì kết thúc tại lúc rời app.
     * Gửi lên máy chủ thì gọi [TripSync.syncNowOrLater] sau đó.
     */
    fun finish(
        context: Context,
        warningCount: Int,
        autoEnded: Boolean = false
    ): TripSummary? {
        val exit = backgroundExit

        val stats =
            exit?.stats ?: statsTracker?.stats(SystemClock.elapsedRealtime())

        val gps = exit?.gps ?: _gpsData.value

        stop(context)

        if (stats == null || !TripSession.hasActiveTrip) {
            return null
        }

        val summary = TripSummary(
            stats = stats,
            warningCount = warningCount,
            autoEnded = autoEnded
        )

        TripSession.finishTrip(
            endRequest = TripEndRequest(
                endedAt = exit?.exitedAt ?: OffsetDateTime.now().toString(),
                endLatitude = gps.latitude,
                endLongitude = gps.longitude,
                distanceKm = stats.distanceKm,
                maxSpeedKmh = stats.maxSpeedKmh
            ),
            summary = summary
        )

        return summary
    }

    private fun stop(context: Context) {
        isRunning = false
        backgroundExit = null
        mainHandler.removeCallbacks(endIfExpired)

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
                maxSpeedKmh = trip.maxSpeedKmh
            )
        )

        TripSync.schedule(context)
    }
}
