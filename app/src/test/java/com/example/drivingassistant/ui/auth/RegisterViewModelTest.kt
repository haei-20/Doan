package com.example.drivingassistant.ui.auth

import androidx.lifecycle.SavedStateHandle
import com.example.drivingassistant.data.local.AuthSession
import com.example.drivingassistant.data.remote.RegisterRequest
import com.example.drivingassistant.data.repository.AuthRepository
import com.example.drivingassistant.testing.FakeApi
import com.example.drivingassistant.testing.MainDispatcherRule
import com.example.drivingassistant.testing.serverError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class RegisterViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val api = FakeApi()
    private val authRepository = AuthRepository(api)

    private fun createViewModel(handle: SavedStateHandle = SavedStateHandle()) =
        RegisterViewModel(handle, authRepository)

    private fun RegisterViewModel.fill(
        fullName: String,
        email: String,
        password: String,
        confirmPassword: String
    ) {
        onFullNameChange(fullName)
        onEmailChange(email)
        onPasswordChange(password)
        onConfirmPasswordChange(confirmPassword)
    }

    @Test
    fun submit_inputCheckedInOrder() {
        val viewModel = createViewModel()

        fun errorOf(name: String, email: String, password: String, confirm: String): String? {
            viewModel.fill(name, email, password, confirm)
            assertFalse(viewModel.submit())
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
    fun inputChange_clearsError() {
        val viewModel = createViewModel()

        viewModel.submit()
        viewModel.onConfirmPasswordChange("1")

        assertNull(viewModel.uiState.value.errorMessage)
    }

    @Test
    fun submit_success_signsInTrimsAndNavigatesOnce() {
        val viewModel = createViewModel()

        viewModel.fill(" Nguyễn Văn A ", " a@b.vn ", "123456", "123456")
        assertTrue(viewModel.submit())

        assertEquals(RegisterRequest("a@b.vn", "123456", "Nguyễn Văn A"), api.lastRequest)
        assertTrue(viewModel.uiState.value.registered)
        assertFalse(viewModel.uiState.value.isLoading)
        assertTrue(AuthSession.isLoggedIn)

        viewModel.onNavigated()

        assertFalse(viewModel.uiState.value.registered)
    }

    @Test
    fun submit_serverError_isShown() {
        val viewModel = createViewModel()

        api.error = serverError(409, "Email đã được đăng ký")
        viewModel.fill("A", "a@b.vn", "123456", "123456")
        viewModel.submit()

        assertEquals("Email đã được đăng ký", viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.registered)
        assertFalse(viewModel.uiState.value.isLoading)
        assertFalse(AuthSession.isLoggedIn)
    }

    @Test
    fun input_restoredAfterProcessDeath() {
        val handle = SavedStateHandle()
        createViewModel(handle).fill("A", "a@b.vn", "123456", "1234567")

        assertEquals(
            RegisterUiState(
                fullName = "A",
                email = "a@b.vn",
                password = "123456",
                confirmPassword = "1234567"
            ),
            createViewModel(handle).uiState.value
        )
    }
}
