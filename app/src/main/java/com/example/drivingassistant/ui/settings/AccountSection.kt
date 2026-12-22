package com.example.drivingassistant.ui.settings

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.drivingassistant.ui.auth.ErrorText
import com.example.drivingassistant.ui.auth.PasswordField
import com.example.drivingassistant.ui.components.SectionCard
import com.example.drivingassistant.ui.theme.StatusDanger

/**
 * Thẻ tài khoản trong Cài đặt: thông tin người dùng, sửa thông tin,
 * đổi mật khẩu, đăng xuất, xoá tài khoản.
 */
@Composable
internal fun AccountSection(
    viewModel: AccountViewModel
) {
    val currentUser by viewModel.user.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val user = currentUser ?: return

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

        val message = uiState.message

        if (message != null) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = { viewModel.openDialog(AccountDialog.EDIT_PROFILE) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Text("Sửa thông tin")
            }

            OutlinedButton(
                onClick = { viewModel.openDialog(AccountDialog.CHANGE_PASSWORD) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Text("Đổi mật khẩu")
            }
        }

        OutlinedButton(
            onClick = { viewModel.openDialog(AccountDialog.LOGOUT) },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text("Đăng xuất", color = StatusDanger)
        }

        // Google Play bắt buộc: app có tạo tài khoản thì phải cho xoá tài khoản trong app
        TextButton(
            onClick = { viewModel.openDialog(AccountDialog.DELETE_ACCOUNT) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text("Xoá tài khoản", color = StatusDanger)
        }
    }

    when (uiState.dialog) {
        AccountDialog.DELETE_ACCOUNT ->
            DeleteAccountDialog(
                password = uiState.deletePassword,
                isDeleting = uiState.isBusy,
                error = uiState.error,
                onPasswordChange = viewModel::onDeletePasswordChange,
                onDelete = viewModel::deleteAccount,
                onDismiss = viewModel::closeDialog
            )

        AccountDialog.EDIT_PROFILE ->
            EditProfileDialog(
                fullName = uiState.fullName,
                isSaving = uiState.isBusy,
                error = uiState.error,
                onFullNameChange = viewModel::onFullNameChange,
                onSave = viewModel::saveProfile,
                onDismiss = viewModel::closeDialog
            )

        AccountDialog.CHANGE_PASSWORD ->
            ChangePasswordDialog(
                currentPassword = uiState.currentPassword,
                newPassword = uiState.newPassword,
                confirmPassword = uiState.confirmPassword,
                isSaving = uiState.isBusy,
                error = uiState.error,
                onCurrentPasswordChange = viewModel::onCurrentPasswordChange,
                onNewPasswordChange = viewModel::onNewPasswordChange,
                onConfirmPasswordChange = viewModel::onConfirmPasswordChange,
                onSave = viewModel::changePassword,
                onDismiss = viewModel::closeDialog
            )

        AccountDialog.LOGOUT ->
            AlertDialog(
                onDismissRequest = viewModel::closeDialog,
                title = { Text("Đăng xuất?") },
                text = { Text("Bạn cần đăng nhập lại để bắt đầu hành trình mới.") },
                confirmButton = {
                    TextButton(
                        // Báo backend huỷ token; mất mạng vẫn đăng xuất trên máy
                        onClick = viewModel::logout
                    ) {
                        Text("Đăng xuất", color = StatusDanger)
                    }
                },
                dismissButton = {
                    TextButton(onClick = viewModel::closeDialog) {
                        Text("Huỷ")
                    }
                }
            )

        null -> Unit
    }
}


/** Đang lưu ([isSaving]) thì không đóng được hộp thoại. */
@Composable
private fun EditProfileDialog(
    fullName: String,
    isSaving: Boolean,
    error: String?,
    onFullNameChange: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = { Text("Sửa thông tin") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = onFullNameChange,
                    label = { Text("Họ và tên") },
                    singleLine = true,
                    enabled = !isSaving,
                    modifier = Modifier.fillMaxWidth()
                )

                ErrorText(error)
            }
        },
        confirmButton = {
            TextButton(onClick = onSave, enabled = !isSaving) {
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
    currentPassword: String,
    newPassword: String,
    confirmPassword: String,
    isSaving: Boolean,
    error: String?,
    onCurrentPasswordChange: (String) -> Unit,
    onNewPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    val focusManager = LocalFocusManager.current

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = { Text("Đổi mật khẩu") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PasswordField(
                    value = currentPassword,
                    onValueChange = onCurrentPasswordChange,
                    label = "Mật khẩu hiện tại",
                    enabled = !isSaving,
                    imeAction = ImeAction.Next,
                    onImeAction = { focusManager.moveFocus(FocusDirection.Down) }
                )

                PasswordField(
                    value = newPassword,
                    onValueChange = onNewPasswordChange,
                    label = "Mật khẩu mới",
                    enabled = !isSaving,
                    imeAction = ImeAction.Next,
                    onImeAction = { focusManager.moveFocus(FocusDirection.Down) }
                )

                PasswordField(
                    value = confirmPassword,
                    onValueChange = onConfirmPasswordChange,
                    label = "Nhập lại mật khẩu mới",
                    enabled = !isSaving,
                    imeAction = ImeAction.Done,
                    onImeAction = onSave
                )

                ErrorText(error)
            }
        },
        confirmButton = {
            TextButton(onClick = onSave, enabled = !isSaving) {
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
 * toàn bộ xe, hành trình và cảnh báo; thao tác không hoàn tác được.
 */
@Composable
private fun DeleteAccountDialog(
    password: String,
    isDeleting: Boolean,
    error: String?,
    onPasswordChange: (String) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!isDeleting) onDismiss() },
        title = { Text("Xoá tài khoản?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Tài khoản, toàn bộ xe, hành trình và cảnh báo đã lưu trên máy chủ " +
                        "sẽ bị xoá vĩnh viễn và không khôi phục được.",
                    style = MaterialTheme.typography.bodyMedium
                )

                PasswordField(
                    value = password,
                    onValueChange = onPasswordChange,
                    label = "Mật khẩu",
                    enabled = !isDeleting,
                    imeAction = ImeAction.Done,
                    onImeAction = onDelete
                )

                ErrorText(error)
            }
        },
        confirmButton = {
            TextButton(onClick = onDelete, enabled = !isDeleting) {
                Text(
                    text = if (isDeleting) "Đang xoá..." else "Xoá vĩnh viễn",
                    color = StatusDanger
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
