package com.example.drivingassistant.ui.settings

/** Hộp thoại đang mở trong thẻ Tài khoản. */
enum class AccountDialog {
    EDIT_PROFILE,
    CHANGE_PASSWORD,
    LOGOUT,
    DELETE_ACCOUNT
}

/**
 * Trạng thái thẻ Tài khoản trong Cài đặt. Người dùng đang đăng nhập đọc từ
 * [AccountViewModel.user].
 *
 * fullName: ô họ tên của hộp thoại Sửa thông tin.
 * currentPassword, newPassword, confirmPassword: ô của hộp thoại Đổi mật khẩu.
 * deletePassword: ô mật khẩu của hộp thoại Xoá tài khoản.
 * isBusy, error: của hộp thoại đang mở (đang gửi lên máy chủ, lỗi nhập hoặc lỗi máy chủ).
 * message: thông báo hiện trong thẻ sau khi lưu thành công.
 */
data class AccountUiState(
    val dialog: AccountDialog? = null,
    val fullName: String = "",
    val currentPassword: String = "",
    val newPassword: String = "",
    val confirmPassword: String = "",
    val deletePassword: String = "",
    val isBusy: Boolean = false,
    val error: String? = null,
    val message: String? = null
)
