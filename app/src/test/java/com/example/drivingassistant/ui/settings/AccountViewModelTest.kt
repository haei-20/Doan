package com.example.drivingassistant.ui.settings

import androidx.lifecycle.viewModelScope
import com.example.drivingassistant.data.local.AuthSession
import com.example.drivingassistant.data.local.StoredTrip
import com.example.drivingassistant.data.local.TripStore
import com.example.drivingassistant.data.remote.ChangePasswordRequest
import com.example.drivingassistant.data.remote.DeleteAccountRequest
import com.example.drivingassistant.data.remote.TripEndRequest
import com.example.drivingassistant.data.remote.UpdateProfileRequest
import com.example.drivingassistant.data.repository.AuthRepository
import com.example.drivingassistant.testing.FakeApi
import com.example.drivingassistant.testing.MainDispatcherRule
import com.example.drivingassistant.testing.errorResponse
import com.example.drivingassistant.testing.offline
import com.example.drivingassistant.testing.signIn
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class AccountViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val api = FakeApi()

    // Tạo lần đầu trong thân test, sau khi rule đã đặt Main
    private val viewModel by lazy { AccountViewModel(AuthRepository(api)) }

    private val state get() = viewModel.uiState.value

    @Before
    fun login() {
        signIn()
    }

    @After
    fun tearDown() {
        viewModel.viewModelScope.cancel()
    }

    @Test
    fun user_followsSession() {
        assertEquals("Nguyễn Văn A", viewModel.user.value?.fullName)

        AuthSession.clear()

        assertNull(viewModel.user.value)
    }

    @Test
    fun editProfile_startsWithCurrentName() {
        viewModel.openDialog(AccountDialog.EDIT_PROFILE)

        assertEquals(
            AccountUiState(dialog = AccountDialog.EDIT_PROFILE, fullName = "Nguyễn Văn A"),
            state
        )
    }

    @Test
    fun saveProfile_updatesNameAndClosesDialog() {
        viewModel.openDialog(AccountDialog.EDIT_PROFILE)
        viewModel.onFullNameChange(" Trần B ")
        viewModel.saveProfile()

        assertEquals(UpdateProfileRequest("Trần B"), api.lastRequest)
        assertEquals("Trần B", viewModel.user.value?.fullName)
        assertEquals(AccountUiState(message = "Đã cập nhật thông tin"), state)
    }

    @Test
    fun saveProfile_errorsStayInDialog() {
        viewModel.openDialog(AccountDialog.EDIT_PROFILE)

        viewModel.onFullNameChange(" ")
        viewModel.saveProfile()
        assertEquals("Vui lòng nhập họ tên", state.error)
        assertTrue(api.calls.isEmpty())

        // Gõ lại thì xoá lỗi
        viewModel.onFullNameChange("Trần B")
        assertNull(state.error)

        api.error = offline
        viewModel.saveProfile()

        assertEquals(
            AccountUiState(
                dialog = AccountDialog.EDIT_PROFILE,
                fullName = "Trần B",
                error = "Không kết nối được máy chủ. Vui lòng kiểm tra mạng và thử lại."
            ),
            state
        )
        assertEquals("Nguyễn Văn A", viewModel.user.value?.fullName)
    }

    @Test
    fun changePassword_inputIsCheckedInOrder() {
        viewModel.openDialog(AccountDialog.CHANGE_PASSWORD)

        viewModel.changePassword()
        assertEquals("Vui lòng nhập mật khẩu hiện tại", state.error)

        viewModel.onCurrentPasswordChange("cu")
        viewModel.onNewPasswordChange("12345")
        viewModel.changePassword()
        assertEquals("Mật khẩu cần ít nhất 6 ký tự", state.error)

        viewModel.onNewPasswordChange("123456")
        viewModel.onConfirmPasswordChange("123457")
        viewModel.changePassword()
        assertEquals("Mật khẩu nhập lại không khớp", state.error)

        assertTrue(api.calls.isEmpty())
    }

    @Test
    fun changePassword_successAndWrongCurrentPassword() {
        viewModel.openDialog(AccountDialog.CHANGE_PASSWORD)
        viewModel.onCurrentPasswordChange("sai")
        viewModel.onNewPasswordChange("123456")
        viewModel.onConfirmPasswordChange("123456")

        api.unitResponse = errorResponse(400, "Mật khẩu hiện tại không đúng")
        viewModel.changePassword()

        assertEquals("Mật khẩu hiện tại không đúng", state.error)
        assertEquals(AccountDialog.CHANGE_PASSWORD, state.dialog)
        assertFalse(state.isBusy)

        api.unitResponse = Response.success(Unit)
        viewModel.onCurrentPasswordChange("cu")
        viewModel.changePassword()

        assertEquals(ChangePasswordRequest("cu", "123456"), api.lastRequest)
        assertEquals(AccountUiState(message = "Đã đổi mật khẩu"), state)
    }

    /** Đang gửi thì không đóng hộp thoại, không gửi lần hai. */
    @Test
    fun dialog_isLockedWhileBusy() = runTest {
        val gate = CompletableDeferred<Unit>()
        api.gate = gate

        viewModel.openDialog(AccountDialog.EDIT_PROFILE)
        viewModel.onFullNameChange("Trần B")
        viewModel.saveProfile()
        viewModel.saveProfile()
        viewModel.closeDialog()

        assertTrue(state.isBusy)
        assertEquals(AccountDialog.EDIT_PROFILE, state.dialog)
        assertEquals(listOf("updateMe"), api.calls)

        gate.complete(Unit)
        runCurrent()

        assertEquals(AccountUiState(message = "Đã cập nhật thông tin"), state)
    }

    @Test
    fun openingDialog_clearsMessageExceptLogout_andResetsInputs() {
        viewModel.openDialog(AccountDialog.EDIT_PROFILE)
        viewModel.saveProfile()

        viewModel.openDialog(AccountDialog.LOGOUT)
        assertEquals("Đã cập nhật thông tin", state.message)

        // Huỷ hộp thoại vẫn giữ thông báo
        viewModel.closeDialog()
        assertEquals(AccountUiState(message = "Đã cập nhật thông tin"), state)

        viewModel.openDialog(AccountDialog.CHANGE_PASSWORD)
        viewModel.onCurrentPasswordChange("cu")
        assertNull(state.message)

        viewModel.closeDialog()
        viewModel.openDialog(AccountDialog.CHANGE_PASSWORD)
        assertEquals(AccountUiState(dialog = AccountDialog.CHANGE_PASSWORD), state)
    }

    /** Xoá tài khoản: bỏ hành trình chờ gửi của tài khoản này, giữ của tài khoản khác. */
    @Test
    fun deleteAccount_clearsOwnPendingTripsAndSession() {
        addPendingTrip("cua-toi", userId = 1)
        addPendingTrip("nguoi-khac", userId = 2)

        viewModel.openDialog(AccountDialog.DELETE_ACCOUNT)
        viewModel.onDeletePasswordChange("123456")
        viewModel.deleteAccount()

        assertEquals(DeleteAccountRequest("123456"), api.lastRequest)
        assertEquals(listOf("nguoi-khac"), TripStore.pending().map { it.localId })
        assertFalse(AuthSession.isLoggedIn)
        assertNull(AuthSession.token)
        assertNull(viewModel.user.value)
        assertEquals(AccountUiState(), state)
    }

    @Test
    fun deleteAccount_wrongPasswordKeepsEverything() {
        addPendingTrip("cua-toi", userId = 1)
        viewModel.openDialog(AccountDialog.DELETE_ACCOUNT)

        viewModel.deleteAccount()
        assertEquals("Vui lòng nhập mật khẩu", state.error)
        assertTrue(api.calls.isEmpty())

        api.unitResponse = errorResponse(400, "Mật khẩu không đúng")
        viewModel.onDeletePasswordChange("sai")
        viewModel.deleteAccount()

        assertEquals("Mật khẩu không đúng", state.error)
        assertEquals(AccountDialog.DELETE_ACCOUNT, state.dialog)
        assertEquals(1, TripStore.pending().size)
        assertTrue(AuthSession.isLoggedIn)
    }

    @Test
    fun logout_offlineStillSignsOut() {
        api.error = offline

        viewModel.openDialog(AccountDialog.LOGOUT)
        viewModel.logout()

        assertEquals(listOf("logout"), api.calls)
        assertFalse(AuthSession.isLoggedIn)
        assertNull(viewModel.user.value)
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
