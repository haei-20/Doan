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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

@Composable
fun HomeScreen(
    onStartTrip: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {

    val context = LocalContext.current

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
            onClick = onStartTrip,
            enabled = hasCameraPermission && hasLocationPermission
        ) {
            Text("Bắt đầu hành trình")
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