package com.example.drivingassistant.data.repository

import android.content.Context
import com.example.drivingassistant.data.model.GpsData
import com.example.drivingassistant.data.local.AppSettings
import com.example.drivingassistant.data.local.StoredTrip
import com.example.drivingassistant.data.local.TripStore
import com.example.drivingassistant.data.local.VehicleProfile
import com.example.drivingassistant.data.remote.ApiService
import com.example.drivingassistant.data.remote.TripCreateRequest
import com.example.drivingassistant.data.remote.TripDetailResponse
import com.example.drivingassistant.data.remote.TripResponse
import com.example.drivingassistant.data.remote.TripSession
import com.example.drivingassistant.data.remote.TripSummary
import com.example.drivingassistant.data.remote.WarningResponse
import com.example.drivingassistant.data.remote.WarningStatsResponse
import com.example.drivingassistant.service.TripTracking
import com.example.drivingassistant.worker.TripSync
import kotlinx.coroutines.flow.StateFlow
import java.io.IOException
import java.time.OffsetDateTime

/**
 * Hành trình: bắt đầu chuyến mới, theo dõi GPS khi đang lái, kết thúc và gửi lên máy chủ,
 * xem lại các chuyến đã đi.
 *
 * Các hàm mạng là suspend và ném lỗi khi thất bại; ViewModel đổi lỗi bằng `toUserMessage()`.
 */
class TripRepository(
    private val appContext: Context,
    private val api: ApiService
) {

    // ---------------- Xem lại ----------------

    /** Tất cả hành trình (mọi xe), mới nhất trước. */
    suspend fun getTrips(): List<TripResponse> =
        api.getTrips().sortedByDescending { it.startedAt }

    /** vehicleId = null: thống kê tất cả xe. */
    suspend fun getWarningStats(vehicleId: String?): WarningStatsResponse =
        api.getWarningStats(vehicleId)

    suspend fun getTripDetail(tripId: Long): TripDetailResponse =
        api.getTripDetail(tripId = tripId)

    /** Cảnh báo của 1 hành trình, mới nhất trước. */
    suspend fun getTripWarnings(tripId: Long): List<WarningResponse> =
        api.getTripWarnings(tripId = tripId).sortedByDescending { it.occurredAt }

    /** Tóm tắt chuyến vừa kết thúc; null nếu app vừa khởi động lại. */
    val lastSummary: TripSummary?
        get() = TripSession.lastSummary

    /** Hành trình đã kết thúc trên máy nhưng chưa gửi được lên máy chủ. */
    fun pendingTrips(): List<StoredTrip> = TripStore.pending()

    // ---------------- Bắt đầu ----------------

    /**
     * Bắt đầu hành trình của xe [vehicle].
     *
     * Mất mạng (IOException) vẫn bắt đầu được: hành trình lưu trong máy và tự gửi lên máy
     * chủ khi có mạng. Máy chủ trả lỗi (HttpException, 401 thì app tự về màn Đăng nhập)
     * hoặc lỗi khác thì ném ra và không bắt đầu.
     *
     * location: vị trí gần nhất. Đọc lại sau khi gọi máy chủ, vì chờ mạng lâu thì GPS
     * có thể đã bắt được vị trí tốt hơn.
     */
    suspend fun startTrip(vehicle: VehicleProfile, location: () -> GpsData) {
        val startedAt = OffsetDateTime.now().toString()

        var vehicleId = vehicle.id

        val serverId: Long? =
            try {
                // Hành trình tham chiếu tới xe nên xe phải có trên máy chủ trước. Máy chủ có
                // thể bắt đổi mã xe vừa gửi, nên đọc lại xe đang chọn
                VehicleSync.uploadPending(api)
                vehicleId = AppSettings.activeVehicleId ?: vehicleId

                val start = location()

                api.createTrip(
                    TripCreateRequest(
                        startedAt = startedAt,
                        startLatitude = start.latitude,
                        startLongitude = start.longitude,
                        vehicleId = vehicleId
                    )
                ).id
            } catch (e: IOException) {
                null
            }

        val start = location()

        TripSession.startTrip(
            serverId = serverId,
            startedAt = startedAt,
            vehicleId = vehicleId,
            startLatitude = start.latitude,
            startLongitude = start.longitude
        )
    }

    // ---------------- Đang lái ----------------

    /**
     * GPS + quãng đường của hành trình đang chạy. Nằm ở [TripTracking] (chạy kèm dịch vụ
     * nền) nên không mất khi giao diện dựng lại hay khi chuyển sang app khác
     * rồi quay lại trong 1 phút.
     */
    val gpsData: StateFlow<GpsData>
        get() = TripTracking.gpsData

    /** Đang theo dõi GPS của 1 hành trình (vd. mở lại app từ thông báo). */
    val isTracking: Boolean
        get() = TripTracking.isRunning

    /** Số cảnh báo đã phát trong hành trình đang chạy. */
    var warningCount: Int
        get() = TripTracking.warningCount
        set(value) {
            TripTracking.warningCount = value
        }

    /** Hành trình đã tự kết thúc vì rời app quá 1 phút. */
    val autoEnded: StateFlow<Boolean>
        get() = TripTracking.autoEnded

    /** App xuống nền: quá 1 phút không quay lại thì hành trình kết thúc tại lúc này. */
    fun onAppBackground() = TripTracking.onAppBackground()

    fun onAppForeground() = TripTracking.onAppForeground()

    /** Bắt đầu theo dõi GPS và dịch vụ nền. Gọi trên luồng chính; đang chạy rồi thì bỏ qua. */
    fun startTracking() {
        TripTracking.start(appContext)
    }

    /**
     * Kết thúc trên máy trước (không cần mạng), rồi thử gửi máy chủ trong vài giây;
     * chưa gửi được thì WorkManager tự gửi lại khi có mạng.
     */
    suspend fun finishTrip(warningCount: Int) {
        TripTracking.finish(appContext, warningCount)
        TripSync.syncNowOrLater(appContext)
    }

    /**
     * Kết thúc trên máy, việc gửi để WorkManager lo khi có mạng (dùng khi rời màn lái xe vì
     * bị đăng xuất: gửi khi đăng nhập lại).
     */
    fun finishTripLater(warningCount: Int) {
        TripTracking.finish(appContext, warningCount)
        TripSync.schedule(appContext)
    }

    /** Hẹn WorkManager gửi các hành trình đang chờ khi có mạng. */
    fun scheduleSync() {
        TripSync.schedule(appContext)
    }

    /**
     * Mở app: lần trước app bị tắt khi đang lái thì kết thúc hộ hành trình đó;
     * còn hành trình chưa gửi được lên máy chủ thì hẹn gửi khi có mạng.
     */
    fun recoverAfterLaunch() {
        TripTracking.recoverInterruptedTrip(appContext)

        if (TripStore.pending().isNotEmpty()) {
            TripSync.schedule(appContext)
        }
    }
}
