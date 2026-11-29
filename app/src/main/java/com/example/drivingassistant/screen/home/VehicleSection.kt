package com.example.drivingassistant.screen.home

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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.drivingassistant.data.local.AppSettings
import com.example.drivingassistant.data.local.VehicleProfile
import com.example.drivingassistant.ui.components.SectionTitle
import com.example.drivingassistant.ui.theme.BrandBlue
import com.example.drivingassistant.ui.theme.StatusAttention
import com.example.drivingassistant.ui.theme.StatusDanger
import com.example.drivingassistant.ui.theme.StatusGood
import java.util.Locale

private val VietnameseLocale = Locale.forLanguageTag("vi")

private val CardShape = RoundedCornerShape(20.dp)

/**
 * Mục "Xe của tôi" ở Trang chủ: chọn xe sẽ lái, thêm/sửa/xoá xe.
 * Thông số mỗi xe (chiều cao camera, khoảng cách camera → mũi xe) nhập 1 lần ở đây, và
 * hiệu chỉnh camera (đường chân trời, lưu riêng theo xe) cũng mở từ đây; màn lái xe tự dùng
 * thông số của xe đang chọn, không hỏi lại.
 */
@Composable
internal fun VehicleSection(
    onCalibrate: () -> Unit,
    modifier: Modifier = Modifier
) {
    // null: đóng; NEW_VEHICLE: thêm xe; id: sửa xe đó
    var editingId by remember { mutableStateOf<String?>(null) }

    val vehicles = AppSettings.vehicles
    val activeId = AppSettings.activeVehicleId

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

            TextButton(onClick = { editingId = NEW_VEHICLE }) {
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
                    text = "Chưa có xe nào. Thêm xe và nhập chiều cao camera, khoảng cách " +
                            "tới mũi xe để cảnh báo va chạm chính xác hơn.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedButton(
                    onClick = { editingId = NEW_VEHICLE },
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
                    onSelect = { AppSettings.selectVehicle(vehicle.id) },
                    onEdit = { editingId = vehicle.id },
                    onCalibrate = {
                        AppSettings.selectVehicle(vehicle.id)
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
            onDismiss = { editingId = null },
            // Lưu xong xe đó đã được chọn, màn hiệu chỉnh dùng xe đang chọn
            onCalibrate = onCalibrate
        )
    }
}

private const val NEW_VEHICLE = "__new__"


@Composable
private fun VehicleCard(
    vehicle: VehicleProfile,
    selected: Boolean,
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

            CalibrationStatus(vehicle = vehicle, onCalibrate = onCalibrate)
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
    val (text, color) =
        when {
            vehicle.isCalibrated ->
                "✓ Đã hiệu chỉnh camera" to StatusGood

            vehicle.cameraHeightMeters == null ->
                "Chưa nhập chiều cao camera" to StatusAttention

            else ->
                "Chưa hiệu chỉnh camera" to StatusAttention
        }

    Row(
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = color
        )

        // Hiệu chỉnh cần camera và 1 xe đỗ phía trước, nên làm ở màn riêng
        if (!vehicle.isCalibrated && vehicle.cameraHeightMeters != null) {
            Text(
                text = "Hiệu chỉnh",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = BrandBlue,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onCalibrate)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }
    }
}


/**
 * Thêm xe (vehicle = null) hoặc sửa xe. Bấm Lưu là lưu và chọn luôn xe đó.
 */
@Composable
private fun VehicleDialog(
    vehicle: VehicleProfile?,
    onDismiss: () -> Unit,
    onCalibrate: () -> Unit
) {
    var name by remember { mutableStateOf(vehicle?.name ?: "") }

    var cameraHeightText by remember {
        mutableStateOf(vehicle?.cameraHeightMeters?.let(::metersText) ?: "")
    }

    var referenceHeightText by remember {
        mutableStateOf(vehicle?.referenceHeightMeters?.let(::metersText) ?: "")
    }

    var bumperText by remember {
        mutableStateOf(
            metersText(vehicle?.bumperOffsetMeters ?: VehicleProfile.DEFAULT_BUMPER_OFFSET_M)
        )
    }

    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    /** Lưu và chọn xe; trả về false khi dữ liệu nhập chưa hợp lệ. */
    fun save(): Boolean {
        val cameraHeight = VehicleProfile.parseMeters(cameraHeightText)
        val bumper = VehicleProfile.parseMeters(bumperText)
        val referenceHeight = VehicleProfile.parseMeters(referenceHeightText)

        error = VehicleProfile.validate(
            name = name,
            cameraHeightMeters = cameraHeight,
            cameraHeightBlank = cameraHeightText.isBlank(),
            bumperOffsetMeters = bumper,
            referenceHeightMeters = referenceHeight,
            referenceHeightBlank = referenceHeightText.isBlank()
        )

        if (error != null || bumper == null) {
            return false
        }

        if (vehicle == null) {
            AppSettings.addVehicle(name, cameraHeight, bumper, referenceHeight)
        } else {
            AppSettings.updateVehicle(vehicle.id, name, cameraHeight, bumper, referenceHeight)
            AppSettings.selectVehicle(vehicle.id)
        }

        onDismiss()
        return true
    }

    val heightChanged =
        vehicle?.isCalibrated == true &&
                (VehicleProfile.parseMeters(cameraHeightText) != vehicle.cameraHeightMeters ||
                        VehicleProfile.parseMeters(referenceHeightText) !=
                        vehicle.referenceHeightMeters)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (vehicle == null) "Thêm xe" else "Sửa xe") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("Tên xe") },
                    placeholder = { Text("VD: Vios trắng, xe công ty") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = cameraHeightText,
                    onValueChange = { cameraHeightText = it; error = null },
                    label = { Text("Chiều cao camera (m)") },
                    supportingText = {
                        Text("Đo từ mặt đường lên tới điện thoại đặt trên giá")
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = bumperText,
                    onValueChange = { bumperText = it; error = null },
                    label = { Text("Camera → mũi xe (m)") },
                    supportingText = {
                        Text("Đo ngang từ điện thoại tới cản trước của xe")
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                if (heightChanged) {
                    Text(
                        text = "Đổi chiều cao thì cần hiệu chỉnh lại camera cho xe này.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusAttention
                    )
                }

                OutlinedTextField(
                    value = referenceHeightText,
                    onValueChange = { referenceHeightText = it; error = null },
                    label = { Text("Chiều cao xe mẫu (m)") },
                    supportingText = {
                        Text("Chiều cao của ô tô đỗ phía trước lúc hiệu chỉnh, đo từ mặt đường tới nóc; để trống nếu không biết")
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                // Hiệu chỉnh tính đường chân trời từ chiều cao camera nên cần nhập trước
                val canCalibrate = cameraHeightText.isNotBlank()

                OutlinedButton(
                    onClick = {
                        if (save()) {
                            onCalibrate()
                        }
                    },
                    enabled = canCalibrate,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text(
                        if (vehicle?.isCalibrated == true && !heightChanged) {
                            "Lưu và hiệu chỉnh lại camera"
                        } else {
                            "Lưu và hiệu chỉnh camera"
                        }
                    )
                }

                if (!canCalibrate) {
                    Text(
                        text = "Nhập chiều cao camera để hiệu chỉnh.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                error?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = StatusDanger
                    )
                }

                if (vehicle != null) {
                    TextButton(
                        onClick = { confirmDelete = true },
                        modifier = Modifier.align(Alignment.Start)
                    ) {
                        Text("Xoá xe này", color = StatusDanger)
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
            text = { Text("Thông số và hiệu chỉnh camera của xe này sẽ bị xoá.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        AppSettings.deleteVehicle(vehicle.id)
                        confirmDelete = false
                        onDismiss()
                    }
                ) {
                    Text("Xoá", color = StatusDanger)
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


private fun vehicleSummary(vehicle: VehicleProfile): String {
    val camera =
        vehicle.cameraHeightMeters?.let { "Camera cao ${metersText(it)} m" }
            ?: "Chưa nhập chiều cao camera"

    return "$camera · Mũi xe ${metersText(vehicle.bumperOffsetMeters)} m"
}

private fun metersText(value: Double): String =
    String.format(VietnameseLocale, "%.2f", value)
        .trimEnd('0')
        .trimEnd(',', '.')
