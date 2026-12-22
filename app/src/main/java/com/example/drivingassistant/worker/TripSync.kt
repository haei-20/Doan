package com.example.drivingassistant.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.drivingassistant.data.local.AppSettings
import com.example.drivingassistant.data.local.AuthSession
import com.example.drivingassistant.data.local.TripStore
import com.example.drivingassistant.data.remote.RetrofitClient
import com.example.drivingassistant.data.remote.TripCreateRequest
import com.example.drivingassistant.data.repository.VehicleSync
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import retrofit2.HttpException

/**
 * Gửi các hành trình đã kết thúc trên điện thoại lên máy chủ:
 * chưa có trên máy chủ thì tạo trước, rồi gửi phần kết thúc.
 */
object TripSync {

    private const val WORK_NAME = "pending_trip_sync"

    // Màn lái xe và WorkManager có thể gửi cùng lúc -> chạy lần lượt
    private val mutex = Mutex()

    /**
     * true nếu đã gửi hết (hoặc không còn gì để gửi).
     */
    suspend fun syncPending(): Boolean = mutex.withLock {

        if (AuthSession.token == null) {
            return false
        }

        val userId = AuthSession.user?.id

        // Gửi xe trước: hành trình tham chiếu tới xe. Lỗi thì giữ hành trình, thử lại sau
        try {
            VehicleSync.uploadPending(RetrofitClient.api)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return false
        }

        // Hành trình của tài khoản khác giữ lại, đăng nhập đúng tài khoản sẽ gửi tiếp
        val trips =
            TripStore.pending().filter { it.userId == null || it.userId == userId }

        for (trip in trips) {

            val endRequest = trip.endRequest ?: continue

            try {
                var serverId = trip.serverId

                if (serverId == null) {
                    // Hành trình bản cũ chưa gán xe: ghi cho xe đang chọn; chưa có xe thì chờ
                    val vehicleId =
                        trip.vehicleId ?: AppSettings.activeVehicleId ?: continue

                    serverId =
                        RetrofitClient.api.createTrip(
                            TripCreateRequest(
                                startedAt = trip.startedAt,
                                startLatitude = trip.startLatitude,
                                startLongitude = trip.startLongitude,
                                vehicleId = vehicleId
                            )
                        ).id

                    // Lưu ngay để lần sau không tạo trùng hành trình
                    TripStore.updatePending(trip.copy(serverId = serverId))
                }

                RetrofitClient.api.endTrip(serverId, endRequest)

                TripStore.removePending(trip.localId)

            } catch (e: HttpException) {

                // 400: đã kết thúc rồi / dữ liệu sai, 404: không còn hành trình hoặc xe,
                // 422: dữ liệu hỏng -> gửi lại cũng không được, bỏ
                if (e.code() == 400 || e.code() == 404 || e.code() == 422) {
                    TripStore.removePending(trip.localId)
                } else {
                    return false
                }

            } catch (e: Exception) {
                // Mất mạng / máy chủ chưa chạy
                return false
            }
        }

        return TripStore.pending().none { it.userId == null || it.userId == userId }
    }

    /**
     * Thử gửi ngay trong [timeoutMs]; chưa xong thì để WorkManager gửi khi có mạng.
     */
    suspend fun syncNowOrLater(
        context: Context,
        timeoutMs: Long = 5000L
    ) {
        val done = withTimeoutOrNull(timeoutMs) { syncPending() } ?: false

        if (!done) {
            schedule(context)
        }
    }

    fun schedule(context: Context) {
        val request =
            OneTimeWorkRequestBuilder<TripSyncWorker>()
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()

        WorkManager
            .getInstance(context.applicationContext)
            .enqueueUniqueWork(
                WORK_NAME,
                ExistingWorkPolicy.APPEND_OR_REPLACE,
                request
            )
    }
}

class TripSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {

        // Worker có thể chạy khi app chưa mở -> tự nạp dữ liệu đã lưu
        AuthSession.init(applicationContext)
        TripStore.init(applicationContext)

        return if (TripSync.syncPending()) {
            Result.success()
        } else {
            Result.retry()
        }
    }
}
