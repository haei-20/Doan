package com.example.drivingassistant.screen.auth

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.drivingassistant.data.repository.AuthRepository
import com.example.drivingassistant.data.repository.Repositories
import com.example.drivingassistant.network.toUserMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ForgotPasswordUiState(
    // false: bước nhập email; true: bước nhập mã và mật khẩu mới
    val isCodeSent: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    // Đếm ngược trước khi cho gửi lại mã
    val resendSeconds: Int = 0,
    val isReset: Boolean = false
)

class ForgotPasswordViewModel(
    // Giữ bước đang làm khi hệ thống dừng app (lúc người dùng sang app email đọc mã)
    private val savedState: SavedStateHandle,
    private val auth: AuthRepository = Repositories.auth
) : ViewModel() {

    private val _uiState =
        MutableStateFlow(ForgotPasswordUiState(isCodeSent = savedState[KEY_CODE_SENT] ?: false))

    val uiState: StateFlow<ForgotPasswordUiState> = _uiState.asStateFlow()

    private var resendCountdown: Job? = null

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    /** true: email hợp lệ, đã bắt đầu gửi mã. */
    fun sendCode(email: String): Boolean {
        if (_uiState.value.isLoading) {
            return false
        }

        val error = validateEmail(email)

        if (error != null) {
            _uiState.update { it.copy(errorMessage = error) }
            return false
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            try {
                val message = auth.sendResetCode(email)

                savedState[KEY_CODE_SENT] = true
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

    /** true: dữ liệu nhập hợp lệ, đã bắt đầu đặt lại mật khẩu. */
    fun resetPassword(
        email: String,
        code: String,
        newPassword: String,
        confirmPassword: String
    ): Boolean {
        if (_uiState.value.isLoading) {
            return false
        }

        val error = when {
            validateResetCode(code) != null -> validateResetCode(code)
            validatePassword(newPassword) != null -> validatePassword(newPassword)
            newPassword != confirmPassword -> "Mật khẩu nhập lại không khớp"
            else -> null
        }

        if (error != null) {
            _uiState.update { it.copy(errorMessage = error) }
            return false
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            try {
                auth.resetPassword(email, code, newPassword)
                _uiState.update { it.copy(isReset = true) }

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

    /** Quay lại bước nhập email. */
    fun changeEmail() {
        savedState[KEY_CODE_SENT] = false
        _uiState.update { it.copy(isCodeSent = false, infoMessage = null, errorMessage = null) }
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

    private companion object {
        const val KEY_CODE_SENT = "code_sent"

        // Backend giới hạn 60 giây giữa 2 lần gửi mã
        const val RESEND_SECONDS = 60
    }
}
