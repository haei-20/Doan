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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.drivingassistant.data.local.AppSettings
import com.example.drivingassistant.network.RetrofitClient
import com.example.drivingassistant.network.TripResponse
import com.example.drivingassistant.network.WarningStatsResponse
import com.example.drivingassistant.ui.components.CenterMessage
import com.example.drivingassistant.ui.components.ScreenHeader
import com.example.drivingassistant.ui.components.SectionCard
import com.example.drivingassistant.ui.components.StatTile
import com.example.drivingassistant.ui.components.TripRow
import com.example.drivingassistant.ui.formatDayLabel
import com.example.drivingassistant.ui.parseDateTime
import com.example.drivingassistant.ui.warningTypeName
import kotlinx.coroutines.CancellationException

private const val ALL_VEHICLES_LABEL = "Tất cả xe"

@Composable
fun HistoryScreen(
    onTripClick: (Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var trips by remember {
        mutableStateOf<List<TripResponse>>(emptyList())
    }

    // Thống kê cảnh báo của xe đang chọn; null khi tải lỗi
    var stats by remember {
        mutableStateOf<WarningStatsResponse?>(null)
    }

    var isStatsLoading by remember {
        mutableStateOf(true)
    }

    var isLoading by remember {
        mutableStateOf(true)
    }

    var errorMessage by remember {
        mutableStateOf<String?>(null)
    }

    // null = tất cả xe. Giữ lựa chọn khi mở chi tiết hành trình rồi quay lại
    var selectedVehicleId by rememberSaveable {
        mutableStateOf<String?>(null)
    }

    // Tăng số này để tải lại danh sách
    var reloadKey by remember {
        mutableIntStateOf(0)
    }

    LaunchedEffect(reloadKey) {
        isLoading = true
        errorMessage = null

        try {
            // Tải hết hành trình 1 lần, lọc theo xe ngay trên máy
            trips = RetrofitClient.api.getTrips().sortedByDescending { it.startedAt }

        } catch (e: CancellationException) {
            throw e

        } catch (e: Exception) {
            errorMessage = "Không tải được lịch sử.\nVui lòng kiểm tra kết nối mạng."

        } finally {
            isLoading = false
        }
    }

    // Thống kê cảnh báo tính trên máy chủ nên tải lại mỗi khi đổi xe;
    // lỗi chỉ làm trống thẻ thống kê, không làm hỏng danh sách
    LaunchedEffect(reloadKey, selectedVehicleId) {
        isStatsLoading = true
        stats = loadOrNull { RetrofitClient.api.getWarningStats(selectedVehicleId) }
        isStatsLoading = false
    }

    val savedVehicles = AppSettings.vehicles

    val options = vehicleOptions(savedVehicles, trips, AppSettings.deviceId)

    // Xe đang chọn không còn (đã xoá và hết hành trình) -> về "Tất cả xe"
    LaunchedEffect(isLoading, options) {
        if (!isLoading && selectedVehicleId != null && options.none { it.id == selectedVehicleId }) {
            selectedVehicleId = null
        }
    }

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
            subtitle = if (!isLoading && errorMessage == null && trips.isNotEmpty()) {
                "${visibleTrips.size} chuyến đi"
            } else {
                null
            },
            onBack = onBack,
            actions = {
                IconButton(
                    onClick = { reloadKey++ },
                    enabled = !isLoading,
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
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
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
                                onSelect = { selectedVehicleId = it }
                            )
                        }
                    }

                    item(
                        key = "stats",
                        span = { GridItemSpan(maxLineSpan) }
                    ) {
                        StatsCard(
                            stats = stats,
                            isLoading = isStatsLoading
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
                                modifier = Modifier.padding(top = 12.dp, start = 4.dp)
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
                                modifier = Modifier.padding(top = 12.dp, start = 4.dp)
                            )
                        }

                        items(
                            items = dayTrips,
                            key = { trip -> trip.id }
                        ) { trip ->

                            // Xem tất cả xe thì ghi thêm tên xe để phân biệt
                            val vehicleNote =
                                if (selectedVehicleId == null) {
                                    tripVehicleName(
                                        vehicleId = trip.vehicleId,
                                        vehicleName = trip.vehicleName,
                                        deviceId = trip.deviceId,
                                        deviceName = trip.deviceName,
                                        saved = savedVehicles,
                                        thisDeviceId = AppSettings.deviceId
                                    )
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


/** Chạy 1 lệnh thống kê; lỗi mạng/HTTP trả null, huỷ coroutine vẫn được ném lại. */
private suspend fun <T> loadOrNull(call: suspend () -> T): T? =
    try {
        call()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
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
                            maxLines = 1,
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
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatTile(
                        label = "Hành trình",
                        value = stats.totalTrips.toString(),
                        modifier = Modifier.weight(1f)
                    )

                    StatTile(
                        label = "Cảnh báo",
                        value = stats.activeTotal.toString(),
                        modifier = Modifier.weight(1f)
                    )
                }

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
