package com.example.drivingassistant.screen.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.drivingassistant.model.WarningSeverity
import com.example.drivingassistant.service.WarningNotifier

@Composable
fun SettingsScreen(
    isDarkMode: Boolean,
    onDarkModeChange: (Boolean) -> Unit,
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
            "Chưa kiểm tra cảnh báo"
        )
    }

    DisposableEffect(warningNotifier) {

        onDispose {
            warningNotifier.release()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement =
            Arrangement.spacedBy(16.dp)
    ) {

        Text(
            text = "Cài đặt",
            style =
                MaterialTheme.typography.headlineSmall
        )

        Card(
            modifier = Modifier.fillMaxWidth()
        ) {

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment =
                    Alignment.CenterVertically
            ) {

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement =
                        Arrangement.spacedBy(4.dp)
                ) {

                    Text(
                        text = "Chế độ tối",
                        style =
                            MaterialTheme.typography.titleMedium
                    )

                    Text(
                        text = if (isDarkMode) {
                            "Phù hợp khi sử dụng ban đêm."
                        } else {
                            "Phù hợp khi sử dụng ban ngày."
                        },
                        style =
                            MaterialTheme.typography.bodyMedium
                    )
                }

                Switch(
                    checked = isDarkMode,
                    onCheckedChange =
                        onDarkModeChange
                )
            }
        }

        Text(
            text = "Kiểm tra cảnh báo",
            style =
                MaterialTheme.typography.titleMedium
        )

        Text(
            text = testStatus,
            style =
                MaterialTheme.typography.bodyMedium
        )

        OutlinedButton(
            onClick = {

                val played =
                    warningNotifier.notifyWarning(
                        warningKey =
                            "test_attention",
                        message =
                            "Đây là cảnh báo thử nghiệm mức chú ý",
                        severity =
                            WarningSeverity.ATTENTION
                    )

                testStatus =
                    if (played) {
                        "Đã phát cảnh báo chú ý"
                    } else {
                        "Đang cooldown, chưa phát lại"
                    }
            }
        ) {
            Text("Thử cảnh báo chú ý")
        }

        OutlinedButton(
            onClick = {

                val played =
                    warningNotifier.notifyWarning(
                        warningKey =
                            "test_danger",
                        message =
                            "Đây là cảnh báo thử nghiệm mức nguy hiểm",
                        severity =
                            WarningSeverity.DANGER
                    )

                testStatus =
                    if (played) {
                        "Đã phát cảnh báo nguy hiểm"
                    } else {
                        "Đang cooldown, chưa phát lại"
                    }
            }
        ) {
            Text("Thử cảnh báo nguy hiểm")
        }
    }
}