package com.example.drivingassistant

import android.app.Application
import com.example.drivingassistant.di.AppContainer
import com.example.drivingassistant.data.local.AppSettings
import com.example.drivingassistant.data.local.AuthSession
import com.example.drivingassistant.data.local.TripStore

/**
 * Nạp dữ liệu đã lưu (cài đặt, phiên đăng nhập, hành trình) một lần khi tiến trình khởi động,
 * trước mọi Activity / Service, rồi tạo [container] cho ViewModel.
 */
class DrivingAssistantApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()

        AppSettings.init(this)
        AuthSession.init(this)
        TripStore.init(this)

        container = AppContainer(this)
    }
}
