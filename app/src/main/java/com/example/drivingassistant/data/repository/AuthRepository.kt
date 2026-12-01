package com.example.drivingassistant.data.repository

import com.example.drivingassistant.data.local.AuthSession
import com.example.drivingassistant.data.local.TripStore
import com.example.drivingassistant.network.ApiService
import com.example.drivingassistant.network.ChangePasswordRequest
import com.example.drivingassistant.network.DeleteAccountRequest
import com.example.drivingassistant.network.ForgotPasswordRequest
import com.example.drivingassistant.network.LoginRequest
import com.example.drivingassistant.network.RegisterRequest
import com.example.drivingassistant.network.ResetPasswordRequest
import com.example.drivingassistant.network.UpdateProfileRequest
import retrofit2.HttpException
import retrofit2.Response

/**
 * Tài khoản: gọi API rồi cập nhật phiên đăng nhập lưu trên máy ([AuthSession]).
 * Lỗi mạng / máy chủ được ném ra để ViewModel đổi thành câu thông báo.
 */
class AuthRepository(
    private val api: ApiService
) {

    /** Compose state: giao diện đọc giá trị này tự vẽ lại khi đăng nhập / đăng xuất. */
    val user: AuthSession.User?
        get() = AuthSession.user

    val isLoggedIn: Boolean
        get() = AuthSession.isLoggedIn

    suspend fun login(email: String, password: String) {
        val response = api.login(
            LoginRequest(
                email = email.trim(),
                password = password
            )
        )

        AuthSession.login(response.accessToken, response.user)
    }

    suspend fun register(fullName: String, email: String, password: String) {
        val response = api.register(
            RegisterRequest(
                email = email.trim(),
                password = password,
                fullName = fullName.trim()
            )
        )

        AuthSession.login(response.accessToken, response.user)
    }

    /** Gửi mã khôi phục qua email, trả về câu thông báo của máy chủ. */
    suspend fun sendResetCode(email: String): String =
        api.forgotPassword(ForgotPasswordRequest(email = email.trim())).message

    suspend fun resetPassword(email: String, code: String, newPassword: String) {
        api.resetPassword(
            ResetPasswordRequest(
                email = email.trim(),
                code = code.trim(),
                newPassword = newPassword
            )
        ).throwIfFailed()
    }

    suspend fun updateProfile(fullName: String) {
        AuthSession.updateUser(
            api.updateMe(UpdateProfileRequest(fullName = fullName.trim()))
        )
    }

    suspend fun changePassword(currentPassword: String, newPassword: String) {
        api.changePassword(
            ChangePasswordRequest(
                currentPassword = currentPassword,
                newPassword = newPassword
            )
        ).throwIfFailed()
    }

    /** Máy chủ xoá tài khoản cùng toàn bộ hành trình và cảnh báo; không hoàn tác được. */
    suspend fun deleteAccount(password: String) {
        val userId = AuthSession.user?.id

        api.deleteMe(DeleteAccountRequest(password = password)).throwIfFailed()

        // Hành trình chưa gửi của tài khoản này không còn nơi để gửi
        TripStore.pending()
            .filter { it.userId == userId }
            .forEach { TripStore.removePending(it.localId) }

        AuthSession.clear()
    }

    /** Báo máy chủ huỷ token; mất mạng hoặc bị huỷ giữa chừng vẫn đăng xuất trên máy. */
    suspend fun logout() {
        try {
            api.logout()
        } catch (e: Exception) {
            // bỏ qua
        } finally {
            AuthSession.clear()
        }
    }

    private fun Response<Unit>.throwIfFailed() {
        if (!isSuccessful) {
            throw HttpException(this)
        }
    }
}
