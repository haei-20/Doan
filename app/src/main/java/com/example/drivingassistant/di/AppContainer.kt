package com.example.drivingassistant.di

import android.content.Context
import com.example.drivingassistant.data.remote.ApiService
import com.example.drivingassistant.data.remote.RetrofitClient
import com.example.drivingassistant.data.repository.AuthRepository
import com.example.drivingassistant.data.repository.SettingsRepository
import com.example.drivingassistant.data.repository.TripRepository
import com.example.drivingassistant.data.repository.VehicleRepository
import com.example.drivingassistant.data.repository.WarningRepository
import com.example.drivingassistant.service.LocationSource
import com.example.drivingassistant.service.LocationTracker
import com.example.drivingassistant.worker.TripSync

/**
 * DI thủ công: tạo và giữ các phụ thuộc dùng chung của app. Một bản duy nhất, nằm ở
 * [com.example.drivingassistant.DrivingAssistantApplication.container].
 *
 * ViewModel lấy repository ở đây trong Factory của nó. Phụ thuộc riêng của từng màn
 * (camera, giọng nói...) viết thành hàm mở rộng của AppContainer trong `di/<Màn>Module.kt`,
 * dùng [appContext].
 */
class AppContainer(context: Context) {

    /** applicationContext, không giữ Activity. */
    val appContext: Context = context.applicationContext

    val api: ApiService by lazy { RetrofitClient.api }

    val authRepository: AuthRepository by lazy { AuthRepository(api) }

    val settingsRepository: SettingsRepository by lazy { SettingsRepository() }

    val vehicleRepository: VehicleRepository by lazy {
        // Lần gửi hành trình cũng gửi xe đang chờ trước
        VehicleRepository(api, scheduleSync = { TripSync.schedule(appContext) })
    }

    val tripRepository: TripRepository by lazy { TripRepository(appContext, api) }

    val warningRepository: WarningRepository by lazy { WarningRepository(appContext) }

    /** Nguồn GPS mới mỗi lần gọi (mỗi màn tự start / stop nguồn của mình). */
    fun createLocationSource(): LocationSource = LocationTracker(appContext)
}
