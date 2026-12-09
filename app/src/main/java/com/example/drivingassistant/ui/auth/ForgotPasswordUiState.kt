package com.example.drivingassistant.ui.auth

/** Trạng thái màn Quên mật khẩu. */
data class ForgotPasswordUiState(
    val email: String = "",
    val code: String = "",
    val newPassword: String = "",
    val confirmPassword: String = "",
    /** false: bước nhập email; true: bước nhập mã và mật khẩu mới. */
    val isCodeSent: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    /** Câu thông báo của máy chủ sau khi gửi mã. */
    val infoMessage: String? = null,
    /** Số giây còn lại trước khi cho gửi lại mã; 0 = gửi lại được. */
    val resendSeconds: Int = 0,
    /** Đã đặt lại mật khẩu, màn cần quay về Đăng nhập; tắt bằng [ForgotPasswordViewModel.onNavigated]. */
    val passwordReset: Boolean = false
)
