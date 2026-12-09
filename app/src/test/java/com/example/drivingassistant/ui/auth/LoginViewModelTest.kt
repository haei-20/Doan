package com.example.drivingassistant.ui.auth

import androidx.lifecycle.SavedStateHandle
import com.example.drivingassistant.data.local.AuthSession
import com.example.drivingassistant.data.remote.LoginRequest
import com.example.drivingassistant.data.repository.AuthRepository
import com.example.drivingassistant.testing.FakeApi
import com.example.drivingassistant.testing.MainDispatcherRule
import com.example.drivingassistant.testing.offline
import com.example.drivingassistant.testing.serverError
import com.example.drivingassistant.testing.testUser
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val api = FakeApi()
    private val authRepository = AuthRepository(api)

    private fun createViewModel(handle: SavedStateHandle = SavedStateHandle()) =
        LoginViewModel(handle, authRepository)

    private fun LoginViewModel.fill(email: String, password: String) {
        onEmailChange(email)
        onPasswordChange(password)
    }

    @Test
    fun submit_blankInput_rejectedWithoutCallingServer() {
        val viewModel = createViewModel()

        viewModel.fill("  ", "123456")
        assertFalse(viewModel.submit())
        assertEquals("Vui lòng nhập email và mật khẩu", viewModel.uiState.value.errorMessage)

        viewModel.fill("a@example.com", "")
        assertFalse(viewModel.submit())
        assertEquals("Vui lòng nhập email và mật khẩu", viewModel.uiState.value.errorMessage)

        assertTrue(api.calls.isEmpty())
    }

    @Test
    fun inputChange_clearsError() {
        val viewModel = createViewModel()

        viewModel.submit()
        viewModel.onEmailChange("a")

        assertNull(viewModel.uiState.value.errorMessage)
        assertEquals("a", viewModel.uiState.value.email)
    }

    @Test
    fun submit_success_savesSessionTrimsEmailAndNavigatesOnce() {
        val viewModel = createViewModel()

        viewModel.fill(" a@example.com ", "123456")
        assertTrue(viewModel.submit())

        assertEquals(LoginRequest("a@example.com", "123456"), api.lastRequest)
        assertEquals(
            LoginUiState(email = " a@example.com ", password = "123456", loggedIn = true),
            viewModel.uiState.value
        )
        assertEquals("token", AuthSession.token)
        assertEquals(testUser.email, AuthSession.user?.email)

        viewModel.onNavigated()

        assertFalse(viewModel.uiState.value.loggedIn)
    }

    @Test
    fun submit_offlineAndServerErrors_areShown() {
        val viewModel = createViewModel()
        viewModel.fill("a@example.com", "123456")

        api.error = offline
        viewModel.submit()
        assertEquals(
            "Không kết nối được máy chủ. Vui lòng kiểm tra mạng và thử lại.",
            viewModel.uiState.value.errorMessage
        )

        api.error = serverError(401, "Email hoặc mật khẩu không đúng")
        viewModel.submit()
        assertEquals("Email hoặc mật khẩu không đúng", viewModel.uiState.value.errorMessage)

        assertFalse(viewModel.uiState.value.loggedIn)
        assertFalse(viewModel.uiState.value.isLoading)
        assertNull(AuthSession.user)
    }

    @Test
    fun submit_secondTapWhileLoading_isIgnored() = runTest {
        val viewModel = createViewModel()
        val gate = CompletableDeferred<Unit>()
        api.gate = gate
        viewModel.fill("a@example.com", "123456")

        assertTrue(viewModel.submit())
        assertTrue(viewModel.uiState.value.isLoading)
        assertFalse(viewModel.submit())
        assertEquals(listOf("login"), api.calls)

        gate.complete(Unit)
        runCurrent()

        assertTrue(viewModel.uiState.value.loggedIn)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun input_restoredAfterProcessDeath() {
        val handle = SavedStateHandle()
        createViewModel(handle).fill("a@example.com", "123456")

        val restored = createViewModel(handle).uiState.value

        assertEquals("a@example.com", restored.email)
        assertEquals("123456", restored.password)
    }
}
