package com.example.drivingassistant.screen.settings

import com.example.drivingassistant.data.local.AuthSession
import com.example.drivingassistant.data.local.StoredTrip
import com.example.drivingassistant.data.local.TripStore
import com.example.drivingassistant.data.repository.AuthRepository
import com.example.drivingassistant.network.ChangePasswordRequest
import com.example.drivingassistant.network.DeleteAccountRequest
import com.example.drivingassistant.network.TripEndRequest
import com.example.drivingassistant.network.UpdateProfileRequest
import com.example.drivingassistant.testing.FakeApi
import com.example.drivingassistant.testing.ViewModelRule
import com.example.drivingassistant.testing.errorResponse
import com.example.drivingassistant.testing.offline
import com.example.drivingassistant.testing.signIn
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AccountViewModelTest {

    @get:Rule
    val rule = ViewModelRule()

    private val api = FakeApi()
    private val viewModel = AccountViewModel(AuthRepository(api))

    private val state get() = viewModel.uiState.value

    @Before
    fun login() {
        signIn()
    }

    @Test
    fun saveProfileUpdatesNameAndClosesDialog() {
        viewModel.openDialog(AccountDialog.EDIT_PROFILE)
        viewModel.saveProfile(" Trần B ")

        assertEquals(UpdateProfileRequest("Trần B"), api.lastRequest)
        assertEquals("Trần B", viewModel.user?.fullName)
        assertEquals(AccountUiState(message = "Đã cập nhật thông tin"), state)
    }

    @Test
    fun saveProfileErrorsStayInDialog() {
        viewModel.openDialog(AccountDialog.EDIT_PROFILE)

        viewModel.saveProfile(" ")
        assertEquals("Vui lòng nhập họ tên", state.error)
        assertTrue(api.calls.isEmpty())

        viewModel.clearError()
        assertNull(state.error)

        api.error = offline
        viewModel.saveProfile("Trần B")

        assertEquals(
            AccountUiState(
                dialog = AccountDialog.EDIT_PROFILE,
                error = "Không kết nối được máy chủ. Vui lòng kiểm tra mạng và thử lại."
            ),
            state
        )
        assertEquals("Nguyễn Văn A", viewModel.user?.fullName)
    }

    @Test
    fun changePasswordInputIsCheckedInOrder() {
        viewModel.openDialog(AccountDialog.CHANGE_PASSWORD)

        viewModel.changePassword("", "", "")
        assertEquals("Vui lòng nhập mật khẩu hiện tại", state.error)

        viewModel.changePassword("cu", "12345", "")
        assertEquals("Mật khẩu cần ít nhất 6 ký tự", state.error)

        viewModel.changePassword("cu", "123456", "123457")
        assertEquals("Mật khẩu nhập lại không khớp", state.error)

        assertTrue(api.calls.isEmpty())
    }

    @Test
    fun changePasswordSuccessAndWrongCurrentPassword() {
        viewModel.openDialog(AccountDialog.CHANGE_PASSWORD)

        api.unitResponse = errorResponse(400, "Mật khẩu hiện tại không đúng")
        viewModel.changePassword("sai", "123456", "123456")
        assertEquals("Mật khẩu hiện tại không đúng", state.error)
        assertEquals(AccountDialog.CHANGE_PASSWORD, state.dialog)

        api.unitResponse = retrofit2.Response.success(Unit)
        viewModel.changePassword("cu", "123456", "123456")

        assertEquals(ChangePasswordRequest("cu", "123456"), api.lastRequest)
        assertEquals(AccountUiState(message = "Đã đổi mật khẩu"), state)
    }

    /** Đang gửi thì không đóng hộp thoại, không gửi lần hai. */
    @Test
    fun dialogIsLockedWhileBusy() = runTest {
        val gate = CompletableDeferred<Unit>()
        api.gate = gate

        viewModel.openDialog(AccountDialog.EDIT_PROFILE)
        viewModel.saveProfile("Trần B")
        viewModel.saveProfile("Trần B")
        viewModel.closeDialog()

        assertTrue(state.isBusy)
        assertEquals(AccountDialog.EDIT_PROFILE, state.dialog)
        assertEquals(listOf("updateMe"), api.calls)

        gate.complete(Unit)
        runCurrent()

        assertEquals(AccountUiState(message = "Đã cập nhật thông tin"), state)
    }

    @Test
    fun openingDialogClearsMessageExceptLogout() {
        viewModel.openDialog(AccountDialog.EDIT_PROFILE)
        viewModel.saveProfile("Trần B")

        viewModel.openDialog(AccountDialog.LOGOUT)
        assertEquals("Đã cập nhật thông tin", state.message)

        viewModel.closeDialog()
        assertEquals(AccountUiState(message = "Đã cập nhật thông tin"), state)

        viewModel.openDialog(AccountDialog.CHANGE_PASSWORD)
        assertEquals(AccountUiState(dialog = AccountDialog.CHANGE_PASSWORD), state)
    }

    /** Xoá tài khoản: bỏ hành trình chờ gửi của tài khoản này, giữ của tài khoản khác. */
    @Test
    fun deleteAccountClearsOwnPendingTripsAndSession() {
        addPendingTrip("cua-toi", userId = 1)
        addPendingTrip("nguoi-khac", userId = 2)

        viewModel.openDialog(AccountDialog.DELETE_ACCOUNT)
        viewModel.deleteAccount("123456")

        assertEquals(DeleteAccountRequest("123456"), api.lastRequest)
        assertEquals(listOf("nguoi-khac"), TripStore.pending().map { it.localId })
        assertFalse(AuthSession.isLoggedIn)
        assertNull(AuthSession.token)
        assertEquals(AccountUiState(), state)
    }

    @Test
    fun deleteAccountWrongPasswordKeepsEverything() {
        addPendingTrip("cua-toi", userId = 1)
        viewModel.openDialog(AccountDialog.DELETE_ACCOUNT)

        viewModel.deleteAccount("")
        assertEquals("Vui lòng nhập mật khẩu", state.error)

        api.unitResponse = errorResponse(400, "Mật khẩu không đúng")
        viewModel.deleteAccount("sai")

        assertEquals("Mật khẩu không đúng", state.error)
        assertEquals(AccountDialog.DELETE_ACCOUNT, state.dialog)
        assertEquals(1, TripStore.pending().size)
        assertTrue(AuthSession.isLoggedIn)
    }

    @Test
    fun logoutOfflineStillSignsOut() {
        api.error = offline

        viewModel.openDialog(AccountDialog.LOGOUT)
        viewModel.logout()

        assertEquals(listOf("logout"), api.calls)
        assertFalse(AuthSession.isLoggedIn)
        assertNull(state.dialog)
    }

    private fun addPendingTrip(localId: String, userId: Long) {
        TripStore.saveActive(
            StoredTrip(
                localId = localId,
                userId = userId,
                serverId = null,
                startedAt = "2026-11-10T08:00:00+07:00",
                startLatitude = null,
                startLongitude = null
            )
        )
        TripStore.finishActive(TripEndRequest(endedAt = "2026-11-10T09:00:00+07:00"))
    }
}
