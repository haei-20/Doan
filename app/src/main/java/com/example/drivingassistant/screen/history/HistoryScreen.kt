package com.example.drivingassistant.screen.history

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.drivingassistant.network.RetrofitClient
import com.example.drivingassistant.network.TripResponse
import com.example.drivingassistant.ui.components.CenterMessage
import com.example.drivingassistant.ui.components.ScreenHeader
import com.example.drivingassistant.ui.theme.StatusGood
import java.time.Duration
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

@Composable
fun HistoryScreen(
    onTripClick: (Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var trips by remember {
        mutableStateOf<List<TripResponse>>(emptyList())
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
            trips = RetrofitClient.api
                .getTrips()
                .sortedByDescending { it.id }

        } catch (e: Exception) {
            errorMessage = "Không thể tải lịch sử hành trình"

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
            title = "Lịch sử hành trình",
            subtitle = if (!isLoading && errorMessage == null) {
                "${trips.size} hành trình"
            } else {
                null
            },
            onBack = onBack,
            actions = {
                IconButton(
                    onClick = { reloadKey++ },
                    enabled = !isLoading,
                    modifier = Modifier.size(56.dp)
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

            trips.isEmpty() -> {
                CenterMessage(
                    message = "Chưa có hành trình nào.\nBắt đầu một hành trình ở màn hình chính.",
                    icon = Icons.AutoMirrored.Filled.List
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
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {

                    items(
                        items = trips,
                        key = { trip -> trip.id }
                    ) { trip ->

                        TripHistoryItem(
                            trip = trip,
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


@Composable
private fun TripHistoryItem(
    trip: TripResponse,
    onClick: () -> Unit
) {
    val isOngoing = trip.endedAt == null

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                onClick()
            },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(
                        MaterialTheme.colorScheme.primaryContainer,
                        RoundedCornerShape(14.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.DateRange,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Hành trình #${trip.id}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    if (isOngoing) {
                        Text(
                            text = "Đang diễn ra",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier
                                .background(StatusGood, RoundedCornerShape(50))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                Text(
                    text = formatDateTime(trip.startedAt),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = listOfNotNull(
                        formatDuration(trip.startedAt, trip.endedAt)
                            ?.let { "Thời lượng $it" },
                        trip.distanceKm
                            ?.let { "%.1f km".format(it) }
                    ).joinToString("  •  ").ifEmpty { "Chưa có số liệu" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}


private fun formatDateTime(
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


/**
 * "1 giờ 05 phút" / "12 phút". Chưa kết thúc hoặc lỗi định dạng -> null.
 */
internal fun formatDuration(
    startedAt: String?,
    endedAt: String?
): String? {
    if (startedAt.isNullOrBlank() || endedAt.isNullOrBlank()) {
        return null
    }

    return try {
        val minutes =
            Duration.between(
                OffsetDateTime.parse(startedAt),
                OffsetDateTime.parse(endedAt)
            ).toMinutes()

        when {
            minutes < 1 -> "dưới 1 phút"
            minutes < 60 -> "$minutes phút"
            else -> "${minutes / 60} giờ %02d phút".format(minutes % 60)
        }

    } catch (e: Exception) {
        null
    }
}
