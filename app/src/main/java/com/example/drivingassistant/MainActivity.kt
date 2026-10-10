package com.example.drivingassistant

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.drivingassistant.navigation.DrivingAssistantApp
import com.example.drivingassistant.ui.theme.DrivingAssistantTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        setContent {
            DrivingAssistantTheme {
                DrivingAssistantApp()
            }
        }
    }
}