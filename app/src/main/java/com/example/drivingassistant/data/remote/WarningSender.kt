package com.example.drivingassistant.data.remote

import android.content.Context
import com.example.drivingassistant.data.local.AppDatabase
import com.example.drivingassistant.data.local.PendingWarningEntity
import com.google.gson.Gson
import java.time.OffsetDateTime
import com.example.drivingassistant.worker.WarningSyncScheduler

object WarningSender {

    private val gson = Gson()

    suspend fun sendWarning(
        context: Context,
        warningType: String,
        severity: String,
        message: String,
        speedKmh: Double?,
        latitude: Double?,
        longitude: Double?,
        confidence: Double? = null,
        details: Map<String, Any>? = null
    ): Boolean {

        val tripId = TripSession.currentTripId
            ?: return false

        // Chỉ tạo thời gian 1 lần để khi gửi lỗi và lưu local
        // vẫn giữ đúng thời điểm warning xảy ra
        val occurredAt =
            OffsetDateTime.now().toString()

        return try {

            // Thử gửi thẳng lên backend
            RetrofitClient.api.createWarning(
                tripId = tripId,
                request = WarningCreateRequest(
                    warningType = warningType,
                    severity = severity,
                    message = message,
                    speedKmh = speedKmh,
                    latitude = latitude,
                    longitude = longitude,
                    confidence = confidence,
                    details = details,
                    occurredAt = occurredAt
                )
            )

            // Gửi backend thành công
            true

        } catch (e: Exception) {

            // Gửi backend thất bại
            // -> lưu warning vào Room trên điện thoại

            try {

                val database =
                    AppDatabase.getInstance(
                        context.applicationContext
                    )

                val pendingWarning =
                    PendingWarningEntity(
                        tripId = tripId,
                        warningType = warningType,
                        severity = severity,
                        message = message,
                        speedKmh = speedKmh,
                        latitude = latitude,
                        longitude = longitude,
                        confidence = confidence,

                        detailsJson =
                            details?.let {
                                gson.toJson(it)
                            },

                        occurredAt = occurredAt
                    )

                database
                    .pendingWarningDao()
                    .insert(pendingWarning)
                WarningSyncScheduler.schedule(
                    context.applicationContext
                )

            } catch (localException: Exception) {

                // Cả backend và local database đều lỗi
                return false
            }

            // Backend chưa nhận được nhưng warning đã được
            // lưu an toàn trong Room để đồng bộ sau
            false
        }
    }
}