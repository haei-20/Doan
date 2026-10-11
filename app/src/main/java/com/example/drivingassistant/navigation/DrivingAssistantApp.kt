package com.example.drivingassistant.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.drivingassistant.screen.driving.DrivingScreen
import com.example.drivingassistant.screen.home.HomeScreen
import com.example.drivingassistant.screen.summary.TripSummaryScreen
import com.example.drivingassistant.screen.history.HistoryScreen
import com.example.drivingassistant.screen.history.TripDetailScreen
import com.example.drivingassistant.screen.settings.SettingsScreen

object Routes {
    const val HOME = "home"
    const val DRIVING = "driving"
    const val SUMMARY = "summary"

    const val HISTORY = "history"
    const val TRIP_DETAIL = "trip_detail"
    const val SETTINGS = "settings"
}

@Composable
fun DrivingAssistantApp(
    isDarkMode: Boolean,
    onDarkModeChange: (Boolean) -> Unit
) {

    val navController = rememberNavController()

    Scaffold(
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->

        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = Modifier.padding(innerPadding)
        ) {

            composable(Routes.HOME) {
                HomeScreen(
                    onStartTrip = {
                        navController.navigate(Routes.DRIVING)
                    },
                    onOpenHistory = {
                        navController.navigate(Routes.HISTORY)
                    },
                    onOpenSettings = {
                        navController.navigate(Routes.SETTINGS)
                    }
                )
            }

            composable(Routes.DRIVING) {
                DrivingScreen(
                    onEndTrip = {
                        navController.navigate(Routes.SUMMARY) {
                            popUpTo(Routes.HOME)
                        }
                    }
                )
            }

            composable(Routes.SUMMARY) {
                TripSummaryScreen(
                    onBackHome = {
                        navController.popBackStack(
                            Routes.HOME,
                            false
                        )
                    }
                )
            }
            composable(Routes.HISTORY) {
                HistoryScreen(
                    onTripClick = {
                        navController.navigate(Routes.TRIP_DETAIL)
                    }
                )
            }

            composable(Routes.TRIP_DETAIL) {
                TripDetailScreen()
            }

            composable(Routes.SETTINGS) {
                SettingsScreen(
                    isDarkMode = isDarkMode,
                    onDarkModeChange = onDarkModeChange
                )
            }
        }
    }
}