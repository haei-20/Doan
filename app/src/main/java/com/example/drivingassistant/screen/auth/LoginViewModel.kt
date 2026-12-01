package com.example.drivingassistant.screen.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.drivingassistant.data.repository.AuthRepository
import com.example.drivingassistant.data.repository.Repositories
import com.example.drivingassistant.network.toUserMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoginUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val isLoggedIn: Boolean = false
)

class LoginViewModel(
    private val auth: AuthRepository = Repositories.auth
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    /** true: dữ liệu nhập hợp lệ, đã bắt đầu đăng nhập. */
    fun login(email: String, password: String): Boolean {
        if (_uiState.value.isLoading) {
            return false
        }

        if (email.isBlank() || password.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Vui lòng nhập email và mật khẩu") }
            return false
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            try {
                auth.login(email, password)
                _uiState.update { it.copy(isLoggedIn = true) }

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
}
