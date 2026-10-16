package com.example.drivingassistant.screen.driving

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.drivingassistant.model.GpsData
import com.example.drivingassistant.model.GpsStatus
import com.example.drivingassistant.network.RetrofitClient
import com.example.drivingassistant.network.TripEndRequest
import com.example.drivingassistant.network.TripSession
import com.example.drivingassistant.service.LocationTracker
import com.example.drivingassistant.widget.CameraPreview
import kotlinx.coroutines.launch
import java.time.OffsetDateTime

@Composable
fun DrivingScreen(
    onEndTrip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val locationTracker = remember {
        LocationTracker(context.applicationContext)
    }

    var gpsData by remember {
        mutableStateOf(GpsData())
    }

    val coroutineScope = rememberCoroutineScope()

    var isEndingTrip by remember {
        mutableStateOf(false)
    }

    var endTripError by remember {
        mutableStateOf<String?>(null)
    }

    DisposableEffect(locationTracker) {
        locationTracker.start { newGpsData ->
            gpsData = newGpsData
        }

        onDispose {
            locationTracker.stop()
        }
    }

    Box(
        modifier = modifier.fillMaxSize()
    ) {

        // Camera chiếm toàn bộ màn hình
        CameraPreview(
            modifier = Modifier.fillMaxSize()
        )

        // Tốc độ - góc trên trái
        SpeedHud(
            speed = gpsData.speedKmh.toInt(),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(16.dp)
        )

        // GPS + giới hạn tốc độ - góc trên phải
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.End
        ) {
            SmallInfoHud(
                text = "GPS: ${gpsStatusText(gpsData.status)}"
            )

            SmallInfoHud(
                text = "Giới hạn: --"
            )
        }

        // Cảnh báo trạng thái GPS
        if (
            gpsData.status == GpsStatus.WEAK ||
            gpsData.status == GpsStatus.WAITING ||
            gpsData.status == GpsStatus.NO_PERMISSION
        ) {
            WarningHud(
                text = when (gpsData.status) {
                    GpsStatus.WEAK -> "GPS yếu"
                    GpsStatus.WAITING -> "Đang chờ GPS"
                    GpsStatus.NO_PERMISSION -> "Không có quyền GPS"
                    else -> ""
                },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 90.dp)
            )
        }

        // Thông tin AI
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 88.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SmallInfoHud(
                text = "Biển báo: --"
            )

            SmallInfoHud(
                text = "Đèn GT: --"
            )
        }

        // Hiển thị lỗi nếu kết thúc hành trình thất bại
        endTripError?.let { message ->
            WarningHud(
                text = message,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 72.dp)
            )
        }

        // Nút kết thúc hành trình
        Button(
            onClick = {
                coroutineScope.launch {

                    isEndingTrip = true
                    endTripError = null

                    try {
                        val tripId = TripSession.currentTripId

                        if (tripId == null) {
                            endTripError =
                                "Không tìm thấy hành trình hiện tại"

                            return@launch
                        }

                        RetrofitClient.api.endTrip(
                            tripId = tripId,
                            request = TripEndRequest(
                                endedAt =
                                    OffsetDateTime.now().toString(),

                                endLatitude =
                                    gpsData.latitude,

                                endLongitude =
                                    gpsData.longitude,

                                distanceKm = null,

                                averageSpeedKmh = null,

                                maxSpeedKmh = null
                            )
                        )

                        TripSession.clear()

                        onEndTrip()

                    } catch (e: Exception) {
                        endTripError =
                            "Không thể kết thúc hành trình"

                    } finally {
                        isEndingTrip = false
                    }
                }
            },

            enabled = !isEndingTrip,

            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 20.dp)
        ) {
            Text(
                text = if (isEndingTrip) {
                    "Đang kết thúc..."
                } else {
                    "Kết thúc hành trình"
                }
            )
        }
    }
}


@Composable
private fun SpeedHud(
    speed: Int,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .size(96.dp)
            .background(
                color = Color.Black.copy(
                    alpha = 0.35f
                ),
                shape = RoundedCornerShape(18.dp)
            ),
        horizontalAlignment =
            Alignment.CenterHorizontally,
        verticalArrangement =
            Arrangement.Center
    ) {
        Text(
            text = speed.toString(),
            color = Color.White,
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = "km/h",
            color = Color.White,
            fontSize = 12.sp
        )
    }
}


@Composable
private fun SmallInfoHud(
    text: String
) {
    Box(
        modifier = Modifier
            .background(
                color = Color.Black.copy(
                    alpha = 0.35f
                ),
                shape = RoundedCornerShape(12.dp)
            )
            .padding(
                horizontal = 10.dp,
                vertical = 6.dp
            )
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}


@Composable
private fun WarningHud(
    text: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(
                color = Color.Black.copy(
                    alpha = 0.45f
                ),
                shape = RoundedCornerShape(14.dp)
            )
            .padding(
                horizontal = 16.dp,
                vertical = 10.dp
            )
    ) {
        Text(
            text = "⚠ $text",
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
    }
}


private fun gpsStatusText(
    status: GpsStatus
): String {
    return when (status) {
        GpsStatus.WAITING -> "Chờ"
        GpsStatus.GOOD -> "Tốt"
        GpsStatus.WEAK -> "Yếu"
        GpsStatus.NO_PERMISSION -> "Lỗi"
    }
}