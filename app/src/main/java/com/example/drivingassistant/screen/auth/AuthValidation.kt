package com.example.drivingassistant.screen.auth

// Cùng quy tắc với backend (schemas.py)
private val EMAIL_REGEX = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
private val RESET_CODE_REGEX = Regex("^\\d{6}$")

internal const val MIN_PASSWORD_LENGTH = 6

internal fun validatePassword(password: String): String? =
    if (password.length < MIN_PASSWORD_LENGTH) {
        "Mật khẩu cần ít nhất $MIN_PASSWORD_LENGTH ký tự"
    } else {
        null
    }

internal fun validateEmail(email: String): String? =
    when {
        email.isBlank() -> "Vui lòng nhập email"
        !EMAIL_REGEX.matches(email.trim()) -> "Email không hợp lệ"
        else -> null
    }

internal fun validateResetCode(code: String): String? =
    if (RESET_CODE_REGEX.matches(code.trim())) null else "Mã khôi phục gồm 6 chữ số"
