package com.example.drivingassistant.screen.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.drivingassistant.data.local.CalibrationStatus
import com.example.drivingassistant.data.local.VehicleProfile
import com.example.drivingassistant.preview.PartPreviews
import com.example.drivingassistant.preview.PortraitPreviews
import com.example.drivingassistant.preview.PreviewApp
import com.example.drivingassistant.preview.PreviewData
import com.example.drivingassistant.preview.PreviewPart
import com.example.drivingassistant.ui.components.CardShape
import com.example.drivingassistant.ui.components.SecondaryButton
import com.example.drivingassistant.ui.components.SectionTitle
import com.example.drivingassistant.ui.components.StatusLine
import com.example.drivingassistant.ui.formatMeters
import com.example.drivingassistant.ui.theme.attention
import com.example.drivingassistant.ui.theme.good

/**
 * Mục "Xe của tôi" ở Trang chủ: chọn xe sẽ lái, thêm/sửa/xoá xe.
 * Thông số mỗi xe (khoảng cách camera → mũi xe) nhập 1 lần ở đây;
 * màn lái xe tự dùng thông số của xe đang chọn, không hỏi lại.
 * Chọn tính khoảng cách theo từng vật thì có thêm chiều cao camera, xe mẫu và hiệu chỉnh.
 */
@Composable
internal fun VehicleSection(
    onCalibrate: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: VehicleViewModel = viewModel { VehicleViewModel() }
) {
    VehicleContent(
        vehicles = viewModel.vehicles,
        activeId = viewModel.activeVehicleId,
        needsCalibration = viewModel.needsCalibration,
        onSelect = viewModel::select,
        onSave = viewModel::save,
        onDelete = viewModel::delete,
        onCalibrate = onCalibrate,
        modifier = modifier
    )
}


/**
 * onSave: id = null là thêm xe; trả về câu báo lỗi, hoặc null khi đã lưu.
 * onCalibrate: mở màn Hiệu chỉnh cho xe đang chọn.
 */
@Composable
internal fun VehicleContent(
    vehicles: List<VehicleProfile>,
    activeId: String?,
    needsCalibration: Boolean,
    onSelect: (id: String) -> Unit,
    onSave: (id: String?, form: VehicleForm) -> String?,
    onDelete: (id: String) -> Unit,
    onCalibrate: () -> Unit,
    modifier: Modifier = Modifier
) {
    // null: đóng; NEW_VEHICLE: thêm xe; id: sửa xe đó
    var editingId by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionTitle(
                text = "Xe của tôi",
                modifier = Modifier.weight(1f)
            )

            TextButton(onClick = { editingId = NEW_VEHICLE }) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp)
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
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Chưa có xe nào. Thêm xe và nhập khoảng cách từ camera tới mũi xe " +
                            "để cảnh báo va chạm tính đúng tới mũi xe.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                SecondaryButton(
                    text = "Thêm xe đầu tiên",
                    onClick = { editingId = NEW_VEHICLE },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            vehicles.forEach { vehicle ->
                VehicleCard(
                    vehicle = vehicle,
                    selected = vehicle.id == activeId,
                    showCalibration = needsCalibration,
                    onSelect = { onSelect(vehicle.id) },
                    onEdit = { editingId = vehicle.id },
                    onCalibrate = {
                        onSelect(vehicle.id)
                        onCalibrate()
                    }
                )
            }
        }
    }

    val editing = editingId

    if (editing != null) {
        VehicleDialog(
            vehicle = vehicles.firstOrNull { it.id == editing },
            needsCalibration = needsCalibration,
            onSave = onSave,
            onDelete = onDelete,
            // Lưu xong thì xe đó đã được chọn, màn Hiệu chỉnh dùng xe đang chọn
            onCalibrate = onCalibrate,
            onDismiss = { editingId = null }
        )
    }
}

private const val NEW_VEHICLE = "__new__"

// Dưới mức này là điện thoại nằm ngang (window size class: compact height)
private const val SHORT_SCREEN_DP = 480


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
                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = CardShape
            )
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        RadioButton(selected = selected, onClick = null)

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = vehicle.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = vehicleSummary(vehicle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (showCalibration) {
                CalibrationRow(status = vehicle.calibration, onCalibrate = onCalibrate)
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
private fun CalibrationRow(
    status: CalibrationStatus,
    onCalibrate: () -> Unit
) {
    val calibrated = status == CalibrationStatus.CALIBRATED

    Row(
        verticalAlignment = Alignment.CenterVertically
    ) {
        StatusLine(
            text = when (status) {
                CalibrationStatus.MISSING_CAMERA_HEIGHT -> "Chưa nhập chiều cao camera"
                CalibrationStatus.NOT_CALIBRATED -> "Chưa hiệu chỉnh camera"
                CalibrationStatus.CALIBRATED -> "Đã hiệu chỉnh camera"
            },
            icon = if (calibrated) Icons.Filled.CheckCircle else Icons.Filled.Warning,
            color = MaterialTheme.colorScheme.run { if (calibrated) good else attention },
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f, fill = false)
        )

        if (status == CalibrationStatus.NOT_CALIBRATED) {
            TextButton(onClick = onCalibrate) {
                Text("Hiệu chỉnh")
            }
        }
    }
}


/**
 * Thêm xe (vehicle = null) hoặc sửa xe. Bấm Lưu là lưu và chọn luôn xe đó.
 * needsCalibration = false: ẩn hai ô chiều cao nhưng vẫn giữ giá trị đã nhập trước đó.
 */
@Composable
private fun VehicleDialog(
    vehicle: VehicleProfile?,
    needsCalibration: Boolean,
    onSave: (id: String?, form: VehicleForm) -> String?,
    onDelete: (id: String) -> Unit,
    onCalibrate: () -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(vehicle?.name ?: "") }

    var bumperText by remember {
        mutableStateOf(
            formatMeters(vehicle?.bumperOffsetMeters ?: VehicleProfile.DEFAULT_BUMPER_OFFSET_M)
        )
    }

    var cameraHeightText by remember {
        mutableStateOf(vehicle?.cameraHeightMeters?.let(::formatMeters) ?: "")
    }

    var referenceHeightText by remember {
        mutableStateOf(vehicle?.referenceHeightMeters?.let(::formatMeters) ?: "")
    }

    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    val shortScreen = LocalConfiguration.current.screenHeightDp < SHORT_SCREEN_DP

    /** false: dữ liệu nhập chưa hợp lệ, hộp thoại vẫn mở. */
    fun save(): Boolean {
        error = onSave(
            vehicle?.id,
            VehicleForm(name, bumperText, cameraHeightText, referenceHeightText)
        )

        if (error == null) {
            onDismiss()
        }

        return error == null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        // Co lại phía trên bàn phím, nếu không bàn phím che mất nút Lưu. Điện thoại nằm ngang
        // thì không co: phần còn lại quá thấp, co nữa là mất luôn ô đang nhập
        modifier = if (shortScreen) Modifier else Modifier.imePadding(),
        properties = DialogProperties(decorFitsSystemWindows = shortScreen),
        title = { Text(if (vehicle == null) "Thêm xe" else "Sửa xe") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("Tên xe") },
                    placeholder = { Text("VD: Vios trắng, xe công ty") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth()
                )

                MetersField(
                    value = bumperText,
                    onValueChange = { bumperText = it; error = null },
                    label = "Camera → mũi xe (m)",
                    hint = "Đo ngang từ điện thoại tới mũi xe",
                    imeAction = if (needsCalibration) ImeAction.Next else ImeAction.Done
                )

                if (needsCalibration) {
                    MetersField(
                        value = cameraHeightText,
                        onValueChange = { cameraHeightText = it; error = null },
                        label = "Chiều cao camera (m)",
                        hint = "Đo từ mặt đường lên tới điện thoại đặt trên giá",
                        imeAction = ImeAction.Next
                    )

                    MetersField(
                        value = referenceHeightText,
                        onValueChange = { referenceHeightText = it; error = null },
                        label = "Chiều cao xe mẫu (m)",
                        hint = "Ô tô đỗ phía trước lúc hiệu chỉnh, đo từ mặt đường tới nóc. " +
                                "Để trống thì dùng chiều cao trung bình, kém chính xác hơn",
                        imeAction = ImeAction.Done
                    )

                    CalibrateButton(
                        vehicle = vehicle,
                        cameraHeightText = cameraHeightText,
                        referenceHeightText = referenceHeightText,
                        onClick = {
                            if (save()) {
                                onCalibrate()
                            }
                        }
                    )
                }

                error?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                if (vehicle != null) {
                    TextButton(
                        onClick = { confirmDelete = true },
                        modifier = Modifier.align(Alignment.Start)
                    ) {
                        Text("Xoá xe này", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { save() }) {
                Text("Lưu")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Huỷ")
            }
        }
    )

    if (confirmDelete && vehicle != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Xoá \"${vehicle.name}\"?") },
            text = { Text("Thông số của xe này sẽ bị xoá.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete(vehicle.id)
                        confirmDelete = false
                        onDismiss()
                    }
                ) {
                    Text("Xoá", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("Huỷ")
                }
            }
        )
    }
}


@Composable
private fun MetersField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    hint: String,
    imeAction: ImeAction
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        supportingText = { Text(hint) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Decimal,
            imeAction = imeAction
        ),
        modifier = Modifier.fillMaxWidth()
    )
}


/** Lưu xe rồi mở màn Hiệu chỉnh; cần có chiều cao camera để tính đường chân trời. */
@Composable
private fun CalibrateButton(
    vehicle: VehicleProfile?,
    cameraHeightText: String,
    referenceHeightText: String,
    onClick: () -> Unit
) {
    val needsRecalibration =
        vehicle?.needsRecalibration(
            VehicleProfile.parseOptionalMeters(cameraHeightText),
            VehicleProfile.parseOptionalMeters(referenceHeightText)
        ) == true

    val hasCameraHeight = cameraHeightText.isNotBlank()

    SecondaryButton(
        text = "Lưu và hiệu chỉnh camera",
        onClick = onClick,
        enabled = hasCameraHeight,
        modifier = Modifier.fillMaxWidth()
    )

    if (needsRecalibration) {
        StatusLine(
            text = "Đổi chiều cao thì phải hiệu chỉnh lại camera cho xe này.",
            icon = Icons.Filled.Warning,
            color = MaterialTheme.colorScheme.attention,
            style = MaterialTheme.typography.bodySmall
        )
    } else if (!hasCameraHeight) {
        Text(
            text = "Nhập chiều cao camera để hiệu chỉnh.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}


private fun vehicleSummary(vehicle: VehicleProfile): String =
    "Camera → mũi xe ${formatMeters(vehicle.bumperOffsetMeters)} m"

// ----- Xem trước trong Android Studio (bấm Split) -----

@PartPreviews
@Composable
private fun VehicleSectionPreview() = PreviewPart {
    VehicleSectionPreviewContent(needsCalibration = false)
}

/** Khi chọn tính khoảng cách theo từng vật. */
@PartPreviews
@Composable
private fun VehicleCalibrationPreview() = PreviewPart {
    VehicleSectionPreviewContent(needsCalibration = true)
}

@Composable
private fun VehicleSectionPreviewContent(needsCalibration: Boolean) {
    VehicleContent(
        vehicles = PreviewData.vehicles,
        activeId = PreviewData.vehicles.first().id,
        needsCalibration = needsCalibration,
        onSelect = {},
        onSave = { _, _ -> null },
        onDelete = {},
        onCalibrate = {}
    )
}

@PortraitPreviews
@Composable
private fun VehicleDialogPreview() = PreviewApp {
    VehicleDialogPreviewContent(needsCalibration = false)
}

/** Khi chọn tính khoảng cách theo từng vật. */
@PortraitPreviews
@Composable
private fun VehicleDialogCalibrationPreview() = PreviewApp {
    VehicleDialogPreviewContent(needsCalibration = true)
}

@Composable
private fun VehicleDialogPreviewContent(needsCalibration: Boolean) {
    VehicleDialog(
        vehicle = PreviewData.vehicles.first(),
        needsCalibration = needsCalibration,
        onSave = { _, _ -> null },
        onDelete = {},
        onCalibrate = {},
        onDismiss = {}
    )
}
