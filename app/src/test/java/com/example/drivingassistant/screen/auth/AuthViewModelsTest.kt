package com.example.drivingassistant.screen.auth

import androidx.lifecycle.SavedStateHandle
import com.example.drivingassistant.data.local.AuthSession
import com.example.drivingassistant.data.repository.AuthRepository
import com.example.drivingassistant.network.ForgotPasswordRequest
import com.example.drivingassistant.network.LoginRequest
import com.example.drivingassistant.network.RegisterRequest
import com.example.drivingassistant.network.ResetPasswordRequest
import com.example.drivingassistant.testing.FakeApi
import com.example.drivingassistant.testing.ViewModelRule
import com.example.drivingassistant.testing.errorResponse
import com.example.drivingassistant.testing.offline
import com.example.drivingassistant.testing.serverError
import com.example.drivingassistant.testing.testUser
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelsTest {

    @get:Rule
    val rule = ViewModelRule()

    private val api = FakeApi()
    private val auth = AuthRepository(api)

    // ---------- Đăng nhập ----------

    @Test
    fun login_blankInputIsRejectedWithoutCallingServer() {
        val viewModel = LoginViewModel(auth)

        assertFalse(viewModel.login("  ", "123456"))
        assertEquals("Vui lòng nhập email và mật khẩu", viewModel.uiState.value.errorMessage)

        viewModel.clearError()
        assertNull(viewModel.uiState.value.errorMessage)

        assertFalse(viewModel.login("a@example.com", ""))
        assertEquals("Vui lòng nhập email và mật khẩu", viewModel.uiState.value.errorMessage)

        assertTrue(api.calls.isEmpty())
    }

    @Test
    fun login_successSavesSessionAndTrimsEmail() {
        val viewModel = LoginViewModel(auth)

        assertTrue(viewModel.login(" a@example.com ", "123456"))

        assertEquals(LoginRequest("a@example.com", "123456"), api.lastRequest)
        assertEquals(LoginUiState(isLoggedIn = true), viewModel.uiState.value)
        assertEquals("token", AuthSession.token)
        assertEquals(testUser.email, AuthSession.user?.email)
    }

    @Test
    fun login_offlineAndServerErrorsAreShown() {
        val viewModel = LoginViewModel(auth)

        api.error = offline
        viewModel.login("a@example.com", "123456")
        assertEquals(
            "Không kết nối được máy chủ. Vui lòng kiểm tra mạng và thử lại.",
            viewModel.uiState.value.errorMessage
        )

        api.error = serverError(401, "Email hoặc mật khẩu không đúng")
        viewModel.login("a@example.com", "123456")
        assertEquals("Email hoặc mật khẩu không đúng", viewModel.uiState.value.errorMessage)

        assertFalse(viewModel.uiState.value.isLoggedIn)
        assertFalse(viewModel.uiState.value.isLoading)
        assertNull(AuthSession.user)
    }

    @Test
    fun login_secondTapWhileLoadingIsIgnored() = runTest {
        val viewModel = LoginViewModel(auth)
        val gate = CompletableDeferred<Unit>()

        api.gate = gate

        assertTrue(viewModel.login("a@example.com", "123456"))
        assertTrue(viewModel.uiState.value.isLoading)
        assertFalse(viewModel.login("a@example.com", "123456"))
        assertEquals(listOf("login"), api.calls)

        gate.complete(Unit)
        runCurrent()

        assertEquals(LoginUiState(isLoggedIn = true), viewModel.uiState.value)
    }

    // ---------- Đăng ký ----------

    @Test
    fun register_inputIsCheckedInOrder() {
        val viewModel = RegisterViewModel(auth)

        fun errorOf(name: String, email: String, password: String, confirm: String): String? {
            assertFalse(viewModel.register(name, email, password, confirm))
            return viewModel.uiState.value.errorMessage
        }

        assertEquals("Vui lòng nhập họ tên", errorOf(" ", "", "", ""))
        assertEquals("Vui lòng nhập email", errorOf("A", " ", "", ""))
        assertEquals("Email không hợp lệ", errorOf("A", "a@b", "", ""))
        assertEquals("Mật khẩu cần ít nhất 6 ký tự", errorOf("A", "a@b.vn", "12345", ""))
        assertEquals("Mật khẩu nhập lại không khớp", errorOf("A", "a@b.vn", "123456", "123457"))
        assertTrue(api.calls.isEmpty())
    }

    @Test
    fun register_successSignsInAndTrims() {
        val viewModel = RegisterViewModel(auth)

        assertTrue(viewModel.register(" Nguyễn Văn A ", " a@b.vn ", "123456", "123456"))

        assertEquals(RegisterRequest("a@b.vn", "123456", "Nguyễn Văn A"), api.lastRequest)
        assertTrue(viewModel.uiState.value.isRegistered)
        assertTrue(AuthSession.isLoggedIn)
    }

    @Test
    fun register_serverErrorIsShown() {
        val viewModel = RegisterViewModel(auth)

        api.error = serverError(409, "Email đã được đăng ký")
        viewModel.register("A", "a@b.vn", "123456", "123456")

        assertEquals(
            RegisterUiState(errorMessage = "Email đã được đăng ký"),
            viewModel.uiState.value
        )
        assertFalse(AuthSession.isLoggedIn)
    }

    // ---------- Quên mật khẩu ----------

    @Test
    fun forgot_invalidEmailIsRejected() {
        val viewModel = ForgotPasswordViewModel(SavedStateHandle(), auth)

        assertFalse(viewModel.sendCode("abc"))
        assertEquals("Email không hợp lệ", viewModel.uiState.value.errorMessage)
        assertTrue(api.calls.isEmpty())
    }

    @Test
    fun forgot_sendCodeMovesToCodeStepAndCountsDown() = runTest {
        val viewModel = ForgotPasswordViewModel(SavedStateHandle(), auth)

        assertTrue(viewModel.sendCode(" a@b.vn "))
        runCurrent()

        assertEquals(ForgotPasswordRequest("a@b.vn"), api.lastRequest)
        assertEquals(
            ForgotPasswordUiState(isCodeSent = true, infoMessage = "Đã gửi mã", resendSeconds = 60),
            viewModel.uiState.value
        )

        advanceTimeBy(59_500L)
        assertEquals(1, viewModel.uiState.value.resendSeconds)

        advanceTimeBy(1_000L)
        assertEquals(0, viewModel.uiState.value.resendSeconds)
    }

    @Test
    fun forgot_sendCodeErrorStaysOnEmailStep() {
        val viewModel = ForgotPasswordViewModel(SavedStateHandle(), auth)

        api.error = serverError(429, "Vui lòng đợi 60 giây")
        viewModel.sendCode("a@b.vn")

        assertEquals(
            ForgotPasswordUiState(errorMessage = "Vui lòng đợi 60 giây"),
            viewModel.uiState.value
        )
    }

    @Test
    fun forgot_stepIsRestoredAfterProcessDeath() = runTest {
        val handle = SavedStateHandle()
        val viewModel = ForgotPasswordViewModel(handle, auth)

        viewModel.sendCode("a@b.vn")
        assertTrue(ForgotPasswordViewModel(handle, auth).uiState.value.isCodeSent)

        viewModel.changeEmail()
        assertFalse(viewModel.uiState.value.isCodeSent)
        assertNull(viewModel.uiState.value.infoMessage)
        assertFalse(ForgotPasswordViewModel(handle, auth).uiState.value.isCodeSent)
    }

    @Test
    fun forgot_resetInputIsCheckedInOrder() {
        val viewModel = ForgotPasswordViewModel(SavedStateHandle(), auth)

        fun errorOf(code: String, password: String, confirm: String): String? {
            assertFalse(viewModel.resetPassword("a@b.vn", code, password, confirm))
            return viewModel.uiState.value.errorMessage
        }

        assertEquals("Mã khôi phục gồm 6 chữ số", errorOf("12345", "", ""))
        assertEquals("Mật khẩu cần ít nhất 6 ký tự", errorOf("123456", "123", ""))
        assertEquals("Mật khẩu nhập lại không khớp", errorOf("123456", "abcdef", "abcdeg"))
        assertTrue(api.calls.isEmpty())
    }

    @Test
    fun forgot_resetSuccess() {
        val viewModel = ForgotPasswordViewModel(SavedStateHandle(), auth)

        assertTrue(viewModel.resetPassword(" a@b.vn ", "123456", "abcdef", "abcdef"))

        assertEquals(ResetPasswordRequest("a@b.vn", "123456", "abcdef"), api.lastRequest)
        assertTrue(viewModel.uiState.value.isReset)
    }

    /** Lệnh trả Response<Unit>: HTTP lỗi không tự ném, repository phải đổi thành lỗi. */
    @Test
    fun forgot_resetWrongCodeShowsServerMessage() {
        val viewModel = ForgotPasswordViewModel(SavedStateHandle(), auth)

        api.unitResponse = errorResponse(400, "Mã không đúng hoặc đã hết hạn")
        viewModel.resetPassword("a@b.vn", "123456", "abcdef", "abcdef")

        assertEquals("Mã không đúng hoặc đã hết hạn", viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.isReset)
    }
}
