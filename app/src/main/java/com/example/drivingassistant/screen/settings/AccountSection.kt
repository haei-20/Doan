package com.example.drivingassistant.screen.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.drivingassistant.preview.PartPreviews
import com.example.drivingassistant.preview.PortraitPreviews
import com.example.drivingassistant.preview.PreviewApp
import com.example.drivingassistant.preview.PreviewData
import com.example.drivingassistant.preview.PreviewPart
import com.example.drivingassistant.screen.auth.ErrorText
import com.example.drivingassistant.screen.auth.PasswordField
import com.example.drivingassistant.ui.components.SecondaryButton
import com.example.drivingassistant.ui.components.SectionCard

/**
 * Thẻ tài khoản trong Cài đặt: thông tin người dùng, sửa thông tin,
 * đổi mật khẩu, đăng xuất, xoá tài khoản.
 */
@Composable
internal fun AccountSection(
    viewModel: AccountViewModel = viewModel { AccountViewModel() }
) {
    val user = viewModel.user ?: return
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    AccountCard(
        fullName = user.fullName,
        email = user.email,
        message = state.message,
        onOpenDialog = viewModel::openDialog
    )

    when (state.dialog) {
        AccountDialog.EDIT_PROFILE -> EditProfileDialog(
            initialFullName = user.fullName,
            isSaving = state.isBusy,
            error = state.error,
            onInputChanged = viewModel::clearError,
            onSave = viewModel::saveProfile,
            onDismiss = viewModel::closeDialog
        )

        AccountDialog.CHANGE_PASSWORD -> ChangePasswordDialog(
            isSaving = state.isBusy,
            error = state.error,
            onInputChanged = viewModel::clearError,
            onSave = viewModel::changePassword,
            onDismiss = viewModel::closeDialog
        )

        AccountDialog.LOGOUT -> LogoutDialog(
            onLogout = viewModel::logout,
            onDismiss = viewModel::closeDialog
        )

        AccountDialog.DELETE_ACCOUNT -> DeleteAccountDialog(
            isDeleting = state.isBusy,
            error = state.error,
            onInputChanged = viewModel::clearError,
            onDelete = viewModel::deleteAccount,
            onDismiss = viewModel::closeDialog
        )

        null -> Unit
    }
}


/** Phần vẽ của thẻ Tài khoản: không gọi mạng nên xem được bằng @Preview. */
@Composable
internal fun AccountCard(
    fullName: String,
    email: String,
    message: String?,
    onOpenDialog: (AccountDialog) -> Unit
) {
    SectionCard(title = "Tài khoản") {

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = fullName.trim().firstOrNull()?.uppercase() ?: "?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = fullName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = email,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (message != null) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SecondaryButton(
                text = "Sửa thông tin",
                onClick = { onOpenDialog(AccountDialog.EDIT_PROFILE) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )

            SecondaryButton(
                text = "Đổi mật khẩu",
                onClick = { onOpenDialog(AccountDialog.CHANGE_PASSWORD) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }

        SecondaryButton(
            text = "Đăng xuất",
            onClick = { onOpenDialog(AccountDialog.LOGOUT) },
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.fillMaxWidth()
        )

        // Google Play bắt buộc: app có tạo tài khoản thì phải cho xoá tài khoản trong app
        TextButton(
            onClick = { onOpenDialog(AccountDialog.DELETE_ACCOUNT) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text("Xoá tài khoản", color = MaterialTheme.colorScheme.error)
        }
    }
}


@Composable
private fun LogoutDialog(
    onLogout: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Đăng xuất?") },
        text = { Text("Bạn cần đăng nhập lại để bắt đầu hành trình mới.") },
        confirmButton = {
            TextButton(onClick = onLogout) {
                Text("Đăng xuất", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Huỷ")
            }
        }
    )
}


@Composable
private fun EditProfileDialog(
    initialFullName: String,
    isSaving: Boolean,
    error: String?,
    onInputChanged: () -> Unit,
    onSave: (fullName: String) -> Unit,
    onDismiss: () -> Unit
) {
    var fullName by remember { mutableStateOf(initialFullName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sửa thông tin") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it; onInputChanged() },
                    label = { Text("Họ và tên") },
                    singleLine = true,
                    enabled = !isSaving,
                    modifier = Modifier.fillMaxWidth()
                )

                ErrorText(error)
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(fullName) }, enabled = !isSaving) {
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
    isSaving: Boolean,
    error: String?,
    onInputChanged: () -> Unit,
    onSave: (currentPassword: String, newPassword: String, confirmPassword: String) -> Unit,
    onDismiss: () -> Unit
) {
    val focusManager = LocalFocusManager.current

    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }

    fun save() {
        onSave(currentPassword, newPassword, confirmPassword)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Đổi mật khẩu") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                PasswordField(
                    value = currentPassword,
                    onValueChange = { currentPassword = it; onInputChanged() },
                    label = "Mật khẩu hiện tại",
                    enabled = !isSaving,
                    imeAction = ImeAction.Next,
                    onImeAction = { focusManager.moveFocus(FocusDirection.Down) }
                )

                PasswordField(
                    value = newPassword,
                    onValueChange = { newPassword = it; onInputChanged() },
                    label = "Mật khẩu mới",
                    enabled = !isSaving,
                    imeAction = ImeAction.Next,
                    onImeAction = { focusManager.moveFocus(FocusDirection.Down) }
                )

                PasswordField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it; onInputChanged() },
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
    isDeleting: Boolean,
    error: String?,
    onInputChanged: () -> Unit,
    onDelete: (password: String) -> Unit,
    onDismiss: () -> Unit
) {
    var password by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Xoá tài khoản?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    text = "Tài khoản, toàn bộ hành trình và cảnh báo đã lưu trên máy chủ " +
                        "sẽ bị xoá vĩnh viễn và không khôi phục được.",
                    style = MaterialTheme.typography.bodyMedium
                )

                PasswordField(
                    value = password,
                    onValueChange = { password = it; onInputChanged() },
                    label = "Mật khẩu",
                    enabled = !isDeleting,
                    imeAction = ImeAction.Done,
                    onImeAction = { onDelete(password) }
                )

                ErrorText(error)
            }
        },
        confirmButton = {
            TextButton(onClick = { onDelete(password) }, enabled = !isDeleting) {
                Text(
                    text = if (isDeleting) "Đang xoá..." else "Xoá vĩnh viễn",
                    color = MaterialTheme.colorScheme.error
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

// ----- Xem trước trong Android Studio (bấm Split) -----

@PartPreviews
@Composable
private fun AccountCardPreview() = PreviewPart {
    AccountCard(
        fullName = PreviewData.fullName,
        email = PreviewData.email,
        message = null,
        onOpenDialog = {}
    )
}

@PortraitPreviews
@Composable
private fun EditProfileDialogPreview() = PreviewApp {
    EditProfileDialog(
        initialFullName = PreviewData.fullName,
        isSaving = false,
        error = null,
        onInputChanged = {},
        onSave = {},
        onDismiss = {}
    )
}

@PortraitPreviews
@Composable
private fun ChangePasswordDialogPreview() = PreviewApp {
    ChangePasswordDialog(
        isSaving = false,
        error = null,
        onInputChanged = {},
        onSave = { _, _, _ -> },
        onDismiss = {}
    )
}

@PortraitPreviews
@Composable
private fun DeleteAccountDialogPreview() = PreviewApp {
    DeleteAccountDialog(
        isDeleting = false,
        error = null,
        onInputChanged = {},
        onDelete = {},
        onDismiss = {}
    )
}
