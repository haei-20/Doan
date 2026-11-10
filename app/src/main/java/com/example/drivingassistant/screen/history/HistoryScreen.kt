package com.example.drivingassistant.screen.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import androidx.compose.ui.unit.dp
import com.example.drivingassistant.network.HistoryStats
import com.example.drivingassistant.network.RetrofitClient
import com.example.drivingassistant.network.TripResponse
import com.example.drivingassistant.ui.components.CenterMessage
import com.example.drivingassistant.ui.components.ScreenHeader
import com.example.drivingassistant.ui.components.SectionCard
import com.example.drivingassistant.ui.components.StatTile
import com.example.drivingassistant.ui.warningTypeName
import androidx.compose.foundation.layout.Row
import com.example.drivingassistant.ui.components.TripRow
import com.example.drivingassistant.ui.formatDayLabel
import com.example.drivingassistant.ui.parseDateTime

@Composable
fun HistoryScreen(
    onTripClick: (Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var trips by remember {
        mutableStateOf<List<TripResponse>>(emptyList())
    }

    var stats by remember {
        mutableStateOf<HistoryStats?>(null)
    }

    var isLoading by remember {
        mutableStateOf(true)
    }

    var errorMessage by remember {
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
            // Danh sách và 2 lệnh thống kê chạy song song;
            // thống kê lỗi chỉ làm trống phần của nó, không làm hỏng danh sách
            coroutineScope {
                val tripsCall = async { RetrofitClient.api.getTrips() }
                val warningsCall = async { loadOrNull { RetrofitClient.api.getWarningStats() } }
                val vehiclesCall = async { loadOrNull { RetrofitClient.api.getVehicleStats() } }

                trips = tripsCall.await().sortedByDescending { it.startedAt }
                stats = HistoryStats(
                    warnings = warningsCall.await(),
                    vehicles = vehiclesCall.await()
                )
            }

        } catch (e: CancellationException) {
            throw e

        } catch (e: Exception) {
            errorMessage = "Không tải được lịch sử.\nVui lòng kiểm tra kết nối mạng."

        } finally {
            isLoading = false
        }
    }

    // Nhóm theo ngày bắt đầu, giữ thứ tự mới nhất trước
    val tripsByDay =
        trips.groupBy { trip ->
            parseDateTime(trip.startedAt)?.toLocalDate()
        }

    Column(
        modifier = modifier.fillMaxSize()
    ) {

        ScreenHeader(
            title = "Lịch sử hành trình",
            subtitle = if (!isLoading && errorMessage == null && trips.isNotEmpty()) {
                "${trips.size} chuyến đi"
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

                    item(
                        key = "stats",
                        span = { GridItemSpan(maxLineSpan) }
                    ) {
                        StatsCard(stats = stats)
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

                            TripRow(
                                title = tripTitle(trip, withDay = false),
                                subtitle = tripSubtitle(trip),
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
 * Thẻ "Thống kê" đầu danh sách: tổng hành trình, cảnh báo theo loại, số xe theo lớp.
 * Phần nào tải lỗi thì hiện 1 dòng báo lỗi thay cho phần đó.
 */
@Composable
private fun StatsCard(
    stats: HistoryStats?
) {
    SectionCard(
        title = "Thống kê"
    ) {
        val warnings = stats?.warnings
        val vehicles = stats?.vehicles

        if (warnings != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatTile(
                    label = "Hành trình",
                    value = warnings.totalTrips.toString(),
                    modifier = Modifier.weight(1f)
                )

                StatTile(
                    label = "Cảnh báo",
                    value = warnings.totalWarnings.toString(),
                    modifier = Modifier.weight(1f)
                )
            }

            val byType = warnings.byType.orEmpty().sortedByDescending { it.total }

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
        } else {
            StatsErrorLine("Không tải được thống kê cảnh báo.")
        }

        if (vehicles != null) {
            Text(
                text = "Phương tiện",
                style = MaterialTheme.typography.titleSmall
            )

            VehicleCountTiles(vehicles.totals)

            Text(
                text = "trên ${vehicles.countedTrips} hành trình có đếm",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            StatsErrorLine("Không tải được thống kê phương tiện.")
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
