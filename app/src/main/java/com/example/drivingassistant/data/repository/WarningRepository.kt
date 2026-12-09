package com.example.drivingassistant.data.repository

import android.content.Context
import com.example.drivingassistant.data.remote.WarningSender

/**
 * Gửi cảnh báo của hành trình đang chạy lên máy chủ (`POST /trips/{id}/warnings`).
 */
class WarningRepository(
    private val appContext: Context
) {

    /**
     * true: máy chủ đã nhận. false: không có hành trình trên máy chủ, hoặc gửi lỗi (khi đó
     * cảnh báo được lưu vào Room và WorkManager gửi lại khi có mạng). Không ném lỗi.
     */
    suspend fun sendWarning(
        warningType: String,
        severity: String,
        message: String,
        speedKmh: Double?,
        latitude: Double?,
        longitude: Double?,
        confidence: Double? = null,
        details: Map<String, Any>? = null
    ): Boolean =
        WarningSender.sendWarning(
            context = appContext,
            warningType = warningType,
            severity = severity,
            message = message,
            speedKmh = speedKmh,
            latitude = latitude,
            longitude = longitude,
            confidence = confidence,
            details = details
        )
}
