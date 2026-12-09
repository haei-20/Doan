package com.example.drivingassistant.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.drivingassistant.DrivingAssistantApplication
import com.example.drivingassistant.data.local.AuthSession
import com.example.drivingassistant.data.remote.toUserMessage
import com.example.drivingassistant.data.repository.AuthRepository
import com.example.drivingassistant.ui.auth.validatePassword
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Thẻ Tài khoản trong Cài đặt: sửa thông tin, đổi mật khẩu, đăng xuất, xoá tài khoản.
 * Mỗi lúc chỉ mở một hộp thoại; ô nhập của hộp thoại bắt đầu lại mỗi lần mở.
 */
class AccountViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AccountUiState())
    val uiState: StateFlow<AccountUiState> = _uiState.asStateFlow()

    /** Người dùng đang đăng nhập; null sau khi đăng xuất hoặc xoá tài khoản. */
    val user: StateFlow<AuthSession.User?> = authRepository.user

    fun openDialog(dialog: AccountDialog) {
        _uiState.update {
            AccountUiState(
                dialog = dialog,
                fullName = if (dialog == AccountDialog.EDIT_PROFILE) {
                    authRepository.currentUser?.fullName.orEmpty()
                } else {
                    ""
                },
                // Mở hộp thoại Đăng xuất thì giữ thông báo, các hộp thoại khác thì xoá
                message = it.message.takeIf { dialog == AccountDialog.LOGOUT }
            )
        }
    }

    /** Đang gửi lên máy chủ thì không cho đóng. */
    fun closeDialog() {
        _uiState.update {
            if (it.isBusy) {
                it
            } else {
                AccountUiState(message = it.message)
            }
        }
    }

    fun onFullNameChange(value: String) {
        _uiState.update { it.copy(fullName = value, error = null) }
    }

    fun onCurrentPasswordChange(value: String) {
        _uiState.update { it.copy(currentPassword = value, error = null) }
    }

    fun onNewPasswordChange(value: String) {
        _uiState.update { it.copy(newPassword = value, error = null) }
    }

    fun onConfirmPasswordChange(value: String) {
        _uiState.update { it.copy(confirmPassword = value, error = null) }
    }

    fun onDeletePasswordChange(value: String) {
        _uiState.update { it.copy(deletePassword = value, error = null) }
    }

    fun saveProfile() {
        val fullName = _uiState.value.fullName

        submit(
            inputError = if (fullName.isBlank()) "Vui lòng nhập họ tên" else null,
            failure = "Không lưu được thông tin",
            success = "Đã cập nhật thông tin"
        ) {
            authRepository.updateProfile(fullName)
        }
    }

    fun changePassword() {
        val state = _uiState.value

        submit(
            inputError = when {
                state.currentPassword.isEmpty() -> "Vui lòng nhập mật khẩu hiện tại"
                validatePassword(state.newPassword) != null -> validatePassword(state.newPassword)
                state.newPassword != state.confirmPassword -> "Mật khẩu nhập lại không khớp"
                else -> null
            },
            failure = "Không đổi được mật khẩu",
            success = "Đã đổi mật khẩu"
        ) {
            authRepository.changePassword(state.currentPassword, state.newPassword)
        }
    }

    /**
     * Máy chủ xoá tài khoản cùng toàn bộ hành trình và cảnh báo. Xong thì repository bỏ các
     * hành trình chưa gửi của tài khoản này và đăng xuất trên máy.
     */
    fun deleteAccount() {
        val password = _uiState.value.deletePassword

        submit(
            inputError = if (password.isEmpty()) "Vui lòng nhập mật khẩu" else null,
            failure = "Không xoá được tài khoản",
            success = null
        ) {
            authRepository.deleteAccount(password)
        }
    }

    /** Báo máy chủ huỷ token; mất mạng vẫn đăng xuất trên máy. */
    fun logout() {
        closeDialog()

        viewModelScope.launch {
            authRepository.logout()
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

        _uiState.update { it.copy(isBusy = true) }

        viewModelScope.launch {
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

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as DrivingAssistantApplication
                AccountViewModel(app.container.authRepository)
            }
        }
    }
}
