package com.example.drivingassistant.ui.summary

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.drivingassistant.data.remote.TripSummary
import com.example.drivingassistant.ui.components.StatTile
import com.example.drivingassistant.utils.formatDecimal
import com.example.drivingassistant.utils.formatDuration
import com.example.drivingassistant.ui.theme.StatusAttention
import com.example.drivingassistant.ui.theme.StatusGood
import java.time.Duration

@Composable
fun TripSummaryScreen(
    onBackHome: () -> Unit,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TripSummaryViewModel = viewModel(factory = TripSummaryViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    TripSummaryContent(
        uiState = uiState,
        onBackHome = onBackHome,
        onOpenHistory = onOpenHistory,
        modifier = modifier
    )
}


@Composable
private fun TripSummaryContent(
    uiState: TripSummaryUiState,
    onBackHome: () -> Unit,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Số liệu chuyến vừa kết thúc (null nếu app vừa khởi động lại)
    val summary = uiState.summary

    // Kết thúc lúc mất mạng thì hành trình còn nằm trong máy, chưa có trong Lịch sử
    val waitingToSync = uiState.waitingToSync

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Box(
            modifier = Modifier
                .size(88.dp)
                .background(StatusGood.copy(alpha = 0.15f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = StatusGood,
                modifier = Modifier.size(52.dp)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Hoàn thành hành trình",
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center
            )

            Text(
                text =
                    if (waitingToSync) {
                        "Đã lưu trên máy. Hành trình sẽ tự gửi lên và hiện trong Lịch sử khi có mạng."
                    } else {
                        "Hành trình đã được lưu vào lịch sử."
                    },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }

        if (summary?.autoEnded == true) {
            Text(
                text = "Hành trình tự kết thúc vì bạn rời ứng dụng quá 1 phút. " +
                    "Số liệu tính đến lúc rời ứng dụng.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }

        if (summary != null) {
            TripSummaryStats(
                summary = summary,
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
            )
        }

        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = onBackHome,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
            ) {
                Text(
                    text = "Về trang chủ",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            OutlinedButton(
                onClick = onOpenHistory,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
            ) {
                Text(
                    text = "Xem lịch sử hành trình",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}


@Composable
private fun TripSummaryStats(
    summary: TripSummary,
    modifier: Modifier = Modifier
) {
    val stats = summary.stats

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatTile(
                label = "Quãng đường",
                value = formatDecimal(stats.distanceKm),
                unit = "km",
                modifier = Modifier.weight(1f)
            )

            StatTile(
                label = "Thời lượng",
                value = formatDuration(Duration.ofMillis(stats.durationMs)),
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatTile(
                label = "Tốc độ TB",
                value = formatDecimal(stats.averageSpeedKmh, digits = 0),
                unit = "km/h",
                modifier = Modifier.weight(1f)
            )

            StatTile(
                label = "Cao nhất",
                value = formatDecimal(stats.maxSpeedKmh, digits = 0),
                unit = "km/h",
                modifier = Modifier.weight(1f)
            )

            StatTile(
                label = "Cảnh báo",
                value = summary.warningCount.toString(),
                accent = if (summary.warningCount > 0) {
                    StatusAttention
                } else {
                    StatusGood
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}
