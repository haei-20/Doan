package com.example.drivingassistant.ui.home

import com.example.drivingassistant.ui.theme.goodText
import com.example.drivingassistant.ui.theme.attentionText
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.filled.Info
import com.example.drivingassistant.ui.theme.dangerText
import com.example.drivingassistant.ui.theme.CardShape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.drivingassistant.data.local.VehicleProfile
import com.example.drivingassistant.ui.components.SectionTitle
import com.example.drivingassistant.ui.theme.BrandBlue


/**
 * Mục "Xe của tôi" ở Trang chủ: chọn xe sẽ lái, thêm/sửa/xoá xe.
 * Thông số mỗi xe (khoảng cách camera → mũi xe) nhập 1 lần ở đây; màn lái xe tự dùng
 * thông số của xe đang chọn, không hỏi lại. Khi Cài đặt chọn cách tính khoảng cách bằng
 * đường chân trời, mỗi thẻ xe hiện thêm trạng thái hiệu chỉnh và lối vào màn Hiệu chỉnh.
 */
@Composable
internal fun VehicleSection(
    onCalibrate: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: VehicleViewModel = viewModel(factory = VehicleViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    VehicleSectionContent(
        uiState = uiState,
        onSelect = viewModel::selectVehicle,
        onAdd = viewModel::openNewVehicle,
        onEdit = viewModel::openEditVehicle,
        onCalibrate = { id ->
            viewModel.selectVehicle(id)
            onCalibrate()
        },
        onNameChange = viewModel::onNameChange,
        onBumperTextChange = viewModel::onBumperTextChange,
        onSave = viewModel::save,
        onDismissEditor = viewModel::closeEditor,
        onRequestDelete = viewModel::requestDelete,
        onConfirmDelete = viewModel::confirmDelete,
        onCancelDelete = viewModel::cancelDelete,
        modifier = modifier
    )
}


@Composable
private fun VehicleSectionContent(
    uiState: VehicleUiState,
    onSelect: (String) -> Unit,
    onAdd: () -> Unit,
    onEdit: (String) -> Unit,
    onCalibrate: (String) -> Unit,
    onNameChange: (String) -> Unit,
    onBumperTextChange: (String) -> Unit,
    onSave: () -> Unit,
    onDismissEditor: () -> Unit,
    onRequestDelete: () -> Unit,
    onConfirmDelete: () -> Unit,
    onCancelDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val vehicles = uiState.vehicles
    val activeId = uiState.activeVehicleId

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionTitle(
                text = "Xe của tôi",
                modifier = Modifier.weight(1f)
            )

            TextButton(onClick = onAdd) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Text("Thêm xe", modifier = Modifier.padding(start = 4.dp))
            }
        }

        if (vehicles.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CardShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Chưa có xe nào. Thêm xe và nhập khoảng cách từ camera tới mũi xe " +
                            "để cảnh báo va chạm tính đúng tới mũi xe.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedButton(
                    onClick = onAdd,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text("Thêm xe đầu tiên")
                }
            }
        } else {
            vehicles.forEach { vehicle ->
                VehicleCard(
                    vehicle = vehicle,
                    selected = vehicle.id == activeId,
                    showCalibration = uiState.showCalibration,
                    onSelect = { onSelect(vehicle.id) },
                    onEdit = { onEdit(vehicle.id) },
                    onCalibrate = { onCalibrate(vehicle.id) }
                )
            }
        }
    }

    val editor = uiState.editor

    if (editor != null) {
        VehicleDialog(
            editor = editor,
            onNameChange = onNameChange,
            onBumperTextChange = onBumperTextChange,
            onSave = onSave,
            onDismiss = onDismissEditor,
            onRequestDelete = onRequestDelete,
            onConfirmDelete = onConfirmDelete,
            onCancelDelete = onCancelDelete
        )
    }
}


@Composable
private fun VehicleCard(
    vehicle: VehicleProfile,
    selected: Boolean,
    showCalibration: Boolean,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onCalibrate: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(MaterialTheme.colorScheme.surface)
            .border(
                width = 2.dp,
                color = if (selected) BrandBlue else Color.Transparent,
                shape = CardShape
            )
            .clickable(onClick = onSelect)
            .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = if (selected) "Đang chọn" else null,
            tint = if (selected) BrandBlue else MaterialTheme.colorScheme.outlineVariant,
            modifier = Modifier.size(24.dp)
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = vehicle.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = vehicleSummary(vehicle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Trạng thái hiệu chỉnh chỉ có nghĩa với cách tính bằng đường chân trời
            if (showCalibration) {
                CalibrationStatus(vehicle = vehicle, onCalibrate = onCalibrate)
            }
        }

        IconButton(onClick = onEdit) {
            Icon(
                imageVector = Icons.Filled.Edit,
                contentDescription = "Sửa ${vehicle.name}"
            )
        }
    }
}


@Composable
private fun CalibrationStatus(
    vehicle: VehicleProfile,
    onCalibrate: () -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector =
                    if (vehicle.isCalibrated) Icons.Filled.CheckCircle else Icons.Filled.Info,
                contentDescription = null,
                tint = if (vehicle.isCalibrated) goodText() else attentionText(),
                modifier = Modifier.size(16.dp)
            )

            Text(
                text =
                    if (vehicle.isCalibrated) {
                        "Đã hiệu chỉnh camera"
                    } else {
                        "Chưa hiệu chỉnh, đang dùng chiều cao trung bình"
                    },
                style = MaterialTheme.typography.bodySmall,
                color = if (vehicle.isCalibrated) goodText() else attentionText()
            )
        }

        // Hiệu chỉnh cần camera và 1 xe đỗ phía trước, nên làm ở màn riêng.
        // Nút riêng cao 48dp để không bấm nhầm vào thẻ xe
        TextButton(
            onClick = onCalibrate,
            contentPadding = PaddingValues(horizontal = 0.dp),
            modifier = Modifier.heightIn(min = 48.dp)
        ) {
            Text(
                text = if (vehicle.isCalibrated) "Hiệu chỉnh lại" else "Hiệu chỉnh",
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}


/**
 * Thêm xe (editor.vehicle = null) hoặc sửa xe. Bấm Lưu là lưu và chọn luôn xe đó.
 */
@Composable
private fun VehicleDialog(
    editor: VehicleEditorState,
    onNameChange: (String) -> Unit,
    onBumperTextChange: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
    onRequestDelete: () -> Unit,
    onConfirmDelete: () -> Unit,
    onCancelDelete: () -> Unit
) {
    val vehicle = editor.vehicle

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (vehicle == null) "Thêm xe" else "Sửa xe") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = editor.name,
                    onValueChange = onNameChange,
                    label = { Text("Tên xe") },
                    placeholder = { Text("VD: Vios trắng, xe công ty") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = editor.bumperText,
                    onValueChange = onBumperTextChange,
                    label = { Text("Camera → mũi xe (m)") },
                    supportingText = {
                        Text("Đo ngang từ điện thoại tới mũi xe")
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                editor.error?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = dangerText()
                    )
                }

                if (vehicle != null) {
                    TextButton(
                        onClick = onRequestDelete,
                        modifier = Modifier.align(Alignment.Start)
                    ) {
                        Text("Xoá xe này", color = dangerText())
                    }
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

    if (editor.confirmDelete && vehicle != null) {
        AlertDialog(
            onDismissRequest = onCancelDelete,
            title = { Text("Xoá \"${vehicle.name}\"?") },
            text = { Text("Thông số và hiệu chỉnh camera của xe này sẽ bị xoá.") },
            confirmButton = {
                TextButton(
                    onClick = onConfirmDelete
                ) {
                    Text("Xoá", color = dangerText())
                }
            },
            dismissButton = {
                TextButton(onClick = onCancelDelete) {
                    Text("Huỷ")
                }
            }
        )
    }
}


private fun vehicleSummary(vehicle: VehicleProfile): String =
    "Camera → mũi xe ${metersText(vehicle.bumperOffsetMeters)} m"
