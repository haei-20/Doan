package com.example.drivingassistant.ui.auth

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.example.drivingassistant.data.remote.ForgotPasswordRequest
import com.example.drivingassistant.data.remote.ResetPasswordRequest
import com.example.drivingassistant.data.repository.AuthRepository
import com.example.drivingassistant.testing.FakeApi
import com.example.drivingassistant.testing.MainDispatcherRule
import com.example.drivingassistant.testing.errorResponse
import com.example.drivingassistant.testing.serverError
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ForgotPasswordViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val api = FakeApi()
    private val authRepository = AuthRepository(api)

    private val viewModels = mutableListOf<ForgotPasswordViewModel>()

    private fun createViewModel(handle: SavedStateHandle = SavedStateHandle()) =
        ForgotPasswordViewModel(handle, authRepository).also { viewModels += it }

    // Dừng đếm ngược gửi lại mã, không để rò sang test sau
    @After
    fun tearDown() {
        viewModels.forEach { it.viewModelScope.cancel() }
    }

    private fun ForgotPasswordViewModel.fillReset(code: String, password: String, confirm: String) {
        onCodeChange(code)
        onNewPasswordChange(password)
        onConfirmPasswordChange(confirm)
    }

    @Test
    fun sendCode_invalidEmail_rejected() {
        val viewModel = createViewModel()

        viewModel.onEmailChange("abc")

        assertFalse(viewModel.sendCode())
        assertEquals("Email không hợp lệ", viewModel.uiState.value.errorMessage)
        assertTrue(api.calls.isEmpty())
    }

    @Test
    fun sendCode_success_movesToCodeStepAndCountsDown() = runTest {
        val viewModel = createViewModel()
        viewModel.onEmailChange(" a@b.vn ")

        assertTrue(viewModel.sendCode())
        runCurrent()

        assertEquals(ForgotPasswordRequest("a@b.vn"), api.lastRequest)
        assertEquals(
            ForgotPasswordUiState(
                email = " a@b.vn ",
                isCodeSent = true,
                infoMessage = "Đã gửi mã",
                resendSeconds = 60
            ),
            viewModel.uiState.value
        )

        advanceTimeBy(59_500L)
        assertEquals(1, viewModel.uiState.value.resendSeconds)

        advanceTimeBy(1_000L)
        assertEquals(0, viewModel.uiState.value.resendSeconds)
    }

    @Test
    fun sendCode_error_staysOnEmailStep() {
        val viewModel = createViewModel()
        viewModel.onEmailChange("a@b.vn")

        api.error = serverError(429, "Vui lòng đợi 60 giây")
        viewModel.sendCode()

        assertEquals(
            ForgotPasswordUiState(email = "a@b.vn", errorMessage = "Vui lòng đợi 60 giây"),
            viewModel.uiState.value
        )
    }

    @Test
    fun codeChange_keepsOnlyDigitsUpToSix() {
        val viewModel = createViewModel()

        viewModel.onCodeChange("12a3 4-5678")

        assertEquals("123456", viewModel.uiState.value.code)
    }

    @Test
    fun changeEmail_returnsToEmailStepAndClearsCode() {
        val viewModel = createViewModel()
        viewModel.onEmailChange("a@b.vn")
        viewModel.sendCode()
        viewModel.fillReset("123456", "abcdef", "abcdef")

        viewModel.changeEmail()

        val state = viewModel.uiState.value
        assertFalse(state.isCodeSent)
        assertEquals("", state.code)
        assertNull(state.infoMessage)
        assertNull(state.errorMessage)
        assertEquals("a@b.vn", state.email)
        // Mật khẩu mới giữ nguyên như trước khi tách ViewModel
        assertEquals("abcdef", state.newPassword)
    }

    @Test
    fun step_restoredAfterProcessDeath() {
        val handle = SavedStateHandle()
        val viewModel = createViewModel(handle)
        viewModel.onEmailChange("a@b.vn")
        viewModel.sendCode()
        viewModel.onCodeChange("123")

        val restored = createViewModel(handle).uiState.value
        assertTrue(restored.isCodeSent)
        assertEquals("a@b.vn", restored.email)
        assertEquals("123", restored.code)
        // Thông báo và đếm ngược không lưu
        assertNull(restored.infoMessage)
        assertEquals(0, restored.resendSeconds)

        viewModel.changeEmail()
        assertFalse(createViewModel(handle).uiState.value.isCodeSent)
    }

    @Test
    fun resetPassword_inputCheckedInOrder() {
        val viewModel = createViewModel()
        viewModel.onEmailChange("a@b.vn")

        fun errorOf(code: String, password: String, confirm: String): String? {
            viewModel.fillReset(code, password, confirm)
            assertFalse(viewModel.resetPassword())
            return viewModel.uiState.value.errorMessage
        }

        assertEquals("Mã khôi phục gồm 6 chữ số", errorOf("12345", "", ""))
        assertEquals("Mật khẩu cần ít nhất 6 ký tự", errorOf("123456", "123", ""))
        assertEquals("Mật khẩu nhập lại không khớp", errorOf("123456", "abcdef", "abcdeg"))
        assertTrue(api.calls.isEmpty())
    }

    @Test
    fun resetPassword_success_navigatesOnce() {
        val viewModel = createViewModel()
        viewModel.onEmailChange(" a@b.vn ")
        viewModel.fillReset("123456", "abcdef", "abcdef")

        assertTrue(viewModel.resetPassword())

        assertEquals(ResetPasswordRequest("a@b.vn", "123456", "abcdef"), api.lastRequest)
        assertTrue(viewModel.uiState.value.passwordReset)
        assertFalse(viewModel.uiState.value.isLoading)

        viewModel.onNavigated()

        assertFalse(viewModel.uiState.value.passwordReset)
    }

    /** Lệnh trả Response<Unit>: HTTP lỗi không tự ném, repository phải đổi thành lỗi. */
    @Test
    fun resetPassword_wrongCode_showsServerMessage() {
        val viewModel = createViewModel()
        viewModel.onEmailChange("a@b.vn")
        viewModel.fillReset("123456", "abcdef", "abcdef")

        api.unitResponse = errorResponse(400, "Mã không đúng hoặc đã hết hạn")
        viewModel.resetPassword()

        assertEquals("Mã không đúng hoặc đã hết hạn", viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.passwordReset)
        assertFalse(viewModel.uiState.value.isLoading)
    }
}
