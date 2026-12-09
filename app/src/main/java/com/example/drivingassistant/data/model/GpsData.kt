package com.example.drivingassistant.data.model

enum class GpsStatus {
    WAITING,
    GOOD,
    WEAK,
    NO_PERMISSION
}

/**
 * fixElapsedMs: thời điểm đo vị trí theo SystemClock.elapsedRealtime() (ms); null = chưa có.
 * hasSpeed: GPS có đo tốc độ; false thì speedKmh = 0 chỉ là giá trị mặc định.
 */
data class GpsData(
    val latitude: Double? = null,
    val longitude: Double? = null,
    val speedKmh: Float = 0f,
    val accuracyMeters: Float? = null,
    val status: GpsStatus = GpsStatus.WAITING,
    val fixElapsedMs: Long? = null,
    val hasSpeed: Boolean = false
) {

    /**
     * Tốc độ đủ tin để so với tốc độ tiếp cận (lọc xe ngược chiều): GPS tốt, có đo tốc độ
     * và mới đo trong [maxAgeMs]. Mất tín hiệu thì app vẫn giữ tốc độ cũ, nên phải xét tuổi.
     * null = không tin được.
     */
    fun trustedSpeedKmh(nowElapsedMs: Long, maxAgeMs: Long = MAX_TRUSTED_FIX_AGE_MS): Float? {
        val fixTime = fixElapsedMs ?: return null

        if (status != GpsStatus.GOOD || !hasSpeed || nowElapsedMs - fixTime > maxAgeMs) {
            return null
        }

        return speedKmh
    }

    companion object {
        // GPS cập nhật mỗi 1 s; quá 3 s không có bản mới coi như mất tín hiệu
        const val MAX_TRUSTED_FIX_AGE_MS = 3_000L
    }
}