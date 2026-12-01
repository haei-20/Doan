package com.example.drivingassistant.data.repository

import android.content.Context
import com.example.drivingassistant.collision.CollisionWarning
import com.example.drivingassistant.data.local.AuthSession
import com.example.drivingassistant.model.GpsData
import com.example.drivingassistant.network.WarningSender
import com.example.drivingassistant.service.TripTracking
import com.example.drivingassistant.worker.TripSync
import kotlinx.coroutines.flow.StateFlow

/** Hành trình đang chạy: GPS, kết thúc chuyến, gửi cảnh báo. */
interface DrivingRepository {

    val gpsData: StateFlow<GpsData>

    val isTripRunning: Boolean

    val isLoggedIn: Boolean

    /** Đang chạy rồi thì không làm gì. */
    fun startTracking()

    /** Kết thúc trên máy (không cần mạng) rồi thử gửi máy chủ; chưa gửi được thì tự gửi sau. */
    suspend fun endTrip(warningCount: Int)

    /** Kết thúc trên máy, việc gửi để lúc có mạng và đã đăng nhập. */
    fun endTripLater(warningCount: Int)

    /** Gửi cảnh báo kèm vị trí và tốc độ hiện tại; mất mạng thì lưu lại gửi sau. */
    suspend fun sendWarning(warning: CollisionWarning)
}

class DeviceDrivingRepository(
    context: Context
) : DrivingRepository {

    private val appContext = context.applicationContext

    // GPS + quãng đường nằm ở TripTracking (chạy kèm dịch vụ nền),
    // không mất khi giao diện dựng lại hay khi chuyển sang app khác
    override val gpsData: StateFlow<GpsData>
        get() = TripTracking.gpsData

    override val isTripRunning: Boolean
        get() = TripTracking.isRunning

    override val isLoggedIn: Boolean
        get() = AuthSession.isLoggedIn

    override fun startTracking() {
        TripTracking.start(appContext)
    }

    override suspend fun endTrip(warningCount: Int) {
        TripTracking.finish(appContext, warningCount)
        TripSync.syncNowOrLater(appContext)
    }

    override fun endTripLater(warningCount: Int) {
        TripTracking.finish(appContext, warningCount)
        TripSync.schedule(appContext)
    }

    override suspend fun sendWarning(warning: CollisionWarning) {
        val gps = gpsData.value

        WarningSender.sendWarning(
            context = appContext,
            warningType = warning.warningType,
            severity = warning.severity.name,
            message = warning.message,
            speedKmh = gps.speedKmh.toDouble(),
            latitude = gps.latitude,
            longitude = gps.longitude,
            confidence = warning.confidence.toDouble(),
            details = warning.details
        )
    }
}
