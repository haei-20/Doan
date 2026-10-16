package com.example.drivingassistant.screen.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.drivingassistant.network.RetrofitClient
import com.example.drivingassistant.network.TripDetailResponse
import com.example.drivingassistant.network.WarningResponse
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

@Composable
fun TripDetailScreen(
    tripId: Long,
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

    LaunchedEffect(tripId) {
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
                )

        } catch (e: Exception) {
            errorMessage =
                "Không thể tải chi tiết hành trình"

        } finally {
            isLoading = false
        }
    }

    when {
        isLoading -> {
            Column(
                modifier = modifier.fillMaxSize(),
                verticalArrangement =
                    Arrangement.Center,
                horizontalAlignment =
                    Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator()
            }
        }

        errorMessage != null -> {
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .padding(24.dp)
            ) {
                Text(
                    text = errorMessage!!
                )
            }
        }

        trip != null -> {
            TripDetailContent(
                trip = trip!!,
                warnings = warnings,
                modifier = modifier
            )
        }
    }
}


@Composable
private fun TripDetailContent(
    trip: TripDetailResponse,
    warnings: List<WarningResponse>,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement =
            Arrangement.spacedBy(12.dp)
    ) {

        item {
            Text(
                text = "Chi tiết hành trình #${trip.id}",
                style = MaterialTheme.typography.headlineSmall
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement =
                        Arrangement.spacedBy(8.dp)
                ) {

                    Text(
                        text =
                            "Bắt đầu: ${formatTripDateTime(trip.startedAt)}"
                    )

                    Text(
                        text =
                            "Kết thúc: ${formatTripDateTime(trip.endedAt)}"
                    )

                    Text(
                        text =
                            "Quãng đường: ${formatNumber(trip.distanceKm)} km"
                    )

                    Text(
                        text =
                            "Tốc độ trung bình: ${formatNumber(trip.averageSpeedKmh)} km/h"
                    )

                    Text(
                        text =
                            "Tốc độ cao nhất: ${formatNumber(trip.maxSpeedKmh)} km/h"
                    )
                }
            }
        }

        item {
            Text(
                text = "Cảnh báo",
                style = MaterialTheme.typography.titleLarge
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement =
                        Arrangement.spacedBy(6.dp)
                ) {

                    Text(
                        text =
                            "Tổng số: ${trip.totalWarnings}"
                    )

                    Text(
                        text =
                            "Chú ý: ${trip.attentionWarnings}"
                    )

                    Text(
                        text =
                            "Nguy hiểm: ${trip.dangerWarnings}"
                    )
                }
            }
        }

        if (warnings.isEmpty()) {
            item {
                Text(
                    text =
                        "Hành trình này chưa có cảnh báo."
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
}


@Composable
private fun WarningItem(
    warning: WarningResponse
) {
    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement =
                Arrangement.spacedBy(6.dp)
        ) {

            Text(
                text = warning.warningType,
                style = MaterialTheme.typography.titleMedium
            )

            Text(
                text =
                    "Mức độ: ${warning.severity}"
            )

            if (!warning.message.isNullOrBlank()) {
                Text(
                    text = warning.message
                )
            }

            warning.speedKmh?.let { speed ->
                Text(
                    text =
                        "Tốc độ: ${formatNumber(speed)} km/h"
                )
            }

            Text(
                text =
                    "Thời gian: ${formatTripDateTime(warning.occurredAt)}"
            )
        }
    }
}


private fun formatNumber(
    value: Double?
): String {
    return if (value == null) {
        "--"
    } else {
        String.format("%.2f", value)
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
                "dd/MM/yyyy HH:mm:ss"
            )
        )

    } catch (e: Exception) {
        value
    }
}