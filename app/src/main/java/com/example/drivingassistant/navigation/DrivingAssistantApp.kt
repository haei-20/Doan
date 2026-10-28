package com.example.drivingassistant.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
fun DrivingAssistantApp() {
    val navController = rememberNavController()

    // Các màn thường chừa chỗ cho thanh trạng thái / điều hướng;
    // màn lái xe tự xử lý để camera tràn toàn màn hình
    val screenModifier = Modifier.safeDrawingPadding()

    // Surface đặt màu nền và màu chữ / icon mặc định theo giao diện sáng / tối
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground
    ) {

        NavHost(
            navController = navController,
            startDestination = Routes.HOME
        ) {

            composable(Routes.HOME) {
                HomeScreen(
                    onStartTrip = {
                        navController.navigate(Routes.DRIVING)
                    },

                    onOpenHistory = {
                        navController.navigate(Routes.HISTORY)
                    },

                    onOpenTrip = { tripId ->
                        navController.navigate("${Routes.TRIP_DETAIL}/$tripId")
                    },

                    onOpenSettings = {
                        navController.navigate(Routes.SETTINGS)
                    },

                    modifier = screenModifier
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
                    },

                    onOpenHistory = {
                        navController.navigate(Routes.HISTORY) {
                            popUpTo(Routes.HOME)
                        }
                    },

                    modifier = screenModifier
                )
            }

            composable(Routes.HISTORY) {
                HistoryScreen(
                    onTripClick = { tripId ->
                        navController.navigate("${Routes.TRIP_DETAIL}/$tripId")
                    },

                    onBack = {
                        navController.popBackStack()
                    },

                    modifier = screenModifier
                )
            }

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
                        },

                        modifier = screenModifier
                    )
                }
            }

            composable(Routes.SETTINGS) {
                SettingsScreen(
                    onBack = {
                        navController.popBackStack()
                    },

                    modifier = screenModifier
                )
            }
        }
    }
}
