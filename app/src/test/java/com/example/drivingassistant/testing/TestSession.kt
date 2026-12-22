package com.example.drivingassistant.testing

import com.example.drivingassistant.data.local.AppSettings
import com.example.drivingassistant.data.local.AuthSession
import com.example.drivingassistant.data.local.DistanceMethod
import com.example.drivingassistant.data.local.ThemeMode
import com.example.drivingassistant.data.local.TripStore
import com.example.drivingassistant.data.remote.UserResponse

/**
 * AppSettings, AuthSession, TripStore là object dùng chung cả tiến trình test (chưa init
 * nên chỉ giữ trong bộ nhớ, không ghi SharedPreferences). Đưa về giá trị mặc định để các
 * test không ảnh hưởng nhau; [MainDispatcherRule] gọi trước và sau mỗi test.
 */
fun resetSharedState() {
    AuthSession.clear()
    AppSettings.vehicles.forEach { AppSettings.deleteVehicle(it.id) }
    AppSettings.updateThemeMode(ThemeMode.SYSTEM)
    AppSettings.updateVoiceAlerts(true)
    AppSettings.updateShowDetections(true)
    AppSettings.updateDistanceMethod(DistanceMethod.CLASS_AVERAGE)
    TripStore.saveActive(null)
    TripStore.pending().forEach { TripStore.removePending(it.localId) }
}

val testUser =
    UserResponse(
        id = 1,
        email = "a@example.com",
        fullName = "Nguyễn Văn A"
    )

fun signIn() {
    AuthSession.login("token", testUser)
}
