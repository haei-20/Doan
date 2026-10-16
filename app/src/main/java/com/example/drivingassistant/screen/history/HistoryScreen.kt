package com.example.drivingassistant.screen.history

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.example.drivingassistant.network.TripResponse
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

@Composable
fun HistoryScreen(
    onTripClick: (Long) -> Unit,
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

    LaunchedEffect(Unit) {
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
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {

        Text(
            text = "Lịch sử hành trình",
            style = MaterialTheme.typography.headlineSmall
        )

        when {
            isLoading -> {
                CircularProgressIndicator(
                    modifier = Modifier.align(
                        Alignment.CenterHorizontally
                    )
                )
            }

            errorMessage != null -> {
                Text(
                    text = errorMessage!!
                )
            }

            trips.isEmpty() -> {
                Text(
                    text = "Chưa có dữ liệu hành trình."
                )
            }

            else -> {
                LazyColumn(
                    verticalArrangement =
                        Arrangement.spacedBy(12.dp)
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
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                onClick()
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement =
                Arrangement.spacedBy(6.dp)
        ) {

            Text(
                text = "Hành trình #${trip.id}",
                style = MaterialTheme.typography.titleMedium
            )

            Text(
                text =
                    "Bắt đầu: ${formatDateTime(trip.startedAt)}"
            )

            Text(
                text = if (trip.endedAt != null) {
                    "Kết thúc: ${formatDateTime(trip.endedAt)}"
                } else {
                    "Kết thúc: Đang diễn ra"
                }
            )

            Text(
                text = if (trip.distanceKm != null) {
                    "Quãng đường: ${trip.distanceKm} km"
                } else {
                    "Quãng đường: --"
                }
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
                "dd/MM/yyyy HH:mm:ss"
            )
        )

    } catch (e: Exception) {
        value
    }
}