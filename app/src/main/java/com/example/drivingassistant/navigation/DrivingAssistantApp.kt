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

object Routes {
    const val HOME = "home"
    const val DRIVING = "driving"
    const val SUMMARY = "summary"
}

@Composable
fun DrivingAssistantApp() {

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
        }
    }
}