package com.example.drivingassistant.ui.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.drivingassistant.ui.auth.ForgotPasswordScreen
import com.example.drivingassistant.ui.auth.LoginScreen
import com.example.drivingassistant.ui.auth.RegisterScreen
import com.example.drivingassistant.ui.calibration.CalibrationScreen
import com.example.drivingassistant.ui.driving.DrivingScreen
import com.example.drivingassistant.ui.guide.GuideScreen
import com.example.drivingassistant.ui.history.HistoryScreen
import com.example.drivingassistant.ui.history.TripDetailScreen
import com.example.drivingassistant.ui.home.HomeScreen
import com.example.drivingassistant.ui.settings.SettingsScreen
import com.example.drivingassistant.ui.summary.TripSummaryScreen

object Routes {
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val FORGOT_PASSWORD = "forgot_password"

    const val HOME = "home"
    const val DRIVING = "driving"
    const val SUMMARY = "summary"

    const val HISTORY = "history"
    const val TRIP_DETAIL = "trip_detail"
    const val SETTINGS = "settings"
    const val CALIBRATION = "calibration"
    const val GUIDE = "guide"
}

@Composable
fun DrivingAssistantApp(
    appViewModel: AppViewModel = viewModel(factory = AppViewModel.Factory)
) {
    val navController = rememberNavController()

    // Các màn thường chừa chỗ cho thanh trạng thái / điều hướng;
    // màn lái xe tự xử lý để camera tràn toàn màn hình
    val screenModifier = Modifier.safeDrawingPadding()

    // Chỉ tính 1 lần lúc mở app: đã đăng nhập thì vào thẳng màn chính
    val startDestination = remember {
        if (appViewModel.isLoggedIn.value) Routes.HOME else Routes.LOGIN
    }

    val isLoggedIn by appViewModel.isLoggedIn.collectAsStateWithLifecycle()

    // Đăng xuất hoặc phiên hết hạn (backend trả 401) -> về màn Đăng nhập, xoá back stack
    LaunchedEffect(isLoggedIn) {
        val currentRoute = navController.currentDestination?.route

        if (!isLoggedIn && currentRoute !in setOf(Routes.LOGIN, Routes.REGISTER, Routes.FORGOT_PASSWORD)) {
            navController.navigate(Routes.LOGIN) {
                popUpTo(navController.graph.id) {
                    inclusive = true
                }
                launchSingleTop = true
            }
        }
    }

    // Thông báo hiện ở màn Đăng nhập, ví dụ sau khi đặt lại mật khẩu
    val loginNotice by appViewModel.loginNotice.collectAsStateWithLifecycle()

    fun goHomeAfterLogin() {
        appViewModel.clearLoginNotice()

        navController.navigate(Routes.HOME) {
            popUpTo(navController.graph.id) {
                inclusive = true
            }
            launchSingleTop = true
        }
    }

    // Surface đặt màu nền và màu chữ / icon mặc định theo giao diện sáng / tối
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground
    ) {

        NavHost(
            navController = navController,
            startDestination = startDestination
        ) {

            composable(Routes.LOGIN) {
                LoginScreen(
                    onLoggedIn = ::goHomeAfterLogin,

                    onOpenRegister = {
                        appViewModel.clearLoginNotice()
                        navController.navigate(Routes.REGISTER) {
                            launchSingleTop = true
                        }
                    },

                    onForgotPassword = {
                        appViewModel.clearLoginNotice()
                        navController.navigate(Routes.FORGOT_PASSWORD) {
                            launchSingleTop = true
                        }
                    },

                    notice = loginNotice,

                    modifier = screenModifier
                )
            }

            composable(Routes.FORGOT_PASSWORD) {
                ForgotPasswordScreen(
                    onPasswordReset = {
                        appViewModel.onPasswordReset()
                        navController.popBackStack(Routes.LOGIN, false)
                    },

                    onBack = {
                        navController.popBackStack()
                    },

                    modifier = screenModifier
                )
            }

            composable(Routes.REGISTER) {
                RegisterScreen(
                    onRegistered = ::goHomeAfterLogin,

                    onOpenLogin = {
                        // Đến từ màn Đăng nhập thì quay lại, tránh chồng 2 màn
                        if (!navController.popBackStack(Routes.LOGIN, false)) {
                            navController.navigate(Routes.LOGIN) {
                                popUpTo(navController.graph.id) { inclusive = true }
                            }
                        }
                    },

                    modifier = screenModifier
                )
            }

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

                    onOpenCalibration = {
                        navController.navigate(Routes.CALIBRATION) {
                            launchSingleTop = true
                        }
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

                    onOpenGuide = {
                        navController.navigate(Routes.GUIDE) {
                            launchSingleTop = true
                        }
                    },

                    onOpenCalibration = {
                        navController.navigate(Routes.CALIBRATION) {
                            launchSingleTop = true
                        }
                    },

                    modifier = screenModifier
                )
            }

            composable(Routes.GUIDE) {
                GuideScreen(
                    onBack = {
                        navController.popBackStack()
                    },

                    modifier = screenModifier
                )
            }

            composable(Routes.CALIBRATION) {
                CalibrationScreen(
                    onBack = {
                        navController.popBackStack()
                    },

                    // Không co cả màn theo bàn phím (camera sẽ bị bóp méo),
                    // màn Hiệu chỉnh chỉ đẩy cột nhập số lên trên bàn phím
                    modifier = Modifier.windowInsetsPadding(
                        WindowInsets.safeDrawing.exclude(WindowInsets.ime)
                    )
                )
            }
        }
    }
}
