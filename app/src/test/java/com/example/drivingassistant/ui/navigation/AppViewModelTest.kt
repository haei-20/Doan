package com.example.drivingassistant.ui.navigation

import android.content.ContextWrapper
import com.example.drivingassistant.data.local.AppSettings
import com.example.drivingassistant.data.local.ThemeMode
import com.example.drivingassistant.data.repository.AuthRepository
import com.example.drivingassistant.data.repository.SettingsRepository
import com.example.drivingassistant.data.repository.TripRepository
import com.example.drivingassistant.testing.FakeApi
import com.example.drivingassistant.testing.MainDispatcherRule
import com.example.drivingassistant.testing.offline
import com.example.drivingassistant.testing.signIn
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AppViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val api = FakeApi()
    private val authRepository = AuthRepository(api)

    private val viewModels = mutableListOf<AppViewModel>()

    // onAppStarted() không được gọi trong các test này nên TripRepository không cần Context thật
    private val tripRepository = TripRepository(ContextWrapper(null), api)

    private fun createViewModel() =
        AppViewModel(authRepository, SettingsRepository(), tripRepository).also { viewModels += it }

    // Dừng coroutine lắng nghe của ViewModel, không để rò sang test sau
    @After
    fun tearDown() {
        viewModels.forEach { it.viewModelScope.cancel() }
    }

    @Test
    fun themeMode_followsSettings() {
        val viewModel = createViewModel()

        assertEquals(ThemeMode.SYSTEM, viewModel.themeMode.value)

        AppSettings.updateThemeMode(ThemeMode.DARK)

        assertEquals(ThemeMode.DARK, viewModel.themeMode.value)
    }

    @Test
    fun isLoggedIn_startsFromSavedSession() {
        signIn()

        assertTrue(createViewModel().isLoggedIn.value)
    }

    @Test
    fun isLoggedIn_followsLoginAndLogout() = runTest {
        val viewModel = createViewModel()

        assertFalse(viewModel.isLoggedIn.value)

        authRepository.login("  a@example.com ", "secret")

        assertTrue(viewModel.isLoggedIn.value)
        assertEquals(listOf("login"), api.calls)

        authRepository.logout()

        assertFalse(viewModel.isLoggedIn.value)
    }

    @Test
    fun logout_offline_stillSignsOut() = runTest {
        signIn()
        val viewModel = createViewModel()
        api.error = offline

        authRepository.logout()

        assertFalse(viewModel.isLoggedIn.value)
        assertEquals(listOf("logout"), api.calls)
    }

    @Test
    fun loginNotice_setAfterPasswordReset_clearedOnLeave() {
        val viewModel = createViewModel()

        assertNull(viewModel.loginNotice.value)

        viewModel.onPasswordReset()

        assertEquals(AppViewModel.PASSWORD_RESET_NOTICE, viewModel.loginNotice.value)

        viewModel.clearLoginNotice()

        assertNull(viewModel.loginNotice.value)
    }
}
