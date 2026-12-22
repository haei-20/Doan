package com.example.drivingassistant.data.repository

import com.example.drivingassistant.data.local.AppSettings
import com.example.drivingassistant.data.local.AuthSession
import com.example.drivingassistant.data.local.TripStore
import com.example.drivingassistant.data.remote.ApiService
import com.example.drivingassistant.data.remote.ChangePasswordRequest
import com.example.drivingassistant.data.remote.DeleteAccountRequest
import com.example.drivingassistant.data.remote.ForgotPasswordRequest
import com.example.drivingassistant.data.remote.LoginRequest
import com.example.drivingassistant.data.remote.RegisterRequest
import com.example.drivingassistant.data.remote.ResetPasswordRequest
import com.example.drivingassistant.data.remote.UpdateProfileRequest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import retrofit2.HttpException
import retrofit2.Response

/**
 * Tài khoản: gọi API rồi cập nhật phiên đăng nhập lưu trên máy ([AuthSession]).
 *
 * Các hàm mạng là suspend và ném lỗi khi thất bại (mất mạng: IOException, máy chủ từ chối:
 * HttpException); ViewModel đổi lỗi thành câu thông báo bằng `toUserMessage()`.
 */
class AuthRepository(
    private val api: ApiService
) {

    /** Người dùng đang đăng nhập; null khi chưa đăng nhập, đăng xuất hoặc hết phiên. */
    val user: StateFlow<AuthSession.User?> = AuthSession.userFlow

    /** true khi đã đăng nhập; đổi khi đăng nhập, đăng xuất hoặc hết phiên (401). */
    val isLoggedInFlow: Flow<Boolean> =
        user.map { it != null }.distinctUntilChanged()

    /** Giá trị hiện tại của [user]. */
    val currentUser: AuthSession.User?
        get() = AuthSession.user

    /** Giá trị hiện tại của [isLoggedInFlow]. */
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

    /**
     * Máy chủ xoá tài khoản cùng toàn bộ xe, hành trình và cảnh báo; không hoàn tác được.
     * Xoá xong thì bỏ các hành trình chưa gửi của tài khoản này và đăng xuất trên máy.
     */
    suspend fun deleteAccount(password: String) {
        val userId = AuthSession.user?.id

        api.deleteMe(DeleteAccountRequest(password = password)).throwIfFailed()

        // Hành trình chưa gửi của tài khoản này không còn nơi để gửi
        TripStore.pending()
            .filter { it.userId == userId }
            .forEach { TripStore.removePending(it.localId) }

        // Xe trên máy chủ đã xoá theo tài khoản, xoá nốt bản lưu trên máy
        userId?.let { AppSettings.forgetAccount(it) }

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
