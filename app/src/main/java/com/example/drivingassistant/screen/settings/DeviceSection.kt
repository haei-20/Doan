package com.example.drivingassistant.screen.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.drivingassistant.data.local.AppSettings
import com.example.drivingassistant.ui.components.SectionCard

/**
 * Thẻ "Điện thoại này" trong Cài đặt: tên máy hiện kèm tên xe trong Lịch sử khi xem
 * trên máy khác cùng tài khoản (xe lưu riêng theo từng máy). Mặc định là tên hệ thống.
 */
@Composable
internal fun DeviceSection() {
    var showEdit by remember { mutableStateOf(false) }

    SectionCard(
        title = "Điện thoại này",
        contentPadding = 8.dp
    ) {
        NavigationRow(
            title = AppSettings.deviceName,
            description = "Xe tạo trên máy này sẽ hiện kèm tên máy trong Lịch sử khi bạn " +
                    "đăng nhập trên điện thoại khác. Chạm để đổi tên.",
            onClick = { showEdit = true }
        )
    }

    if (showEdit) {
        DeviceNameDialog(
            onDismiss = { showEdit = false }
        )
    }
}


@Composable
private fun DeviceNameDialog(
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(AppSettings.deviceName) }

    fun save() {
        // Để trống = quay về tên mặc định
        AppSettings.updateDeviceName(name)
        onDismiss()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tên điện thoại") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(AppSettings.MAX_DEVICE_NAME_LENGTH) },
                    label = { Text("Tên máy") },
                    placeholder = { Text(AppSettings.defaultDeviceName) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Tên mặc định: ${AppSettings.defaultDeviceName}. " +
                            "Chỉ áp dụng cho hành trình bắt đầu sau khi đổi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                TextButton(
                    onClick = { name = AppSettings.defaultDeviceName }
                ) {
                    Text("Dùng tên mặc định")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = ::save) {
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
