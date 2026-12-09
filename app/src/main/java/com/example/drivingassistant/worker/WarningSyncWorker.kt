package com.example.drivingassistant.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.drivingassistant.data.local.AppDatabase
import com.example.drivingassistant.data.local.AuthSession
import com.example.drivingassistant.data.remote.RetrofitClient
import com.example.drivingassistant.data.remote.WarningCreateRequest
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import retrofit2.HttpException

class WarningSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(
    appContext,
    workerParams
) {

    private val gson = Gson()

    private val detailsType =
        object : TypeToken<Map<String, Any>>() {}.type

    override suspend fun doWork(): Result {

        // Worker có thể chạy khi app chưa mở -> tự nạp token đã lưu
        AuthSession.init(applicationContext)

        if (AuthSession.token == null) {
            // Chưa đăng nhập: giữ cảnh báo, đăng nhập lại rồi gửi tiếp
            return Result.retry()
        }

        val dao =
            AppDatabase
                .getInstance(applicationContext)
                .pendingWarningDao()

        val pendingWarnings =
            dao.getAll()

        if (pendingWarnings.isEmpty()) {
            return Result.success()
        }

        for (warning in pendingWarnings) {

            try {

                val details:
                        Map<String, Any>? =
                    warning.detailsJson?.let { json ->
                        gson.fromJson(
                            json,
                            detailsType
                        )
                    }

                RetrofitClient.api.createWarning(
                    tripId = warning.tripId,

                    request = WarningCreateRequest(
                        warningType =
                            warning.warningType,

                        severity =
                            warning.severity,

                        message =
                            warning.message,

                        speedKmh =
                            warning.speedKmh,

                        latitude =
                            warning.latitude,

                        longitude =
                            warning.longitude,

                        confidence =
                            warning.confidence,

                        details =
                            details,

                        occurredAt =
                            warning.occurredAt
                    )
                )

                // Chỉ xóa local sau khi backend nhận thành công
                dao.deleteById(
                    warning.id
                )

            } catch (e: HttpException) {

                if (e.code() == 404 || e.code() == 422) {
                    // Hành trình không còn / không thuộc tài khoản đang đăng nhập,
                    // hoặc dữ liệu hỏng -> gửi lại cũng không được, bỏ cảnh báo này
                    dao.deleteById(warning.id)
                } else {
                    return Result.retry()
                }

            } catch (e: Exception) {

                // Mạng lại mất hoặc backend chưa chạy
                // -> giữ warning trong Room
                // -> WorkManager sẽ thử lại sau
                return Result.retry()
            }
        }

        return Result.success()
    }
}