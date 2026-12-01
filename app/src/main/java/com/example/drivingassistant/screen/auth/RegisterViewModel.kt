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

data class RegisterUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val isRegistered: Boolean = false
)

class RegisterViewModel(
    private val auth: AuthRepository = Repositories.auth
) : ViewModel() {

    private val _uiState = MutableStateFlow(RegisterUiState())
    val uiState: StateFlow<RegisterUiState> = _uiState.asStateFlow()

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    /** true: dữ liệu nhập hợp lệ, đã bắt đầu đăng ký. */
    fun register(
        fullName: String,
        email: String,
        password: String,
        confirmPassword: String
    ): Boolean {
        if (_uiState.value.isLoading) {
            return false
        }

        val error = when {
            fullName.isBlank() -> "Vui lòng nhập họ tên"
            validateEmail(email) != null -> validateEmail(email)
            validatePassword(password) != null -> validatePassword(password)
            password != confirmPassword -> "Mật khẩu nhập lại không khớp"
            else -> null
        }

        if (error != null) {
            _uiState.update { it.copy(errorMessage = error) }
            return false
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            try {
                auth.register(fullName, email, password)
                _uiState.update { it.copy(isRegistered = true) }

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
}
