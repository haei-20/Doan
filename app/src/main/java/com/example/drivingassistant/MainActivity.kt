package com.example.drivingassistant

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.drivingassistant.data.local.ThemeMode
import com.example.drivingassistant.ui.navigation.DrivingAssistantApp
import com.example.drivingassistant.ui.theme.DrivingAssistantTheme
import com.example.drivingassistant.ui.navigation.AppViewModel

class MainActivity : ComponentActivity() {

    private val appViewModel: AppViewModel by viewModels { AppViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Lần trước app bị tắt khi đang lái -> kết thúc hộ hành trình đó;
        // còn hành trình chưa gửi được lên máy chủ -> gửi khi có mạng
        appViewModel.onAppStarted()

        enableEdgeToEdge()

        setContent {

            val themeMode by appViewModel.themeMode.collectAsStateWithLifecycle()

            val isDarkMode = when (themeMode) {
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
                DrivingAssistantApp(appViewModel = appViewModel)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        appViewModel.onAppForeground()
    }

    override fun onStop() {
        super.onStop()

        // Activity dựng lại (đổi ngôn ngữ, cỡ chữ...) không phải là rời app
        if (!isChangingConfigurations) {
            appViewModel.onAppBackground()
        }
    }
}
