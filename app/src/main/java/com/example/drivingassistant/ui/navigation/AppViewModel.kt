package com.example.drivingassistant.ui.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.drivingassistant.DrivingAssistantApplication
import com.example.drivingassistant.data.local.ThemeMode
import com.example.drivingassistant.data.repository.AuthRepository
import com.example.drivingassistant.data.repository.SettingsRepository
import com.example.drivingassistant.data.repository.TripRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn

/**
 * Trạng thái cấp app: giao diện sáng / tối (MainActivity), đăng nhập (điều hướng) và việc
 * cần làm mỗi lần mở app.
 */
class AppViewModel(
    authRepository: AuthRepository,
    settingsRepository: SettingsRepository,
    private val tripRepository: TripRepository
) : ViewModel() {

    val themeMode: StateFlow<ThemeMode> = settingsRepository.themeMode

    /**
     * Đăng nhập / đăng xuất / hết phiên (401). Eagerly để [StateFlow.value] luôn đúng cả khi
     * giao diện chưa lắng nghe (điều hướng đọc nó để chọn màn mở đầu).
     */
    val isLoggedIn: StateFlow<Boolean> =
        authRepository.isLoggedInFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = authRepository.isLoggedIn
        )

    private val _loginNotice = MutableStateFlow<String?>(null)

    /** Thông báo hiện ở màn Đăng nhập, ví dụ sau khi đặt lại mật khẩu; null = không có. */
    val loginNotice: StateFlow<String?> = _loginNotice.asStateFlow()

    fun onPasswordReset() {
        _loginNotice.value = PASSWORD_RESET_NOTICE
    }

    /** Rời màn Đăng nhập (đăng nhập xong, sang Đăng ký / Quên mật khẩu) thì bỏ thông báo. */
    fun clearLoginNotice() {
        _loginNotice.value = null
    }

    /** MainActivity gọi mỗi lần được tạo: khôi phục hành trình bị ngắt, hẹn gửi hành trình chờ. */
    fun onAppStarted() {
        tripRepository.recoverAfterLaunch()
    }

    /** App xuống nền: hành trình đang chạy tự kết thúc nếu quá 1 phút không quay lại. */
    fun onAppBackground() {
        tripRepository.onAppBackground()
    }

    fun onAppForeground() {
        tripRepository.onAppForeground()
    }

    companion object {
        const val PASSWORD_RESET_NOTICE = "Đã đặt lại mật khẩu, hãy đăng nhập bằng mật khẩu mới"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as DrivingAssistantApplication
                AppViewModel(
                    app.container.authRepository,
                    app.container.settingsRepository,
                    app.container.tripRepository
                )
            }
        }
    }
}
