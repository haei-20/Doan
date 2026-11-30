package com.example.drivingassistant.screen.summary

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.drivingassistant.network.TripSummary
import com.example.drivingassistant.preview.LandscapePreview
import com.example.drivingassistant.preview.PortraitPreviews
import com.example.drivingassistant.preview.PreviewApp
import com.example.drivingassistant.preview.PreviewData
import com.example.drivingassistant.ui.components.CardShape
import com.example.drivingassistant.ui.components.SecondaryButton
import com.example.drivingassistant.ui.components.Stat
import com.example.drivingassistant.ui.components.StatRow
import com.example.drivingassistant.ui.components.isWideLayout
import com.example.drivingassistant.ui.formatDecimal
import com.example.drivingassistant.ui.formatDuration
import com.example.drivingassistant.ui.theme.attention
import com.example.drivingassistant.ui.theme.good
import java.time.Duration

@Composable
fun TripSummaryScreen(
    onBackHome: () -> Unit,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TripSummaryViewModel = viewModel { TripSummaryViewModel() }
) {
    TripSummaryContent(
        summary = viewModel.summary,
        onBackHome = onBackHome,
        onOpenHistory = onOpenHistory,
        modifier = modifier
    )
}


/** Phần vẽ của Tổng kết: xem được bằng @Preview. */
@Composable
private fun TripSummaryContent(
    summary: TripSummary?,
    onBackHome: () -> Unit,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {

        val content =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)

        if (isWideLayout(maxWidth, maxHeight)) {

            // Trái: lời báo và nút, phải: số liệu, để nút Về trang chủ luôn nằm trong màn hình
            Row(
                modifier = content,
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    TripSummaryTitle()
                    TripSummaryButtons(onBackHome = onBackHome, onOpenHistory = onOpenHistory)
                }

                if (summary != null) {
                    TripSummaryStats(
                        summary = summary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

        } else {

            Column(
                modifier = content,
                verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TripSummaryTitle()

                if (summary != null) {
                    TripSummaryStats(
                        summary = summary,
                        modifier = Modifier
                            .widthIn(max = 520.dp)
                            .fillMaxWidth()
                    )
                }

                TripSummaryButtons(onBackHome = onBackHome, onOpenHistory = onOpenHistory)
            }
        }
    }
}


@Composable
private fun TripSummaryTitle() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .padding(bottom = 8.dp)
                .size(88.dp)
                .background(MaterialTheme.colorScheme.good.copy(alpha = 0.15f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.good,
                modifier = Modifier.size(48.dp)
            )
        }

        Text(
            text = "Hoàn thành hành trình",
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center
        )

        Text(
            text = "Hành trình đã được lưu vào lịch sử.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}


@Composable
private fun TripSummaryButtons(
    onBackHome: () -> Unit,
    onOpenHistory: () -> Unit
) {
    Column(
        modifier = Modifier
            .widthIn(max = 420.dp)
            .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Button(
            onClick = onBackHome,
            shape = CardShape,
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

        SecondaryButton(
            text = "Xem lịch sử hành trình",
            onClick = onOpenHistory,
            modifier = Modifier.fillMaxWidth()
        )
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
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StatRow(
            Stat("Quãng đường", formatDecimal(stats.distanceKm), "km"),
            Stat("Thời lượng", formatDuration(Duration.ofMillis(stats.durationMs)))
        )

        StatRow(
            Stat("Tốc độ TB", formatDecimal(stats.averageSpeedKmh, digits = 0), "km/h"),
            Stat("Cao nhất", formatDecimal(stats.maxSpeedKmh, digits = 0), "km/h")
        )

        StatRow(
            Stat(
                label = "Cảnh báo",
                value = summary.warningCount.toString(),
                accent = MaterialTheme.colorScheme.run {
                    if (summary.warningCount > 0) attention else good
                }
            )
        )
    }
}

// ----- Xem trước trong Android Studio (bấm Split) -----

@PortraitPreviews
@LandscapePreview
@Composable
private fun TripSummaryPreview() = PreviewApp {
    TripSummaryContent(summary = PreviewData.summary, onBackHome = {}, onOpenHistory = {})
}
