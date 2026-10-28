package com.example.drivingassistant.screen.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.drivingassistant.network.RetrofitClient
import com.example.drivingassistant.network.TripDetailResponse
import com.example.drivingassistant.network.WarningResponse
import com.example.drivingassistant.ui.components.CenterMessage
import com.example.drivingassistant.ui.components.ScreenHeader
import com.example.drivingassistant.ui.components.SectionCard
import com.example.drivingassistant.ui.components.SectionTitle
import com.example.drivingassistant.ui.components.StatTile
import com.example.drivingassistant.ui.components.isWideLayout
import com.example.drivingassistant.ui.durationBetween
import com.example.drivingassistant.ui.formatDayLabel
import com.example.drivingassistant.ui.formatDecimal
import com.example.drivingassistant.ui.formatDuration
import com.example.drivingassistant.ui.formatTime
import com.example.drivingassistant.ui.parseDateTime
import com.example.drivingassistant.ui.theme.StatusAttention
import com.example.drivingassistant.ui.theme.StatusDanger
import com.example.drivingassistant.ui.warningTypeName

@Composable
fun TripDetailScreen(
    tripId: Long,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var trip by remember {
        mutableStateOf<TripDetailResponse?>(null)
    }

    var warnings by remember {
        mutableStateOf<List<WarningResponse>>(emptyList())
    }

    var isLoading by remember {
        mutableStateOf(true)
    }

    var errorMessage by remember {
        mutableStateOf<String?>(null)
    }

    var reloadKey by remember {
        mutableIntStateOf(0)
    }

    LaunchedEffect(tripId, reloadKey) {
        isLoading = true
        errorMessage = null

        try {
            trip =
                RetrofitClient.api.getTripDetail(
                    tripId = tripId
                )

            warnings =
                RetrofitClient.api.getTripWarnings(
                    tripId = tripId
                ).sortedByDescending { it.occurredAt }

        } catch (e: Exception) {
            errorMessage =
                "Không tải được chi tiết hành trình.\nVui lòng kiểm tra kết nối mạng."

        } finally {
            isLoading = false
        }
    }

    val start = parseDateTime(trip?.startedAt)
    val end = parseDateTime(trip?.endedAt)

    Column(
        modifier = modifier.fillMaxSize()
    ) {

        ScreenHeader(
            title = start?.toLocalDate()?.let { formatDayLabel(it) } ?: "Chi tiết hành trình",
            subtitle = when {
                start == null -> null
                end == null -> "Từ ${formatTime(start)} · Chưa kết thúc"
                else -> "${formatTime(start)} – ${formatTime(end)}"
            },
            onBack = onBack
        )

        when {
            isLoading -> {
                CenterMessage(
                    message = null,
                    loading = true
                )
            }

            errorMessage != null -> {
                CenterMessage(
                    message = errorMessage,
                    icon = Icons.Filled.Warning,
                    actionLabel = "Thử lại",
                    onAction = { reloadKey++ }
                )
            }

            trip != null -> {
                TripDetailContent(
                    trip = trip!!,
                    warnings = warnings
                )
            }
        }
    }
}


@Composable
private fun TripDetailContent(
    trip: TripDetailResponse,
    warnings: List<WarningResponse>
) {
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize()
    ) {

        if (isWideLayout(maxWidth, maxHeight)) {

            // Trái: tổng quan, phải: danh sách cảnh báo
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    TripOverview(trip = trip)
                    WarningSummary(trip = trip)
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    warningItems(warnings)
                }
            }

        } else {

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { TripOverview(trip = trip) }
                item { WarningSummary(trip = trip) }
                warningItems(warnings)
            }
        }
    }
}


@Composable
private fun TripOverview(
    trip: TripDetailResponse
) {
    val duration =
        durationBetween(
            parseDateTime(trip.startedAt),
            parseDateTime(trip.endedAt)
        )

    SectionCard(
        title = "Tổng quan"
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatTile(
                label = "Quãng đường",
                value = formatDecimal(trip.distanceKm),
                unit = "km",
                modifier = Modifier.weight(1f)
            )

            StatTile(
                label = "Thời lượng",
                value = formatDuration(duration),
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatTile(
                label = "Tốc độ trung bình",
                value = formatDecimal(trip.averageSpeedKmh, digits = 0),
                unit = "km/h",
                modifier = Modifier.weight(1f)
            )

            StatTile(
                label = "Tốc độ cao nhất",
                value = formatDecimal(trip.maxSpeedKmh, digits = 0),
                unit = "km/h",
                modifier = Modifier.weight(1f)
            )
        }
    }
}


@Composable
private fun WarningSummary(
    trip: TripDetailResponse
) {
    SectionCard(
        title = "Cảnh báo"
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatTile(
                label = "Tổng số",
                value = trip.totalWarnings.toString(),
                modifier = Modifier.weight(1f)
            )

            StatTile(
                label = "Chú ý",
                value = trip.attentionWarnings.toString(),
                accent = StatusAttention,
                modifier = Modifier.weight(1f)
            )

            StatTile(
                label = "Nguy hiểm",
                value = trip.dangerWarnings.toString(),
                accent = StatusDanger,
                modifier = Modifier.weight(1f)
            )
        }

        val byType =
            trip.warningsByType
                .orEmpty()
                .entries
                .sortedByDescending { it.value }

        if (byType.isNotEmpty()) {

            val maxCount = byType.first().value.coerceAtLeast(1)

            byType.forEach { (type, count) ->
                WarningTypeRow(
                    name = warningTypeName(type),
                    count = count,
                    fraction = count.toFloat() / maxCount
                )
            }
        }
    }
}


/**
 * 1 dòng thống kê: tên loại cảnh báo + thanh tỉ lệ + số lượng.
 */
@Composable
private fun WarningTypeRow(
    name: String,
    count: Int,
    fraction: Float
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )

            Text(
                text = count.toString(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}


private fun LazyListScope.warningItems(
    warnings: List<WarningResponse>
) {
    item {
        SectionTitle(
            text = "Diễn biến",
            modifier = Modifier.padding(top = 8.dp, start = 4.dp)
        )
    }

    if (warnings.isEmpty()) {
        item {
            CenterMessage(
                message = "Không có cảnh báo nào trong hành trình này.",
                icon = Icons.Filled.CheckCircle,
                modifier = Modifier.height(200.dp)
            )
        }

    } else {

        items(
            count = warnings.size,
            key = { index ->
                warnings[index].id
            }
        ) { index ->

            WarningItem(
                warning = warnings[index]
            )
        }
    }
}


@Composable
private fun WarningItem(
    warning: WarningResponse
) {
    val isDanger = warning.severity == "DANGER"
    val color = if (isDanger) StatusDanger else StatusAttention

    // IntrinsicSize.Min để vạch màu cao bằng phần nội dung
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
    ) {
        // Vạch màu bên trái theo mức độ
        Box(
            modifier = Modifier
                .width(5.dp)
                .fillMaxHeight()
                .background(color)
        )

        Row(
            modifier = Modifier
                .weight(1f)
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(22.dp)
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = warningTypeName(warning.warningType),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    Text(
                        text = if (isDanger) "Nguy hiểm" else "Chú ý",
                        style = MaterialTheme.typography.labelSmall,
                        color = color,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(color.copy(alpha = 0.15f))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }

                if (!warning.message.isNullOrBlank()) {
                    Text(
                        text = warning.message,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                Text(
                    text = listOfNotNull(
                        formatTime(parseDateTime(warning.occurredAt)),
                        warning.speedKmh?.let { "${formatDecimal(it, digits = 0)} km/h" }
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
