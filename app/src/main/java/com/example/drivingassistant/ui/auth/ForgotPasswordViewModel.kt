package com.example.drivingassistant.ui.auth

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.drivingassistant.DrivingAssistantApplication
import com.example.drivingassistant.data.remote.toUserMessage
import com.example.drivingassistant.data.repository.AuthRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Quên mật khẩu, 2 bước:
 * 1. Nhập email -> backend gửi mã 6 số qua email.
 * 2. Nhập mã + mật khẩu mới -> xong thì quay về màn Đăng nhập.
 *
 * Ô nhập và bước đang làm lưu thêm vào [savedStateHandle] để còn nguyên khi hệ thống dừng app
 * (lúc người dùng sang app email đọc mã). Thông báo và đếm ngược gửi lại thì không lưu.
 */
class ForgotPasswordViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ForgotPasswordUiState(
            email = savedStateHandle[KEY_EMAIL] ?: "",
            code = savedStateHandle[KEY_CODE] ?: "",
            newPassword = savedStateHandle[KEY_NEW_PASSWORD] ?: "",
            confirmPassword = savedStateHandle[KEY_CONFIRM_PASSWORD] ?: "",
            isCodeSent = savedStateHandle[KEY_CODE_SENT] ?: false
        )
    )
    val uiState: StateFlow<ForgotPasswordUiState> = _uiState.asStateFlow()

    private var resendCountdown: Job? = null

    fun onEmailChange(value: String) {
        savedStateHandle[KEY_EMAIL] = value
        _uiState.update { it.copy(email = value, errorMessage = null) }
    }

    /** Chỉ giữ chữ số, tối đa [RESET_CODE_LENGTH] ký tự. */
    fun onCodeChange(value: String) {
        val code = value.filter { it.isDigit() }.take(RESET_CODE_LENGTH)

        savedStateHandle[KEY_CODE] = code
        _uiState.update { it.copy(code = code, errorMessage = null) }
    }

    fun onNewPasswordChange(value: String) {
        savedStateHandle[KEY_NEW_PASSWORD] = value
        _uiState.update { it.copy(newPassword = value, errorMessage = null) }
    }

    fun onConfirmPasswordChange(value: String) {
        savedStateHandle[KEY_CONFIRM_PASSWORD] = value
        _uiState.update { it.copy(confirmPassword = value, errorMessage = null) }
    }

    /** Gửi (hoặc gửi lại) mã. true: email hợp lệ, đã bắt đầu gửi (màn bỏ focus). */
    fun sendCode(): Boolean {
        val state = _uiState.value

        if (state.isLoading) {
            return false
        }

        val error = validateEmail(state.email)

        if (error != null) {
            _uiState.update { it.copy(errorMessage = error) }
            return false
        }

        _uiState.update { it.copy(isLoading = true, errorMessage = null) }

        viewModelScope.launch {
            try {
                val message = authRepository.sendResetCode(state.email)

                savedStateHandle[KEY_CODE_SENT] = true
                _uiState.update { it.copy(isCodeSent = true, infoMessage = message) }

                startResendCountdown()

            } catch (e: CancellationException) {
                throw e

            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.toUserMessage("Không gửi được mã")) }

            } finally {
                _uiState.update { it.copy(isLoading = false) }
            }
        }

        return true
    }

    /** true: dữ liệu nhập hợp lệ, đã bắt đầu đặt lại mật khẩu (màn bỏ focus). */
    fun resetPassword(): Boolean {
        val state = _uiState.value

        if (state.isLoading) {
            return false
        }

        val error = when {
            validateResetCode(state.code) != null -> validateResetCode(state.code)
            validatePassword(state.newPassword) != null -> validatePassword(state.newPassword)
            state.newPassword != state.confirmPassword -> "Mật khẩu nhập lại không khớp"
            else -> null
        }

        if (error != null) {
            _uiState.update { it.copy(errorMessage = error) }
            return false
        }

        _uiState.update { it.copy(isLoading = true, errorMessage = null) }

        viewModelScope.launch {
            try {
                authRepository.resetPassword(state.email, state.code, state.newPassword)
                _uiState.update { it.copy(passwordReset = true) }

            } catch (e: CancellationException) {
                throw e

            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.toUserMessage("Không đặt lại được mật khẩu")) }

            } finally {
                _uiState.update { it.copy(isLoading = false) }
            }
        }

        return true
    }

    /** Quay lại bước nhập email; đếm ngược gửi lại vẫn chạy tiếp. */
    fun changeEmail() {
        savedStateHandle[KEY_CODE_SENT] = false
        savedStateHandle[KEY_CODE] = ""
        _uiState.update {
            it.copy(isCodeSent = false, code = "", infoMessage = null, errorMessage = null)
        }
    }

    /** Màn đã quay về Đăng nhập sau khi đặt lại mật khẩu. */
    fun onNavigated() {
        _uiState.update { it.copy(passwordReset = false) }
    }

    private fun startResendCountdown() {
        resendCountdown?.cancel()

        resendCountdown = viewModelScope.launch {
            for (seconds in RESEND_SECONDS downTo 1) {
                _uiState.update { it.copy(resendSeconds = seconds) }
                delay(1_000L)
            }

            _uiState.update { it.copy(resendSeconds = 0) }
        }
    }

    companion object {
        private const val KEY_EMAIL = "email"
        private const val KEY_CODE = "code"
        private const val KEY_NEW_PASSWORD = "new_password"
        private const val KEY_CONFIRM_PASSWORD = "confirm_password"
        private const val KEY_CODE_SENT = "code_sent"

        // Backend giới hạn 60 giây giữa 2 lần gửi mã
        private const val RESEND_SECONDS = 60

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as DrivingAssistantApplication
                ForgotPasswordViewModel(createSavedStateHandle(), app.container.authRepository)
            }
        }
    }
}
