package com.example.drivingassistant.ui.auth

/** Trạng thái màn Đăng ký. */
data class RegisterUiState(
    val fullName: String = "",
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    /** Đăng ký xong (đã đăng nhập), màn cần chuyển sang Trang chủ; tắt bằng [RegisterViewModel.onNavigated]. */
    val registered: Boolean = false
)
