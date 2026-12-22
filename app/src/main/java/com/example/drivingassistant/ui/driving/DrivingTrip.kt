package com.example.drivingassistant.ui.driving

import com.example.drivingassistant.data.model.GpsData
import com.example.drivingassistant.data.repository.TripRepository
import com.example.drivingassistant.data.repository.WarningRepository
import kotlinx.coroutines.flow.StateFlow

/**
 * Phần hành trình mà màn lái xe dùng: GPS, bắt đầu / kết thúc theo dõi, gửi cảnh báo.
 *
 * [TripRepository] và [WarningRepository] gọi dịch vụ nền, WorkManager và Room nên không
 * chạy được trong unit test JVM; ViewModel phụ thuộc interface này để test dùng bản giả.
 * Bản dùng thật là [RepositoryDrivingTrip], chỉ chuyển thẳng sang hai repository.
 */
interface DrivingTrip {

    /** GPS + quãng đường của hành trình đang chạy. */
    val gpsData: StateFlow<GpsData>

    /** Đang theo dõi GPS của 1 hành trình. */
    val isTracking: Boolean

    /** Số cảnh báo đã phát trong hành trình đang chạy. */
    var warningCount: Int

    /** Hành trình đã tự kết thúc vì rời app quá 1 phút. */
    val autoEnded: StateFlow<Boolean>

    /** Gọi trên luồng chính; đang chạy rồi thì bỏ qua. */
    fun startTracking()

    /** Kết thúc trên máy rồi thử gửi máy chủ; chưa gửi được thì tự gửi sau. */
    suspend fun finishTrip(warningCount: Int)

    /** Kết thúc trên máy, việc gửi để lúc có mạng và đã đăng nhập. */
    fun finishTripLater(warningCount: Int)

    /** Không ném lỗi; gửi lỗi thì cảnh báo được lưu lại gửi sau. */
    suspend fun sendWarning(
        warningType: String,
        severity: String,
        message: String,
        speedKmh: Double?,
        latitude: Double?,
        longitude: Double?,
        details: Map<String, Any>?
    ): Boolean
}

class RepositoryDrivingTrip(
    private val tripRepository: TripRepository,
    private val warningRepository: WarningRepository
) : DrivingTrip {

    override val gpsData: StateFlow<GpsData>
        get() = tripRepository.gpsData

    override val isTracking: Boolean
        get() = tripRepository.isTracking

    override var warningCount: Int
        get() = tripRepository.warningCount
        set(value) {
            tripRepository.warningCount = value
        }

    override val autoEnded: StateFlow<Boolean>
        get() = tripRepository.autoEnded

    override fun startTracking() = tripRepository.startTracking()

    override suspend fun finishTrip(warningCount: Int) = tripRepository.finishTrip(warningCount)

    override fun finishTripLater(warningCount: Int) = tripRepository.finishTripLater(warningCount)

    override suspend fun sendWarning(
        warningType: String,
        severity: String,
        message: String,
        speedKmh: Double?,
        latitude: Double?,
        longitude: Double?,
        details: Map<String, Any>?
    ): Boolean =
        warningRepository.sendWarning(
            warningType = warningType,
            severity = severity,
            message = message,
            speedKmh = speedKmh,
            latitude = latitude,
            longitude = longitude,
            details = details
        )
}
