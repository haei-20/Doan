package com.example.drivingassistant.screen.home

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.drivingassistant.model.GpsData
import com.example.drivingassistant.network.RetrofitClient
import com.example.drivingassistant.network.TripCreateRequest
import com.example.drivingassistant.network.TripSession
import com.example.drivingassistant.service.LocationTracker
import kotlinx.coroutines.launch
import java.time.OffsetDateTime

@Composable
fun HomeScreen(
    onStartTrip: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val locationTracker = remember {
        LocationTracker(context.applicationContext)
    }

    var gpsData by remember {
        mutableStateOf(GpsData())
    }

    fun cameraPermissionGranted(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun locationPermissionGranted(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
    }

    var hasCameraPermission by remember {
        mutableStateOf(cameraPermissionGranted())
    }

    var hasLocationPermission by remember {
        mutableStateOf(locationPermissionGranted())
    }

    val permissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestMultiplePermissions()
        ) {
            hasCameraPermission = cameraPermissionGranted()
            hasLocationPermission = locationPermissionGranted()
        }

    /*
     * Bắt đầu lấy GPS ngay tại HomeScreen.
     * Khi rời HomeScreen thì tự dừng LocationTracker.
     */
    DisposableEffect(
        locationTracker,
        hasLocationPermission
    ) {
        if (hasLocationPermission) {
            locationTracker.start { newGpsData ->
                gpsData = newGpsData
            }
        }

        onDispose {
            locationTracker.stop()
        }
    }

    var backendStatus by remember {
        mutableStateOf("Đang kiểm tra backend...")
    }

    LaunchedEffect(Unit) {
        backendStatus = try {
            val response = RetrofitClient.api.getHealth()

            if (response.status == "ok") {
                "Backend: Đã kết nối"
            } else {
                "Backend: Có lỗi"
            }
        } catch (e: Exception) {
            "Backend: Mất kết nối"
        }
    }

    val coroutineScope = rememberCoroutineScope()

    var isStartingTrip by remember {
        mutableStateOf(false)
    }

    var startTripError by remember {
        mutableStateOf<String?>(null)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {

        Text(
            text = "Driving Assistant"
        )

        Text(
            text = backendStatus
        )

        Text(
            text = if (
                gpsData.latitude != null &&
                gpsData.longitude != null
            ) {
                "GPS bắt đầu: Đã xác định vị trí"
            } else {
                "GPS bắt đầu: Đang lấy vị trí..."
            }
        )

        Text(
            text = if (hasCameraPermission) {
                "Quyền Camera: Đã cấp"
            } else {
                "Quyền Camera: Chưa cấp"
            }
        )

        Text(
            text = if (hasLocationPermission) {
                "Quyền Vị trí: Đã cấp"
            } else {
                "Quyền Vị trí: Chưa cấp"
            }
        )

        Button(
            onClick = {
                permissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.CAMERA,
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            }
        ) {
            Text("Cấp quyền Camera & GPS")
        }

        Button(
            onClick = {
                coroutineScope.launch {

                    isStartingTrip = true
                    startTripError = null

                    try {
                        val trip =
                            RetrofitClient.api.createTrip(
                                TripCreateRequest(
                                    startedAt =
                                        OffsetDateTime.now().toString(),

                                    startLatitude =
                                        gpsData.latitude,

                                    startLongitude =
                                        gpsData.longitude
                                )
                            )

                        TripSession.startTrip(
                            trip.id
                        )

                        onStartTrip()

                    } catch (e: Exception) {
                        startTripError =
                            "Không thể tạo hành trình"

                    } finally {
                        isStartingTrip = false
                    }
                }
            },

            enabled =
                hasCameraPermission &&
                        hasLocationPermission &&
                        gpsData.latitude != null &&
                        gpsData.longitude != null &&
                        !isStartingTrip
        ) {
            Text(
                text = if (isStartingTrip) {
                    "Đang bắt đầu..."
                } else {
                    "Bắt đầu hành trình"
                }
            )
        }

        startTripError?.let { message ->
            Text(
                text = message
            )
        }

        Button(
            onClick = onOpenHistory
        ) {
            Text("Lịch sử hành trình")
        }

        Button(
            onClick = onOpenSettings
        ) {
            Text("Cài đặt")
        }
    }
}