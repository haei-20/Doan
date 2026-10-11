package com.example.drivingassistant.screen.driving

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.drivingassistant.model.GpsData
import com.example.drivingassistant.model.GpsStatus
import com.example.drivingassistant.service.LocationTracker
import com.example.drivingassistant.widget.CameraPreview

@Composable
fun DrivingScreen(
    onEndTrip: () -> Unit,
    modifier: Modifier = Modifier
) {

    val context = LocalContext.current

    val locationTracker = remember {
        LocationTracker(
            context.applicationContext
        )
    }

    var gpsData by remember {
        mutableStateOf(GpsData())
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

        CameraPreview(
            modifier = Modifier.fillMaxSize()
        )

        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(16.dp)
                .background(
                    color = Color.Black.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(12.dp)
                )
                .padding(12.dp),
            verticalArrangement =
                Arrangement.spacedBy(4.dp)
        ) {

            Text(
                text = "Tốc độ: ${gpsData.speedKmh.toInt()} km/h",
                color = Color.White
            )

            Text(
                text = "GPS: ${gpsStatusText(gpsData.status)}",
                color = Color.White
            )

            gpsData.accuracyMeters?.let { accuracy ->
                Text(
                    text = "Độ chính xác: ${accuracy.toInt()} m",
                    color = Color.White
                )
            }
        }

        Button(
            onClick = onEndTrip,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(24.dp)
        ) {
            Text("Kết thúc hành trình")
        }
    }
}

private fun gpsStatusText(
    status: GpsStatus
): String {

    return when (status) {

        GpsStatus.WAITING ->
            "Đang chờ tín hiệu"

        GpsStatus.GOOD ->
            "Tốt"

        GpsStatus.WEAK ->
            "Yếu"

        GpsStatus.NO_PERMISSION ->
            "Không có quyền"
    }
}