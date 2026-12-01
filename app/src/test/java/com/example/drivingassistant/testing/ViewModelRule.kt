package com.example.drivingassistant.testing

import com.example.drivingassistant.collision.DistanceMethod
import com.example.drivingassistant.data.local.AppSettings
import com.example.drivingassistant.data.local.AuthSession
import com.example.drivingassistant.data.local.TripStore
import com.example.drivingassistant.network.UserResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

/**
 * Cho viewModelScope chạy trên JVM (coroutine chạy ngay, delay theo đồng hồ ảo của runTest)
 * và xoá dữ liệu dùng chung (phiên đăng nhập, xe, hành trình) trước mỗi test.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelRule : TestWatcher() {

    override fun starting(description: Description) {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        resetData()
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
        resetData()
    }

    private fun resetData() {
        AuthSession.clear()
        AppSettings.vehicles.forEach { AppSettings.deleteVehicle(it.id) }
        AppSettings.updateVoiceAlerts(true)
        AppSettings.updateDistanceMethod(DistanceMethod.DEFAULT)
        TripStore.saveActive(null)
        TripStore.pending().forEach { TripStore.removePending(it.localId) }
    }
}

val testUser =
    UserResponse(
        id = 1,
        email = "a@example.com",
        fullName = "Nguyễn Văn A",
        createdAt = "2026-11-01T08:00:00+07:00"
    )

fun signIn() {
    AuthSession.login("token", testUser)
}
