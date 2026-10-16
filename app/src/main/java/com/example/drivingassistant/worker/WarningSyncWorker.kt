package com.example.drivingassistant.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.drivingassistant.data.local.AppDatabase
import com.example.drivingassistant.network.RetrofitClient
import com.example.drivingassistant.network.WarningCreateRequest
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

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