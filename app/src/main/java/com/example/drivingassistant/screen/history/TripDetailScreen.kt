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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.drivingassistant.data.local.VehicleProfile
import com.example.drivingassistant.network.TripDetailResponse
import com.example.drivingassistant.network.WarningResponse
import com.example.drivingassistant.preview.LandscapePreview
import com.example.drivingassistant.preview.PortraitPreviews
import com.example.drivingassistant.preview.PreviewApp
import com.example.drivingassistant.preview.PreviewData
import com.example.drivingassistant.ui.components.CardShape
import com.example.drivingassistant.ui.components.CenterMessage
import com.example.drivingassistant.ui.components.ScreenHeader
import com.example.drivingassistant.ui.components.SectionCard
import com.example.drivingassistant.ui.components.SectionTitle
import com.example.drivingassistant.ui.components.Stat
import com.example.drivingassistant.ui.components.StatRow
import com.example.drivingassistant.ui.components.isWideLayout
import com.example.drivingassistant.ui.durationBetween
import com.example.drivingassistant.ui.formatDayLabel
import com.example.drivingassistant.ui.formatDecimal
import com.example.drivingassistant.ui.formatDuration
import com.example.drivingassistant.ui.formatTime
import com.example.drivingassistant.ui.parseDateTime
import com.example.drivingassistant.ui.theme.attention
import com.example.drivingassistant.ui.warningTypeName

@Composable
fun TripDetailScreen(
    tripId: Long,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TripDetailViewModel = viewModel { TripDetailViewModel(tripId) }
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    TripDetailLayout(
        state = state,
        savedVehicles = viewModel.savedVehicles,
        onRetry = viewModel::reload,
        onBack = onBack,
        modifier = modifier
    )
}


/** Phần vẽ của Chi tiết hành trình: không gọi mạng nên xem được bằng @Preview. */
@Composable
private fun TripDetailLayout(
    state: TripDetailUiState,
    savedVehicles: List<VehicleProfile>,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val trip = state.trip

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
            state.isLoading -> {
                CenterMessage(
                    message = null,
                    loading = true
                )
            }

            state.errorMessage != null -> {
                CenterMessage(
                    message = state.errorMessage,
                    icon = Icons.Filled.Warning,
                    actionLabel = "Thử lại",
                    onAction = onRetry
                )
            }

            trip != null -> {
                TripDetailContent(
                    trip = trip,
                    warnings = state.warnings,
                    savedVehicles = savedVehicles
                )
            }
        }
    }
}


@Composable
private fun TripDetailContent(
    trip: TripDetailResponse,
    warnings: List<WarningResponse>,
    savedVehicles: List<VehicleProfile>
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
                    TripOverview(trip = trip, savedVehicles = savedVehicles)
                    WarningSummary(trip = trip)
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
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
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        TripOverview(trip = trip, savedVehicles = savedVehicles)
                        WarningSummary(trip = trip)
                    }
                }

                warningItems(warnings)
            }
        }
    }
}


@Composable
private fun TripOverview(
    trip: TripDetailResponse,
    savedVehicles: List<VehicleProfile>
) {
    val duration =
        durationBetween(
            parseDateTime(trip.startedAt),
            parseDateTime(trip.endedAt)
        )

    SectionCard(
        title = "Tổng quan"
    ) {
        // Hành trình của xe nào (tên hiện tại nếu xe còn, không thì tên lúc ghi)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Xe",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = tripVehicleName(trip.vehicleId, trip.vehicleName, savedVehicles),
                style = MaterialTheme.typography.titleMedium
            )
        }

        StatRow(
            Stat("Quãng đường", formatDecimal(trip.distanceKm), "km"),
            Stat("Thời lượng", formatDuration(duration))
        )

        StatRow(
            Stat("Tốc độ trung bình", formatDecimal(trip.averageSpeedKmh, digits = 0), "km/h"),
            Stat("Tốc độ cao nhất", formatDecimal(trip.maxSpeedKmh, digits = 0), "km/h")
        )
    }
}


@Composable
private fun WarningSummary(
    trip: TripDetailResponse
) {
    SectionCard(
        title = "Cảnh báo"
    ) {
        val colors = MaterialTheme.colorScheme

        StatRow(
            Stat("Tổng số", trip.totalWarnings.toString()),
            Stat("Chú ý", trip.attentionWarnings.toString(), accent = colors.attention),
            Stat("Nguy hiểm", trip.dangerWarnings.toString(), accent = colors.error)
        )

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
    val color = MaterialTheme.colorScheme.run { if (isDanger) error else attention }

    // IntrinsicSize.Min để vạch màu cao bằng phần nội dung
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(CardShape)
            .background(MaterialTheme.colorScheme.surface)
    ) {
        // Vạch màu bên trái theo mức độ
        Box(
            modifier = Modifier
                .width(4.dp)
                .fillMaxHeight()
                .background(color)
        )

        Row(
            modifier = Modifier
                .weight(1f)
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(24.dp)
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
                            .padding(horizontal = 8.dp, vertical = 4.dp)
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

// ----- Xem trước trong Android Studio (bấm Split) -----

@PortraitPreviews
@LandscapePreview
@Composable
private fun TripDetailPreview() = PreviewApp {
    TripDetailLayout(
        state = TripDetailUiState(
            trip = PreviewData.tripDetail,
            warnings = PreviewData.warnings,
            isLoading = false
        ),
        savedVehicles = PreviewData.vehicles,
        onRetry = {},
        onBack = {}
    )
}
