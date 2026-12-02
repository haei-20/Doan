package com.example.drivingassistant.screen.settings

import com.example.drivingassistant.ui.theme.dangerText
import com.example.drivingassistant.ui.theme.ControlShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.drivingassistant.data.local.AuthSession
import com.example.drivingassistant.data.local.TripStore
import com.example.drivingassistant.network.ChangePasswordRequest
import com.example.drivingassistant.network.DeleteAccountRequest
import com.example.drivingassistant.network.RetrofitClient
import com.example.drivingassistant.network.UpdateProfileRequest
import com.example.drivingassistant.network.toUserMessage
import com.example.drivingassistant.screen.auth.ErrorText
import com.example.drivingassistant.screen.auth.PasswordField
import com.example.drivingassistant.screen.auth.validatePassword
import com.example.drivingassistant.ui.components.SectionCard
import com.example.drivingassistant.ui.theme.StatusDanger
import kotlinx.coroutines.launch
import retrofit2.HttpException

/**
 * Thẻ tài khoản trong Cài đặt: thông tin người dùng, sửa thông tin,
 * đổi mật khẩu, đăng xuất, xoá tài khoản.
 */
@Composable
internal fun AccountSection() {
    val user = AuthSession.user ?: return
    val coroutineScope = rememberCoroutineScope()

    var showEditProfile by remember { mutableStateOf(false) }
    var showChangePassword by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }
    var showDeleteAccount by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    SectionCard(title = "Tài khoản") {

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = user.fullName.trim().firstOrNull()?.uppercase() ?: "?",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = user.fullName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = user.email,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (message != null) {
            Text(
                text = message!!,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = { message = null; showEditProfile = true },
                shape = ControlShape,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Text("Sửa thông tin")
            }

            OutlinedButton(
                onClick = { message = null; showChangePassword = true },
                shape = ControlShape,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Text("Đổi mật khẩu")
            }
        }

        OutlinedButton(
            onClick = { showLogoutConfirm = true },
            shape = ControlShape,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text("Đăng xuất", color = dangerText())
        }

        // Google Play bắt buộc: app có tạo tài khoản thì phải cho xoá tài khoản trong app
        TextButton(
            onClick = { message = null; showDeleteAccount = true },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text("Xoá tài khoản", color = dangerText())
        }
    }

    if (showDeleteAccount) {
        DeleteAccountDialog(
            onDismiss = { showDeleteAccount = false },
            onDeleted = {
                showDeleteAccount = false

                // Hành trình chưa gửi của tài khoản này không còn nơi để gửi
                TripStore.pending()
                    .filter { it.userId == user.id }
                    .forEach { TripStore.removePending(it.localId) }

                AuthSession.clear()
            }
        )
    }

    if (showEditProfile) {
        EditProfileDialog(
            initialFullName = user.fullName,
            onDismiss = { showEditProfile = false },
            onSaved = {
                showEditProfile = false
                message = "Đã cập nhật thông tin"
            }
        )
    }

    if (showChangePassword) {
        ChangePasswordDialog(
            onDismiss = { showChangePassword = false },
            onChanged = {
                showChangePassword = false
                message = "Đã đổi mật khẩu"
            }
        )
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            title = { Text("Đăng xuất?") },
            text = { Text("Bạn cần đăng nhập lại để bắt đầu hành trình mới.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutConfirm = false

                        coroutineScope.launch {
                            // Báo backend huỷ token; mất mạng vẫn đăng xuất trên máy
                            try {
                                RetrofitClient.api.logout()
                            } catch (e: Exception) {
                                // bỏ qua
                            }
                            AuthSession.clear()
                        }
                    }
                ) {
                    Text("Đăng xuất", color = dangerText())
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) {
                    Text("Huỷ")
                }
            }
        )
    }
}


@Composable
private fun EditProfileDialog(
    initialFullName: String,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()

    var fullName by remember { mutableStateOf(initialFullName) }
    var isSaving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun save() {
        error = if (fullName.isBlank()) "Vui lòng nhập họ tên" else null
        if (error != null) return

        coroutineScope.launch {
            isSaving = true
            try {
                val updated =
                    RetrofitClient.api.updateMe(
                        UpdateProfileRequest(
                            fullName = fullName.trim()
                        )
                    )
                AuthSession.updateUser(updated)
                onSaved()
            } catch (e: Exception) {
                error = e.toUserMessage("Không lưu được thông tin")
            } finally {
                isSaving = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = { Text("Sửa thông tin") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it; error = null },
                    label = { Text("Họ và tên") },
                    singleLine = true,
                    enabled = !isSaving,
                    modifier = Modifier.fillMaxWidth()
                )

                ErrorText(error)
            }
        },
        confirmButton = {
            TextButton(onClick = ::save, enabled = !isSaving) {
                Text(if (isSaving) "Đang lưu..." else "Lưu")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text("Huỷ")
            }
        }
    )
}


@Composable
private fun ChangePasswordDialog(
    onDismiss: () -> Unit,
    onChanged: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun save() {
        error = when {
            currentPassword.isEmpty() -> "Vui lòng nhập mật khẩu hiện tại"
            validatePassword(newPassword) != null -> validatePassword(newPassword)
            newPassword != confirmPassword -> "Mật khẩu nhập lại không khớp"
            else -> null
        }
        if (error != null) return

        coroutineScope.launch {
            isSaving = true
            try {
                val response =
                    RetrofitClient.api.changePassword(
                        ChangePasswordRequest(
                            currentPassword = currentPassword,
                            newPassword = newPassword
                        )
                    )

                if (response.isSuccessful) {
                    onChanged()
                } else {
                    error = HttpException(response).toUserMessage("Không đổi được mật khẩu")
                }
            } catch (e: Exception) {
                error = e.toUserMessage("Không đổi được mật khẩu")
            } finally {
                isSaving = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = { Text("Đổi mật khẩu") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PasswordField(
                    value = currentPassword,
                    onValueChange = { currentPassword = it; error = null },
                    label = "Mật khẩu hiện tại",
                    enabled = !isSaving,
                    imeAction = ImeAction.Next,
                    onImeAction = { focusManager.moveFocus(FocusDirection.Down) }
                )

                PasswordField(
                    value = newPassword,
                    onValueChange = { newPassword = it; error = null },
                    label = "Mật khẩu mới",
                    enabled = !isSaving,
                    imeAction = ImeAction.Next,
                    onImeAction = { focusManager.moveFocus(FocusDirection.Down) }
                )

                PasswordField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it; error = null },
                    label = "Nhập lại mật khẩu mới",
                    enabled = !isSaving,
                    imeAction = ImeAction.Done,
                    onImeAction = ::save
                )

                ErrorText(error)
            }
        },
        confirmButton = {
            TextButton(onClick = ::save, enabled = !isSaving) {
                Text(if (isSaving) "Đang lưu..." else "Đổi mật khẩu")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text("Huỷ")
            }
        }
    )
}


/**
 * Xoá tài khoản: nhập lại mật khẩu để xác nhận. Máy chủ xoá tài khoản cùng
 * toàn bộ hành trình và cảnh báo; thao tác không hoàn tác được.
 */
@Composable
private fun DeleteAccountDialog(
    onDismiss: () -> Unit,
    onDeleted: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()

    var password by remember { mutableStateOf("") }
    var isDeleting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun delete() {
        error = if (password.isEmpty()) "Vui lòng nhập mật khẩu" else null
        if (error != null) return

        coroutineScope.launch {
            isDeleting = true
            try {
                val response =
                    RetrofitClient.api.deleteMe(
                        DeleteAccountRequest(password = password)
                    )

                if (response.isSuccessful) {
                    onDeleted()
                } else {
                    error = HttpException(response).toUserMessage("Không xoá được tài khoản")
                }
            } catch (e: Exception) {
                error = e.toUserMessage("Không xoá được tài khoản")
            } finally {
                isDeleting = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isDeleting) onDismiss() },
        title = { Text("Xoá tài khoản?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Tài khoản, toàn bộ hành trình và cảnh báo đã lưu trên máy chủ " +
                        "sẽ bị xoá vĩnh viễn và không khôi phục được.",
                    style = MaterialTheme.typography.bodyMedium
                )

                PasswordField(
                    value = password,
                    onValueChange = { password = it; error = null },
                    label = "Mật khẩu",
                    enabled = !isDeleting,
                    imeAction = ImeAction.Done,
                    onImeAction = ::delete
                )

                ErrorText(error)
            }
        },
        confirmButton = {
            TextButton(onClick = ::delete, enabled = !isDeleting) {
                Text(
                    text = if (isDeleting) "Đang xoá..." else "Xoá vĩnh viễn",
                    color = dangerText()
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isDeleting) {
                Text("Huỷ")
            }
        }
    )
}
