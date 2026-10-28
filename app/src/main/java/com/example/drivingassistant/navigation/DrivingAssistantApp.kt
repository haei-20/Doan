package com.example.drivingassistant.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.drivingassistant.screen.driving.DrivingScreen
import com.example.drivingassistant.screen.history.HistoryScreen
import com.example.drivingassistant.screen.history.TripDetailScreen
import com.example.drivingassistant.screen.home.HomeScreen
import com.example.drivingassistant.screen.settings.SettingsScreen
import com.example.drivingassistant.screen.summary.TripSummaryScreen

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

            // Home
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

            // Driving
            composable(Routes.DRIVING) {
                DrivingScreen(
                    onEndTrip = {
                        navController.navigate(Routes.SUMMARY) {
                            popUpTo(Routes.HOME)
                        }
                    }
                )
            }

            // Summary
            composable(Routes.SUMMARY) {
                TripSummaryScreen(
                    onBackHome = {
                        navController.popBackStack(
                            Routes.HOME,
                            false
                        )
                    },

                    onOpenHistory = {
                        navController.navigate(Routes.HISTORY) {
                            popUpTo(Routes.HOME)
                        }
                    }
                )
            }

            // History
            composable(Routes.HISTORY) {
                HistoryScreen(
                    onTripClick = { tripId ->

                        navController.navigate(
                            "${Routes.TRIP_DETAIL}/$tripId"
                        )
                    },

                    onBack = {
                        navController.popBackStack()
                    }
                )
            }

            // Trip Detail
            composable(
                route = "${Routes.TRIP_DETAIL}/{tripId}",

                arguments = listOf(
                    navArgument("tripId") {
                        type = NavType.LongType
                    }
                )
            ) { backStackEntry ->

                val tripId =
                    backStackEntry.arguments
                        ?.getLong("tripId")

                if (tripId != null) {
                    TripDetailScreen(
                        tripId = tripId,

                        onBack = {
                            navController.popBackStack()
                        }
                    )
                }
            }

            // Settings
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    isDarkMode = isDarkMode,
                    onDarkModeChange = onDarkModeChange,

                    onBack = {
                        navController.popBackStack()
                    }
                )
            }
        }
    }
}