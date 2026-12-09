package com.example.drivingassistant.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.drivingassistant.ui.components.SectionCard

/**
 * Thẻ "Điện thoại này" trong Cài đặt: tên máy hiện kèm tên xe trong Lịch sử khi xem
 * trên máy khác cùng tài khoản (xe lưu riêng theo từng máy). Mặc định là tên hệ thống.
 *
 * nameDraft: tên đang gõ trong hộp thoại đổi tên; null = hộp thoại đóng.
 */
@Composable
internal fun DeviceSection(
    deviceName: String,
    defaultDeviceName: String,
    nameDraft: String?,
    onEdit: () -> Unit,
    onNameChange: (String) -> Unit,
    onUseDefaultName: () -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    SectionCard(
        title = "Điện thoại này",
        contentPadding = 8.dp
    ) {
        NavigationRow(
            title = deviceName,
            description = "Xe tạo trên máy này sẽ hiện kèm tên máy trong Lịch sử khi bạn " +
                    "đăng nhập trên điện thoại khác. Chạm để đổi tên.",
            onClick = onEdit
        )
    }

    if (nameDraft != null) {
        DeviceNameDialog(
            name = nameDraft,
            defaultDeviceName = defaultDeviceName,
            onNameChange = onNameChange,
            onUseDefaultName = onUseDefaultName,
            onSave = onSave,
            onDismiss = onDismiss
        )
    }
}


/** [onSave]: lưu tên (để trống = quay về tên mặc định) rồi đóng hộp thoại. */
@Composable
private fun DeviceNameDialog(
    name: String,
    defaultDeviceName: String,
    onNameChange: (String) -> Unit,
    onUseDefaultName: () -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tên điện thoại") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = onNameChange,
                    label = { Text("Tên máy") },
                    placeholder = { Text(defaultDeviceName) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Tên mặc định: $defaultDeviceName. " +
                            "Chỉ áp dụng cho hành trình bắt đầu sau khi đổi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                TextButton(
                    onClick = onUseDefaultName
                ) {
                    Text("Dùng tên mặc định")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onSave) {
                Text("Lưu")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Huỷ")
            }
        }
    )
}
