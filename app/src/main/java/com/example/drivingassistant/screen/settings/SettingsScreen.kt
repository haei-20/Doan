package com.example.drivingassistant.screen.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.drivingassistant.model.WarningSeverity
import com.example.drivingassistant.service.WarningNotifier
import com.example.drivingassistant.ui.components.ScreenHeader
import com.example.drivingassistant.ui.components.SectionCard
import com.example.drivingassistant.ui.theme.StatusAttention
import com.example.drivingassistant.ui.theme.StatusDanger

@Composable
fun SettingsScreen(
    isDarkMode: Boolean,
    onDarkModeChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {

    val context = LocalContext.current

    val warningNotifier = remember {
        WarningNotifier(
            context.applicationContext
        )
    }

    var testStatus by remember {
        mutableStateOf(
            "Bấm để nghe thử giọng đọc và rung"
        )
    }

    DisposableEffect(warningNotifier) {

        onDispose {
            warningNotifier.release()
        }
    }

    fun testWarning(
        key: String,
        message: String,
        severity: WarningSeverity,
        playedText: String
    ) {
        val played =
            warningNotifier.notifyWarning(
                warningKey = key,
                message = message,
                severity = severity
            )

        testStatus =
            if (played) {
                playedText
            } else {
                "Đang cooldown, chờ vài giây rồi thử lại"
            }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {

        ScreenHeader(
            title = "Cài đặt",
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 640.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {

                SectionCard(
                    title = "Giao diện"
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {

                            Text(
                                text = "Chế độ tối",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )

                            Text(
                                text = if (isDarkMode) {
                                    "Đỡ chói mắt khi lái xe ban đêm."
                                } else {
                                    "Dễ nhìn khi lái xe ban ngày."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Switch(
                            checked = isDarkMode,
                            onCheckedChange = onDarkModeChange
                        )
                    }
                }

                SectionCard(
                    title = "Kiểm tra cảnh báo"
                ) {
                    Text(
                        text = testStatus,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TestWarningButton(
                            text = "Chú ý",
                            color = StatusAttention,
                            onClick = {
                                testWarning(
                                    key = "test_attention",
                                    message = "Đây là cảnh báo thử nghiệm mức chú ý",
                                    severity = WarningSeverity.ATTENTION,
                                    playedText = "Đã phát cảnh báo chú ý"
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )

                        TestWarningButton(
                            text = "Nguy hiểm",
                            color = StatusDanger,
                            onClick = {
                                testWarning(
                                    key = "test_danger",
                                    message = "Đây là cảnh báo thử nghiệm mức nguy hiểm",
                                    severity = WarningSeverity.DANGER,
                                    playedText = "Đã phát cảnh báo nguy hiểm (kèm rung)"
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}


@Composable
private fun TestWarningButton(
    text: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = color
        ),
        modifier = modifier.heightIn(min = 56.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.Warning,
            contentDescription = null
        )

        Text(
            text = "  $text",
            fontWeight = FontWeight.SemiBold
        )
    }
}
