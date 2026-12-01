package com.example.drivingassistant.screen.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.drivingassistant.data.local.AuthSession
import com.example.drivingassistant.data.repository.AuthRepository
import com.example.drivingassistant.data.repository.Repositories
import com.example.drivingassistant.network.toUserMessage
import com.example.drivingassistant.screen.auth.validatePassword
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AccountDialog {
    EDIT_PROFILE,
    CHANGE_PASSWORD,
    LOGOUT,
    DELETE_ACCOUNT
}

/** isBusy, error: của hộp thoại đang mở. message: hiện trong thẻ Tài khoản. */
data class AccountUiState(
    val dialog: AccountDialog? = null,
    val isBusy: Boolean = false,
    val error: String? = null,
    val message: String? = null
)

class AccountViewModel(
    private val auth: AuthRepository = Repositories.auth
) : ViewModel() {

    private val _uiState = MutableStateFlow(AccountUiState())
    val uiState: StateFlow<AccountUiState> = _uiState.asStateFlow()

    // Compose state, giao diện tự vẽ lại khi đổi
    val user: AuthSession.User?
        get() = auth.user

    fun openDialog(dialog: AccountDialog) {
        _uiState.update {
            AccountUiState(
                dialog = dialog,
                // Mở hộp thoại Đăng xuất thì giữ thông báo, các hộp thoại khác thì xoá
                message = it.message.takeIf { dialog == AccountDialog.LOGOUT }
            )
        }
    }

    /** Đang gửi lên máy chủ thì không cho đóng. */
    fun closeDialog() {
        _uiState.update {
            if (it.isBusy) it else it.copy(dialog = null, error = null)
        }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    fun saveProfile(fullName: String) {
        submit(
            inputError = if (fullName.isBlank()) "Vui lòng nhập họ tên" else null,
            failure = "Không lưu được thông tin",
            success = "Đã cập nhật thông tin"
        ) {
            auth.updateProfile(fullName)
        }
    }

    fun changePassword(
        currentPassword: String,
        newPassword: String,
        confirmPassword: String
    ) {
        submit(
            inputError = when {
                currentPassword.isEmpty() -> "Vui lòng nhập mật khẩu hiện tại"
                validatePassword(newPassword) != null -> validatePassword(newPassword)
                newPassword != confirmPassword -> "Mật khẩu nhập lại không khớp"
                else -> null
            },
            failure = "Không đổi được mật khẩu",
            success = "Đã đổi mật khẩu"
        ) {
            auth.changePassword(currentPassword, newPassword)
        }
    }

    fun deleteAccount(password: String) {
        submit(
            inputError = if (password.isEmpty()) "Vui lòng nhập mật khẩu" else null,
            failure = "Không xoá được tài khoản",
            success = null
        ) {
            auth.deleteAccount(password)
        }
    }

    fun logout() {
        closeDialog()

        viewModelScope.launch {
            auth.logout()
        }
    }

    /** Dữ liệu nhập hợp lệ thì gọi máy chủ; xong thì đóng hộp thoại và hiện thông báo. */
    private fun submit(
        inputError: String?,
        failure: String,
        success: String?,
        call: suspend () -> Unit
    ) {
        if (_uiState.value.isBusy) {
            return
        }

        _uiState.update { it.copy(error = inputError) }

        if (inputError != null) {
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }

            try {
                call()
                _uiState.value = AccountUiState(message = success)

            } catch (e: CancellationException) {
                throw e

            } catch (e: Exception) {
                _uiState.update { it.copy(error = e.toUserMessage(failure)) }

            } finally {
                _uiState.update { it.copy(isBusy = false) }
            }
        }
    }
}
