package com.example.drivingassistant.ui.auth

/** Trạng thái màn Đăng nhập. */
data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    /** Đăng nhập xong, màn cần chuyển sang Trang chủ; tắt bằng [LoginViewModel.onNavigated]. */
    val loggedIn: Boolean = false
)
