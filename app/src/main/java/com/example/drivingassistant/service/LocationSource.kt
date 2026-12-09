package com.example.drivingassistant.service

import com.example.drivingassistant.data.model.GpsData

/**
 * Nguồn vị trí GPS. App dùng [LocationTracker]; unit test dùng bản giả.
 */
interface LocationSource {

    /** Bắt đầu nhận vị trí; thiếu quyền thì gọi ngay 1 lần với trạng thái NO_PERMISSION. */
    fun start(onLocationUpdate: (GpsData) -> Unit)

    /** Dừng nhận vị trí. Gọi khi chưa start cũng được. */
    fun stop()
}
