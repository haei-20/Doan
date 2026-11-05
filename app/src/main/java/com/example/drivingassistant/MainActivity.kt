package com.example.drivingassistant

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import com.example.drivingassistant.data.local.AppSettings
import com.example.drivingassistant.data.local.AuthSession
import com.example.drivingassistant.data.local.ThemeMode
import com.example.drivingassistant.data.local.TripStore
import com.example.drivingassistant.navigation.DrivingAssistantApp
import com.example.drivingassistant.service.TripTracking
import com.example.drivingassistant.worker.TripSync
import com.example.drivingassistant.ui.theme.DrivingAssistantTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        AppSettings.init(applicationContext)
        AuthSession.init(applicationContext)
        TripStore.init(applicationContext)

        // Lần trước app bị tắt khi đang lái -> kết thúc hộ hành trình đó;
        // còn hành trình chưa gửi được lên máy chủ -> gửi khi có mạng
        TripTracking.recoverInterruptedTrip(applicationContext)

        if (TripStore.pending().isNotEmpty()) {
            TripSync.schedule(applicationContext)
        }

        enableEdgeToEdge()

        setContent {

            val isDarkMode = when (AppSettings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            // Màu icon thanh trạng thái theo giao diện của app, không theo hệ thống
            LaunchedEffect(isDarkMode) {
                val style =
                    if (isDarkMode) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    }

                enableEdgeToEdge(
                    statusBarStyle = style,
                    navigationBarStyle = style
                )
            }

            DrivingAssistantTheme(
                darkTheme = isDarkMode
            ) {
                DrivingAssistantApp()
            }
        }
    }
}
