package com.example.drivingassistant.screen.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.drivingassistant.data.local.VehicleProfile
import com.example.drivingassistant.network.WarningStatsResponse
import com.example.drivingassistant.preview.PortraitPreviews
import com.example.drivingassistant.preview.PreviewApp
import com.example.drivingassistant.preview.PreviewData
import com.example.drivingassistant.ui.components.CenterMessage
import com.example.drivingassistant.ui.components.ScreenHeader
import com.example.drivingassistant.ui.components.SectionCard
import com.example.drivingassistant.ui.components.Stat
import com.example.drivingassistant.ui.components.StatRow
import com.example.drivingassistant.ui.components.TripRow
import com.example.drivingassistant.ui.formatDayLabel
import com.example.drivingassistant.ui.parseDateTime
import com.example.drivingassistant.ui.warningTypeName

private const val ALL_VEHICLES_LABEL = "Tất cả xe"

@Composable
fun HistoryScreen(
    onTripClick: (Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HistoryViewModel = viewModel { HistoryViewModel(createSavedStateHandle()) }
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    HistoryContent(
        state = state,
        savedVehicles = viewModel.savedVehicles,
        onSelectVehicle = viewModel::selectVehicle,
        onReload = viewModel::reload,
        onTripClick = onTripClick,
        onBack = onBack,
        modifier = modifier
    )
}


/** Phần vẽ của Lịch sử: không gọi mạng nên xem được bằng @Preview. */
@Composable
private fun HistoryContent(
    state: HistoryUiState,
    savedVehicles: List<VehicleProfile>,
    onSelectVehicle: (String?) -> Unit,
    onReload: () -> Unit,
    onTripClick: (Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val trips = state.trips
    val selectedVehicleId = state.selectedVehicleId

    val options = vehicleOptions(savedVehicles, trips)

    val visibleTrips = filterTripsByVehicle(trips, selectedVehicleId)

    // Nhóm theo ngày bắt đầu, giữ thứ tự mới nhất trước
    val tripsByDay =
        visibleTrips.groupBy { trip ->
            parseDateTime(trip.startedAt)?.toLocalDate()
        }

    Column(
        modifier = modifier.fillMaxSize()
    ) {

        ScreenHeader(
            title = "Lịch sử hành trình",
            subtitle = if (!state.isLoading && state.errorMessage == null && trips.isNotEmpty()) {
                "${visibleTrips.size} chuyến đi"
            } else {
                null
            },
            onBack = onBack,
            actions = {
                IconButton(
                    onClick = onReload,
                    enabled = !state.isLoading,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Tải lại"
                    )
                }
            }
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
                    onAction = onReload
                )
            }

            trips.isEmpty() -> {
                CenterMessage(
                    message = "Chưa có hành trình nào.\nCác chuyến đi sẽ được lưu lại tại đây.",
                    icon = Icons.Filled.DateRange
                )
            }

            else -> {
                // Màn hẹp 1 cột, màn rộng (ô tô / ngang) tự chia nhiều cột
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 320.dp),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        bottom = 24.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {

                    // Chưa có xe nào (cả trong máy lẫn trong hành trình) thì không cần chọn
                    if (options.isNotEmpty()) {
                        item(
                            key = "vehicle_filter",
                            span = { GridItemSpan(maxLineSpan) }
                        ) {
                            VehicleFilterBox(
                                options = options,
                                selectedId = selectedVehicleId,
                                onSelect = onSelectVehicle
                            )
                        }
                    }

                    item(
                        key = "stats",
                        span = { GridItemSpan(maxLineSpan) }
                    ) {
                        StatsCard(
                            stats = state.stats,
                            isLoading = state.isStatsLoading
                        )
                    }

                    if (visibleTrips.isEmpty()) {
                        item(
                            key = "no_trips_for_vehicle",
                            span = { GridItemSpan(maxLineSpan) }
                        ) {
                            Text(
                                text = "Xe này chưa có hành trình nào.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 8.dp, start = 4.dp)
                            )
                        }
                    }

                    tripsByDay.forEach { (day, dayTrips) ->

                        item(
                            key = "header_$day",
                            span = { GridItemSpan(maxLineSpan) }
                        ) {
                            Text(
                                text = day?.let { formatDayLabel(it) } ?: "Không rõ ngày",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 8.dp, start = 4.dp)
                            )
                        }

                        items(
                            items = dayTrips,
                            key = { trip -> trip.id }
                        ) { trip ->

                            // Xem tất cả xe thì ghi thêm tên xe để phân biệt
                            val vehicleNote =
                                if (selectedVehicleId == null) {
                                    tripVehicleName(trip.vehicleId, trip.vehicleName, savedVehicles)
                                } else {
                                    null
                                }

                            TripRow(
                                title = tripTitle(trip, withDay = false),
                                subtitle = listOfNotNull(vehicleNote, tripSubtitle(trip))
                                    .joinToString(" · "),
                                icon = Icons.Filled.DateRange,
                                onClick = {
                                    onTripClick(trip.id)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}


/**
 * Ô chọn xe: "Tất cả xe" (mặc định) hoặc 1 xe; danh sách và thống kê đổi theo.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VehicleFilterBox(
    options: List<VehicleOption>,
    selectedId: String?,
    onSelect: (String?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    val selectedLabel =
        options.firstOrNull { it.id == selectedId }?.label() ?: ALL_VEHICLES_LABEL

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = Modifier.padding(top = 4.dp)
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            label = { Text("Xe") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
        )

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            DropdownMenuItem(
                text = { Text(ALL_VEHICLES_LABEL) },
                onClick = {
                    onSelect(null)
                    expanded = false
                },
                contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
            )

            options.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = option.label(),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    onClick = {
                        onSelect(option.id)
                        expanded = false
                    },
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                )
            }
        }
    }
}


/**
 * Thẻ "Thống kê" đầu danh sách: tổng hành trình, cảnh báo theo loại của xe đang chọn.
 * Tải lỗi thì hiện 1 dòng báo lỗi.
 */
@Composable
private fun StatsCard(
    stats: WarningStatsResponse?,
    isLoading: Boolean
) {
    SectionCard(
        title = "Thống kê"
    ) {
        when {
            isLoading -> {
                Text(
                    text = "Đang tải thống kê…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            stats == null -> {
                StatsErrorLine("Không tải được thống kê cảnh báo.")
            }

            else -> {
                StatRow(
                    Stat("Hành trình", stats.totalTrips.toString()),
                    Stat("Cảnh báo", stats.activeTotal.toString())
                )

                val byType = stats.activeByType

                if (byType.isNotEmpty()) {
                    val maxCount = byType.first().total.coerceAtLeast(1)

                    byType.forEach { item ->
                        WarningTypeRow(
                            name = warningTypeName(item.warningType),
                            count = item.total,
                            fraction = item.total.toFloat() / maxCount
                        )
                    }
                }
            }
        }
    }
}


@Composable
private fun StatsErrorLine(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error
    )
}

// ----- Xem trước trong Android Studio (bấm Split) -----

@PortraitPreviews
@Composable
private fun HistoryPreview() = PreviewApp {
    HistoryPreviewContent(
        HistoryUiState(
            trips = PreviewData.trips,
            isLoading = false,
            stats = PreviewData.stats,
            isStatsLoading = false
        )
    )
}

@PortraitPreviews
@Composable
private fun HistoryEmptyPreview() = PreviewApp {
    HistoryPreviewContent(HistoryUiState(isLoading = false, isStatsLoading = false))
}

@PortraitPreviews
@Composable
private fun HistoryErrorPreview() = PreviewApp {
    HistoryPreviewContent(
        HistoryUiState(
            isLoading = false,
            errorMessage = "Không tải được lịch sử.\nVui lòng kiểm tra kết nối mạng.",
            isStatsLoading = false
        )
    )
}

@Composable
private fun HistoryPreviewContent(state: HistoryUiState) =
    HistoryContent(
        state = state,
        savedVehicles = PreviewData.vehicles,
        onSelectVehicle = {},
        onReload = {},
        onTripClick = {},
        onBack = {}
    )
