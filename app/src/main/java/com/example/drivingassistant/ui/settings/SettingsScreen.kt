package com.example.drivingassistant.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.drivingassistant.data.local.DistanceMethod
import com.example.drivingassistant.data.local.ThemeMode
import com.example.drivingassistant.data.local.VehicleProfile
import com.example.drivingassistant.ui.components.ScreenHeader
import com.example.drivingassistant.ui.components.SectionCard
import com.example.drivingassistant.ui.theme.StatusAttention
import com.example.drivingassistant.ui.theme.StatusGood

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenGuide: () -> Unit,
    onOpenCalibration: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
    accountViewModel: AccountViewModel = viewModel(factory = AccountViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val deviceNameDraft by viewModel.deviceNameDraft.collectAsStateWithLifecycle()

    SettingsContent(
        uiState = uiState,
        deviceNameDraft = deviceNameDraft,
        accountSection = { AccountSection(viewModel = accountViewModel) },
        onBack = onBack,
        onOpenGuide = onOpenGuide,
        onOpenCalibration = onOpenCalibration,
        onThemeModeChange = viewModel::updateThemeMode,
        onVoiceAlertsChange = viewModel::updateVoiceAlerts,
        onShowDetectionsChange = viewModel::updateShowDetections,
        onDistanceMethodChange = viewModel::updateDistanceMethod,
        onEditDeviceName = viewModel::openDeviceNameDialog,
        onDeviceNameChange = viewModel::onDeviceNameChange,
        onUseDefaultDeviceName = viewModel::useDefaultDeviceName,
        onSaveDeviceName = viewModel::saveDeviceName,
        onDismissDeviceName = viewModel::dismissDeviceNameDialog,
        modifier = modifier
    )
}


/** [accountSection]: thẻ Tài khoản, có ViewModel riêng ([AccountViewModel]). */
@Composable
private fun SettingsContent(
    uiState: SettingsUiState,
    deviceNameDraft: String?,
    accountSection: @Composable () -> Unit,
    onBack: () -> Unit,
    onOpenGuide: () -> Unit,
    onOpenCalibration: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onVoiceAlertsChange: (Boolean) -> Unit,
    onShowDetectionsChange: (Boolean) -> Unit,
    onDistanceMethodChange: (DistanceMethod) -> Unit,
    onEditDeviceName: () -> Unit,
    onDeviceNameChange: (String) -> Unit,
    onUseDefaultDeviceName: () -> Unit,
    onSaveDeviceName: () -> Unit,
    onDismissDeviceName: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxSize()
    ) {

        ScreenHeader(
            title = "Cài đặt",
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 640.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {

                accountSection()

                DeviceSection(
                    deviceName = uiState.deviceName,
                    defaultDeviceName = uiState.defaultDeviceName,
                    nameDraft = deviceNameDraft,
                    onEdit = onEditDeviceName,
                    onNameChange = onDeviceNameChange,
                    onUseDefaultName = onUseDefaultDeviceName,
                    onSave = onSaveDeviceName,
                    onDismiss = onDismissDeviceName
                )

                SectionCard(
                    title = "Giao diện",
                    contentPadding = 8.dp
                ) {
                    Column {
                        listOf(
                            ThemeMode.SYSTEM to "Theo hệ thống",
                            ThemeMode.LIGHT to "Sáng",
                            ThemeMode.DARK to "Tối"
                        ).forEach { (mode, label) ->
                            ThemeOption(
                                label = label,
                                selected = uiState.themeMode == mode,
                                onSelect = { onThemeModeChange(mode) }
                            )
                        }
                    }
                }

                SectionCard(
                    title = "Khi lái xe",
                    contentPadding = 8.dp
                ) {
                    Column {
                        SwitchRow(
                            title = "Đọc cảnh báo bằng giọng nói",
                            description = "Đọc tên biển báo, màu đèn tín hiệu và các cảnh báo va chạm, khoảng cách.",
                            checked = uiState.voiceAlerts,
                            onCheckedChange = onVoiceAlertsChange
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )

                        SwitchRow(
                            title = "Hiện khung nhận diện",
                            description = "Vẽ khung quanh biển báo, đèn tín hiệu và xe phía trước trên camera.",
                            checked = uiState.showDetections,
                            onCheckedChange = onShowDetectionsChange
                        )

                    }
                }

                DistanceMethodSection(
                    method = uiState.distanceMethod,
                    vehicle = uiState.activeVehicle,
                    onMethodChange = onDistanceMethodChange,
                    onOpenCalibration = onOpenCalibration
                )

                SectionCard(
                    title = "Trợ giúp",
                    contentPadding = 8.dp
                ) {
                    NavigationRow(
                        title = "Hướng dẫn sử dụng",
                        description = "Ứng dụng làm gì, cách gắn điện thoại và ý nghĩa các cảnh báo.",
                        onClick = onOpenGuide
                    )
                }
            }
        }
    }
}


/**
 * Chọn cách ước lượng khoảng cách. Cách đường chân trời cần hiệu chỉnh cho xe đang chọn
 * ([vehicle], null = chưa có xe), nên khi chọn cách này hiện luôn trạng thái hiệu chỉnh và
 * nút mở màn Hiệu chỉnh.
 */
@Composable
private fun DistanceMethodSection(
    method: DistanceMethod,
    vehicle: VehicleProfile?,
    onMethodChange: (DistanceMethod) -> Unit,
    onOpenCalibration: () -> Unit
) {
    SectionCard(
        title = "Cách tính khoảng cách",
        contentPadding = 8.dp
    ) {
        Column {
            DescribedOption(
                title = "Chiều cao trung bình theo loại xe",
                description = "Mặc định, không cần hiệu chỉnh. Có thể lệch với xe hoặc người " +
                        "cao, thấp khác mức trung bình.",
                selected = method == DistanceMethod.CLASS_AVERAGE,
                onSelect = { onMethodChange(DistanceMethod.CLASS_AVERAGE) }
            )

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 12.dp),
                color = MaterialTheme.colorScheme.outlineVariant
            )

            DescribedOption(
                title = "Đường chân trời (cần hiệu chỉnh)",
                description = "Đo chiều cao riêng của từng xe phía trước. Cần hiệu chỉnh mỗi " +
                        "xe một lần với một ô tô đỗ phía trước.",
                selected = method == DistanceMethod.HORIZON,
                onSelect = { onMethodChange(DistanceMethod.HORIZON) }
            )

            if (method == DistanceMethod.HORIZON) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when {
                        vehicle == null ->
                            Text(
                                text = "Chưa có xe. Thêm xe ở Trang chủ rồi quay lại hiệu chỉnh.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = StatusAttention
                            )

                        vehicle.isCalibrated -> {
                            Text(
                                text = "✓ Xe \"${vehicle.name}\" đã hiệu chỉnh.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = StatusGood
                            )

                            OutlinedButton(
                                onClick = onOpenCalibration,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Hiệu chỉnh lại")
                            }
                        }

                        else -> {
                            Text(
                                text = "Xe \"${vehicle.name}\" chưa hiệu chỉnh. Khi lái sẽ tạm " +
                                        "dùng chiều cao trung bình cho tới khi hiệu chỉnh xong.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = StatusAttention
                            )

                            Button(
                                onClick = onOpenCalibration,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Hiệu chỉnh ngay")
                            }
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun DescribedOption(
    title: String,
    description: String,
    selected: Boolean,
    onSelect: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .selectable(
                selected = selected,
                onClick = onSelect,
                role = Role.RadioButton
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge
            )

            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        RadioButton(
            selected = selected,
            onClick = null
        )
    }
}


@Composable
private fun ThemeOption(
    label: String,
    selected: Boolean,
    onSelect: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .selectable(
                selected = selected,
                onClick = onSelect,
                role = Role.RadioButton
            )
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )

        RadioButton(
            selected = selected,
            onClick = null
        )
    }
}


@Composable
private fun SwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .toggleable(
                value = checked,
                onValueChange = onCheckedChange,
                role = Role.Switch
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge
            )

            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Switch(
            checked = checked,
            onCheckedChange = null
        )
    }
}


@Composable
internal fun NavigationRow(
    title: String,
    description: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge
            )

            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

