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
 * Màn Đăng nhập. Ô nhập lưu thêm vào [savedStateHandle] để còn nguyên khi hệ thống dừng app
 * lúc chạy nền (trước đây là `rememberSaveable`).
 */
class LoginViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        LoginUiState(
            email = savedStateHandle[KEY_EMAIL] ?: "",
            password = savedStateHandle[KEY_PASSWORD] ?: ""
        )
    )
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onEmailChange(value: String) {
        savedStateHandle[KEY_EMAIL] = value
        _uiState.update { it.copy(email = value, errorMessage = null) }
    }

    fun onPasswordChange(value: String) {
        savedStateHandle[KEY_PASSWORD] = value
        _uiState.update { it.copy(password = value, errorMessage = null) }
    }

    /** true: dữ liệu nhập hợp lệ, đã bắt đầu đăng nhập (màn bỏ focus để ẩn bàn phím). */
    fun submit(): Boolean {
        val state = _uiState.value

        if (state.isLoading) {
            return false
        }

        if (state.email.isBlank() || state.password.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Vui lòng nhập email và mật khẩu") }
            return false
        }

        _uiState.update { it.copy(isLoading = true, errorMessage = null) }

        viewModelScope.launch {
            try {
                authRepository.login(state.email, state.password)
                _uiState.update { it.copy(loggedIn = true) }

            } catch (e: CancellationException) {
                throw e

            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.toUserMessage("Đăng nhập không thành công")) }

            } finally {
                _uiState.update { it.copy(isLoading = false) }
            }
        }

        return true
    }

    /** Màn đã chuyển sau khi đăng nhập. */
    fun onNavigated() {
        _uiState.update { it.copy(loggedIn = false) }
    }

    companion object {
        private const val KEY_EMAIL = "email"
        private const val KEY_PASSWORD = "password"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as DrivingAssistantApplication
                LoginViewModel(createSavedStateHandle(), app.container.authRepository)
            }
        }
    }
}
