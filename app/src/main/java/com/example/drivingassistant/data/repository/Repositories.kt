package com.example.drivingassistant.data.repository

import com.example.drivingassistant.network.RetrofitClient

/**
 * Các repository dùng chung của app. ViewModel nhận repository qua constructor
 * (mặc định lấy ở đây) nên unit test thay được bằng API giả.
 */
object Repositories {

    val auth: AuthRepository by lazy { AuthRepository(RetrofitClient.api) }

    val trips: TripRepository by lazy { TripRepository(RetrofitClient.api) }
}
