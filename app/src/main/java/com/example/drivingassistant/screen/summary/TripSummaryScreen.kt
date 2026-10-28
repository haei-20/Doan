package com.example.drivingassistant.screen.summary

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
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.drivingassistant.network.TripSession
import com.example.drivingassistant.network.TripSummary
import com.example.drivingassistant.ui.components.StatTile
import com.example.drivingassistant.ui.theme.StatusAttention
import com.example.drivingassistant.ui.theme.StatusGood

@Composable
fun TripSummaryScreen(
    onBackHome: () -> Unit,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier
) {

    // Số liệu chuyến vừa kết thúc (null nếu mở lại màn này sau khi app khởi động lại)
    val summary = remember { TripSession.lastSummary }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Box(
            modifier = Modifier
                .size(96.dp)
                .background(StatusGood.copy(alpha = 0.15f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = StatusGood,
                modifier = Modifier.size(56.dp)
            )
        }

        Text(
            text = "Hành trình đã kết thúc",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Text(
            text = "Dữ liệu và các cảnh báo đã được lưu.\nXem lại chi tiết trong Lịch sử hành trình.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        summary?.let { tripSummary ->
            TripSummaryStats(
                summary = tripSummary,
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
                    .heightIn(min = 60.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Home,
                    contentDescription = null
                )

                Text(
                    text = "  Về màn hình chính",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            OutlinedButton(
                onClick = onOpenHistory,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.List,
                    contentDescription = null
                )

                Text(
                    text = "  Xem lịch sử hành trình",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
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
                value = "%.1f".format(stats.distanceKm),
                unit = "km",
                modifier = Modifier.weight(1f)
            )

            StatTile(
                label = "Thời lượng",
                value = formatDurationMs(stats.durationMs),
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatTile(
                label = "Tốc độ TB",
                value = stats.averageSpeedKmh?.let { "%.0f".format(it) } ?: "--",
                unit = "km/h",
                modifier = Modifier.weight(1f)
            )

            StatTile(
                label = "Cao nhất",
                value = stats.maxSpeedKmh?.let { "%.0f".format(it) } ?: "--",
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


private fun formatDurationMs(durationMs: Long): String {
    val minutes = durationMs / 60_000

    return when {
        minutes < 1 -> "< 1 phút"
        minutes < 60 -> "$minutes phút"
        else -> "${minutes / 60}h%02d".format(minutes % 60)
    }
}
