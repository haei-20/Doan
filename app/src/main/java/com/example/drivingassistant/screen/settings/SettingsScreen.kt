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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.drivingassistant.data.local.AppSettings
import com.example.drivingassistant.data.local.ThemeMode
import com.example.drivingassistant.ui.components.ScreenHeader
import com.example.drivingassistant.ui.components.SectionCard
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenCalibration: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val versionName = remember {
        try {
            context.packageManager
                .getPackageInfo(context.packageName, 0)
                .versionName
        } catch (e: Exception) {
            null
        } ?: "1.0"
    }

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

                AccountSection()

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
                                selected = AppSettings.themeMode == mode,
                                onSelect = { AppSettings.updateThemeMode(mode) }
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
                            description = "Đọc tên biển báo khi nhận ra.",
                            checked = AppSettings.voiceAlerts,
                            onCheckedChange = AppSettings::updateVoiceAlerts
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )

                        SwitchRow(
                            title = "Hiện khung nhận diện",
                            description = "Vẽ khung quanh biển báo và đèn tín hiệu trên camera.",
                            checked = AppSettings.showDetections,
                            onCheckedChange = AppSettings::updateShowDetections
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )

                        val deviceFocal = AppSettings.deviceFocalPx
                        val calibratedFocal = AppSettings.calibratedFocalPx

                        // Cùng thứ tự ưu tiên với DistanceEstimator.focal: máy báo → hiệu chỉnh → ước lượng
                        val focalDescription =
                            when {
                                deviceFocal != null ->
                                    "Tiêu cự lấy từ máy: f = ${deviceFocal.roundToInt()} px"

                                calibratedFocal != null ->
                                    "Tiêu cự hiệu chỉnh: f = ${calibratedFocal.roundToInt()} px"

                                else ->
                                    "Chưa đọc được tiêu cự từ máy, đang dùng ước lượng mặc định"
                            }

                        val geometryDescription =
                            if (AppSettings.cameraGeometry != null) {
                                "đã hiệu chỉnh vị trí camera"
                            } else {
                                "chưa hiệu chỉnh vị trí camera"
                            }

                        NavigationRow(
                            title = "Hiệu chỉnh khoảng cách",
                            description = "$focalDescription; $geometryDescription",
                            onClick = onOpenCalibration
                        )
                    }
                }

                SectionCard(
                    title = "Thông tin ứng dụng"
                ) {
                    InfoRow(label = "Phiên bản", value = versionName)

                    Text(
                        text = "Driving Assistant hỗ trợ người lái nhận diện biển báo giao thông Việt Nam " +
                                "và đèn tín hiệu qua camera điện thoại, đọc tên biển báo " +
                                "và lưu lại lịch sử hành trình.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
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


@Composable
private fun InfoRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )

        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
