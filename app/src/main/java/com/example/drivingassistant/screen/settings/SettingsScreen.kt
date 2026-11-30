package com.example.drivingassistant.screen.settings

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
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.drivingassistant.collision.DistanceMethod
import com.example.drivingassistant.data.local.CalibrationStatus
import com.example.drivingassistant.data.local.ThemeMode
import com.example.drivingassistant.data.local.VehicleProfile
import com.example.drivingassistant.preview.PortraitPreviews
import com.example.drivingassistant.preview.PreviewApp
import com.example.drivingassistant.preview.PreviewData
import com.example.drivingassistant.ui.components.ScreenHeader
import com.example.drivingassistant.ui.components.SectionCard

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenGuide: () -> Unit,
    onOpenCalibration: () -> Unit,
    onOpenHome: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = viewModel { SettingsViewModel() }
) {
    SettingsContent(
        themeMode = viewModel.themeMode,
        voiceAlerts = viewModel.voiceAlerts,
        showDetections = viewModel.showDetections,
        distanceMethod = viewModel.distanceMethod,
        vehicle = viewModel.vehicle,
        onThemeModeChange = viewModel::updateThemeMode,
        onVoiceAlertsChange = viewModel::updateVoiceAlerts,
        onShowDetectionsChange = viewModel::updateShowDetections,
        onDistanceMethodChange = { method ->
            if (viewModel.updateDistanceMethod(method)) {
                onOpenCalibration()
            }
        },
        onBack = onBack,
        onOpenGuide = onOpenGuide,
        onOpenCalibration = onOpenCalibration,
        onOpenHome = onOpenHome,
        modifier = modifier
    ) {
        AccountSection()
    }
}


/** Phần vẽ của Cài đặt: xem được bằng @Preview. account: thẻ Tài khoản. */
@Composable
private fun SettingsContent(
    themeMode: ThemeMode,
    voiceAlerts: Boolean,
    showDetections: Boolean,
    distanceMethod: DistanceMethod,
    vehicle: VehicleProfile?,
    onThemeModeChange: (ThemeMode) -> Unit,
    onVoiceAlertsChange: (Boolean) -> Unit,
    onShowDetectionsChange: (Boolean) -> Unit,
    onDistanceMethodChange: (DistanceMethod) -> Unit,
    onBack: () -> Unit,
    onOpenGuide: () -> Unit,
    onOpenCalibration: () -> Unit,
    onOpenHome: () -> Unit,
    modifier: Modifier = Modifier,
    account: @Composable () -> Unit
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

                account()

                SectionCard(
                    title = "Giao diện",
                    contentPadding = 8.dp
                ) {
                    Column(modifier = Modifier.selectableGroup()) {
                        listOf(
                            ThemeMode.SYSTEM to "Theo hệ thống",
                            ThemeMode.LIGHT to "Sáng",
                            ThemeMode.DARK to "Tối"
                        ).forEach { (mode, label) ->
                            OptionRow(
                                label = label,
                                selected = themeMode == mode,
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
                            checked = voiceAlerts,
                            onCheckedChange = onVoiceAlertsChange
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )

                        SwitchRow(
                            title = "Hiện khung nhận diện",
                            description = "Vẽ khung quanh biển báo, đèn tín hiệu và xe phía trước trên camera.",
                            checked = showDetections,
                            onCheckedChange = onShowDetectionsChange
                        )

                    }
                }

                DistanceMethodCard(
                    method = distanceMethod,
                    vehicle = vehicle,
                    onMethodChange = onDistanceMethodChange,
                    onOpenCalibration = onOpenCalibration,
                    onOpenHome = onOpenHome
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


@Composable
private fun DistanceMethodCard(
    method: DistanceMethod,
    vehicle: VehicleProfile?,
    onMethodChange: (DistanceMethod) -> Unit,
    onOpenCalibration: () -> Unit,
    onOpenHome: () -> Unit
) {
    SectionCard(
        title = "Cách tính khoảng cách",
        contentPadding = 8.dp
    ) {
        Column {
            Column(modifier = Modifier.selectableGroup()) {
                OptionRow(
                    label = "Theo loại vật",
                    description = "Dùng chiều cao trung bình của từng loại xe, người. " +
                            "Không cần hiệu chỉnh.",
                    selected = method == DistanceMethod.CLASS_HEIGHT,
                    onSelect = { onMethodChange(DistanceMethod.CLASS_HEIGHT) }
                )

                OptionRow(
                    label = "Đo từng vật",
                    description = "Đo chiều cao thật của từng xe, người phía trước. Phải hiệu " +
                            "chỉnh cho từng xe bằng một ô tô mẫu, làm lại khi đổi góc gắn " +
                            "điện thoại.",
                    selected = method == DistanceMethod.OBJECT_HEIGHT,
                    onSelect = { onMethodChange(DistanceMethod.OBJECT_HEIGHT) }
                )
            }

            if (method == DistanceMethod.OBJECT_HEIGHT) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )

                when (vehicle?.calibration) {
                    null ->
                        NavigationRow(
                            title = "Chưa có xe",
                            description = "Thêm xe ở Trang chủ để hiệu chỉnh. $STILL_BY_CLASS",
                            onClick = onOpenHome
                        )

                    CalibrationStatus.MISSING_CAMERA_HEIGHT ->
                        NavigationRow(
                            title = "Chưa nhập chiều cao camera",
                            description = "Sửa xe \"${vehicle.name}\" ở Trang chủ để hiệu chỉnh. " +
                                    STILL_BY_CLASS,
                            onClick = onOpenHome
                        )

                    CalibrationStatus.NOT_CALIBRATED ->
                        NavigationRow(
                            title = "Hiệu chỉnh camera",
                            description = "Xe \"${vehicle.name}\" chưa hiệu chỉnh. $STILL_BY_CLASS",
                            onClick = onOpenCalibration
                        )

                    CalibrationStatus.CALIBRATED ->
                        NavigationRow(
                            title = "Hiệu chỉnh lại camera",
                            description = "Xe \"${vehicle.name}\" đã hiệu chỉnh.",
                            onClick = onOpenCalibration
                        )
                }
            }
        }
    }
}

private const val STILL_BY_CLASS = "Tới lúc đó khoảng cách vẫn tính theo loại vật."


@Composable
private fun OptionRow(
    label: String,
    selected: Boolean,
    onSelect: () -> Unit,
    description: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .selectable(
                selected = selected,
                onClick = onSelect,
                role = Role.RadioButton
            )
            .padding(horizontal = 8.dp, vertical = if (description == null) 0.dp else 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge
            )

            if (description != null) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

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
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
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
private fun NavigationRow(
    title: String,
    description: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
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

// ----- Xem trước trong Android Studio (bấm Split) -----

@PortraitPreviews
@Composable
private fun SettingsPreview() = PreviewApp {
    SettingsPreviewContent(DistanceMethod.CLASS_HEIGHT, PreviewData.vehicles.first())
}

@PortraitPreviews
@Composable
private fun DistanceMethodPreview() = PreviewApp {
    DistanceMethodCard(
        method = DistanceMethod.OBJECT_HEIGHT,
        vehicle = PreviewData.vehicles.last(),
        onMethodChange = {},
        onOpenCalibration = {},
        onOpenHome = {}
    )
}

@Composable
private fun SettingsPreviewContent(distanceMethod: DistanceMethod, vehicle: VehicleProfile) {
    // Khối truyền vào phải dùng biến ở đây: khối không dùng biến nào bị Compose gom chung
    // với khối của app thật, R8 không bỏ được khỏi bản release
    val fullName = PreviewData.fullName

    SettingsContent(
        themeMode = ThemeMode.SYSTEM,
        voiceAlerts = true,
        showDetections = true,
        distanceMethod = distanceMethod,
        vehicle = vehicle,
        onThemeModeChange = {},
        onVoiceAlertsChange = {},
        onShowDetectionsChange = {},
        onDistanceMethodChange = {},
        onBack = {},
        onOpenGuide = {},
        onOpenCalibration = {},
        onOpenHome = {}
    ) {
        AccountCard(
            fullName = fullName,
            email = PreviewData.email,
            message = null,
            onOpenDialog = {}
        )
    }
}
