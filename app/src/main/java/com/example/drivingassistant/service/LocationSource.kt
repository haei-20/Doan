package com.example.drivingassistant.service

import com.example.drivingassistant.model.GpsData

/** Nguồn vị trí GPS. App dùng [LocationTracker], unit test dùng bản giả. */
interface LocationSource {

    fun start(onLocationUpdate: (GpsData) -> Unit)

    fun stop()
}
