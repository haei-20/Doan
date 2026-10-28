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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.unit.dp
import com.example.drivingassistant.network.RetrofitClient
import com.example.drivingassistant.network.TripDetailResponse
import com.example.drivingassistant.network.WarningResponse
import com.example.drivingassistant.ui.components.CenterMessage
import com.example.drivingassistant.ui.components.ScreenHeader
import com.example.drivingassistant.ui.components.SectionCard
import com.example.drivingassistant.ui.components.StatTile
import com.example.drivingassistant.ui.components.isWideLayout
import com.example.drivingassistant.ui.theme.StatusAttention
import com.example.drivingassistant.ui.theme.StatusDanger
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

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
                "Không thể tải chi tiết hành trình"

        } finally {
            isLoading = false
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {

        ScreenHeader(
            title = "Hành trình #$tripId",
            subtitle = trip?.let { formatTripDateTime(it.startedAt) },
            onBack = onBack
        )

        when {
            isLoading -> {
                CenterMessage(
                    message = "Đang tải...",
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
                    modifier = Modifier.weight(1.2f),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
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
    SectionCard(
        title = "Tổng quan"
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatTile(
                label = "Quãng đường",
                value = formatNumber(trip.distanceKm),
                unit = "km",
                modifier = Modifier.weight(1f)
            )

            StatTile(
                label = "Thời lượng",
                value = formatDuration(trip.startedAt, trip.endedAt) ?: "--",
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatTile(
                label = "Tốc độ TB",
                value = formatNumber(trip.averageSpeedKmh),
                unit = "km/h",
                modifier = Modifier.weight(1f)
            )

            StatTile(
                label = "Tốc độ cao nhất",
                value = formatNumber(trip.maxSpeedKmh),
                unit = "km/h",
                modifier = Modifier.weight(1f)
            )
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Bắt đầu: ${formatTripDateTime(trip.startedAt)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = "Kết thúc: " + (
                        trip.endedAt?.let { formatTripDateTime(it) }
                            ?: "Đang diễn ra"
                        ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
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

            Text(
                text = "Theo loại",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )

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
    if (warnings.isEmpty()) {
        item {
            CenterMessage(
                message = "Hành trình này không có cảnh báo nào.",
                icon = Icons.Filled.CheckCircle,
                modifier = Modifier.height(220.dp)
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

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        // IntrinsicSize.Min để vạch màu cao bằng phần nội dung
        Row(
            modifier = Modifier.height(IntrinsicSize.Min)
        ) {
            // Vạch màu bên trái theo mức độ
            Box(
                modifier = Modifier
                    .width(6.dp)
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
                    tint = color
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = warningTypeName(warning.warningType),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f, fill = false)
                        )

                        Text(
                            text = if (isDanger) "Nguy hiểm" else "Chú ý",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = color,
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
                            formatTime(warning.occurredAt),
                            warning.speedKmh?.let { "${formatNumber(it)} km/h" }
                        ).joinToString("  •  "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * Tên loại cảnh báo tiếng Việt.
 */
private fun warningTypeName(type: String): String =
    when (type) {
        "RED_LIGHT" -> "Đèn đỏ"
        "OVER_SPEED" -> "Quá tốc độ"
        "COLLISION" -> "Nguy cơ va chạm"
        "DISTANCE" -> "Khoảng cách gần"
        else -> type
    }


private fun formatNumber(
    value: Double?
): String {
    return if (value == null) {
        "--"
    } else {
        String.format("%.1f", value)
    }
}


private fun formatTripDateTime(
    value: String?
): String {
    if (value.isNullOrBlank()) {
        return "--"
    }

    return try {
        val dateTime =
            OffsetDateTime.parse(value)

        dateTime.format(
            DateTimeFormatter.ofPattern(
                "HH:mm, dd/MM/yyyy"
            )
        )

    } catch (e: Exception) {
        value
    }
}


private fun formatTime(
    value: String?
): String? {
    if (value.isNullOrBlank()) {
        return null
    }

    return try {
        OffsetDateTime.parse(value).format(
            DateTimeFormatter.ofPattern("HH:mm:ss")
        )

    } catch (e: Exception) {
        value
    }
}
