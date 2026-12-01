package com.example.drivingassistant.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.example.drivingassistant.data.repository.AuthRepository
import com.example.drivingassistant.data.repository.Repositories

/** Trạng thái chung của cả app, dùng cho điều hướng giữa các màn. */
class AppViewModel(
    private val auth: AuthRepository = Repositories.auth
) : ViewModel() {

    // Compose state: đăng xuất / hết phiên thì app tự về màn Đăng nhập
    val isLoggedIn: Boolean
        get() = auth.isLoggedIn

    // Thông báo hiện ở màn Đăng nhập, ví dụ sau khi đặt lại mật khẩu
    var loginNotice by mutableStateOf<String?>(null)
}
