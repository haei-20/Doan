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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Màn Đăng ký: tạo tài khoản rồi đăng nhập luôn. Ô nhập lưu thêm vào [savedStateHandle]
 * để còn nguyên khi hệ thống dừng app lúc chạy nền.
 */
class RegisterViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        RegisterUiState(
            fullName = savedStateHandle[KEY_FULL_NAME] ?: "",
            email = savedStateHandle[KEY_EMAIL] ?: "",
            password = savedStateHandle[KEY_PASSWORD] ?: "",
            confirmPassword = savedStateHandle[KEY_CONFIRM_PASSWORD] ?: ""
        )
    )
    val uiState: StateFlow<RegisterUiState> = _uiState.asStateFlow()

    fun onFullNameChange(value: String) {
        savedStateHandle[KEY_FULL_NAME] = value
        _uiState.update { it.copy(fullName = value, errorMessage = null) }
    }

    fun onEmailChange(value: String) {
        savedStateHandle[KEY_EMAIL] = value
        _uiState.update { it.copy(email = value, errorMessage = null) }
    }

    fun onPasswordChange(value: String) {
        savedStateHandle[KEY_PASSWORD] = value
        _uiState.update { it.copy(password = value, errorMessage = null) }
    }

    fun onConfirmPasswordChange(value: String) {
        savedStateHandle[KEY_CONFIRM_PASSWORD] = value
        _uiState.update { it.copy(confirmPassword = value, errorMessage = null) }
    }

    /** true: dữ liệu nhập hợp lệ, đã bắt đầu đăng ký (màn bỏ focus để ẩn bàn phím). */
    fun submit(): Boolean {
        val state = _uiState.value

        if (state.isLoading) {
            return false
        }

        val error = validate(state)

        if (error != null) {
            _uiState.update { it.copy(errorMessage = error) }
            return false
        }

        _uiState.update { it.copy(isLoading = true, errorMessage = null) }

        viewModelScope.launch {
            try {
                authRepository.register(state.fullName, state.email, state.password)
                _uiState.update { it.copy(registered = true) }

            } catch (e: CancellationException) {
                throw e

            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.toUserMessage("Đăng ký không thành công")) }

            } finally {
                _uiState.update { it.copy(isLoading = false) }
            }
        }

        return true
    }

    /** Màn đã chuyển sau khi đăng ký. */
    fun onNavigated() {
        _uiState.update { it.copy(registered = false) }
    }

    private fun validate(state: RegisterUiState): String? = when {
        state.fullName.isBlank() -> "Vui lòng nhập họ tên"
        validateEmail(state.email) != null -> validateEmail(state.email)
        validatePassword(state.password) != null -> validatePassword(state.password)
        state.password != state.confirmPassword -> "Mật khẩu nhập lại không khớp"
        else -> null
    }

    companion object {
        private const val KEY_FULL_NAME = "full_name"
        private const val KEY_EMAIL = "email"
        private const val KEY_PASSWORD = "password"
        private const val KEY_CONFIRM_PASSWORD = "confirm_password"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as DrivingAssistantApplication
                RegisterViewModel(createSavedStateHandle(), app.container.authRepository)
            }
        }
    }
}
