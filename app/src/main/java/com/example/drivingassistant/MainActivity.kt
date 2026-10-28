package com.example.drivingassistant

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.drivingassistant.navigation.DrivingAssistantApp
import com.example.drivingassistant.ui.theme.DrivingAssistantTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        setContent {

            // Mặc định theo chế độ sáng/tối của hệ thống
            val systemDarkMode = isSystemInDarkTheme()

            var isDarkMode by remember {
                mutableStateOf(systemDarkMode)
            }

            DrivingAssistantTheme(
                darkTheme = isDarkMode
            ) {
                DrivingAssistantApp(
                    isDarkMode = isDarkMode,
                    onDarkModeChange = { newValue ->
                        isDarkMode = newValue
                    }
                )
            }
        }
    }
}