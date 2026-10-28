package com.example.drivingassistant.screen.home

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.drivingassistant.model.GpsData
import com.example.drivingassistant.network.RetrofitClient
import com.example.drivingassistant.network.TripCreateRequest
import com.example.drivingassistant.network.TripSession
import com.example.drivingassistant.service.LocationTracker
import com.example.drivingassistant.ui.components.SectionCard
import com.example.drivingassistant.ui.components.StatusRow
import com.example.drivingassistant.ui.components.isWideLayout
import com.example.drivingassistant.ui.theme.StatusAttention
import com.example.drivingassistant.ui.theme.StatusDanger
import com.example.drivingassistant.ui.theme.StatusGood
import com.example.drivingassistant.ui.theme.StatusIdle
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

    // null = đang kiểm tra, true = kết nối được, false = lỗi
    var backendOk by remember {
        mutableStateOf<Boolean?>(null)
    }

    // Tăng số này để kiểm tra lại backend
    var backendCheckKey by remember {
        mutableIntStateOf(0)
    }

    LaunchedEffect(backendCheckKey) {
        backendOk = null

        backendOk = try {
            RetrofitClient.api.getHealth().status == "ok"
        } catch (e: Exception) {
            false
        }
    }

    val coroutineScope = rememberCoroutineScope()

    var isStartingTrip by remember {
        mutableStateOf(false)
    }

    var startTripError by remember {
        mutableStateOf<String?>(null)
    }

    val hasAllPermissions =
        hasCameraPermission && hasLocationPermission

    val hasGpsFix =
        gpsData.latitude != null &&
                gpsData.longitude != null

    val canStartTrip =
        hasAllPermissions && hasGpsFix && !isStartingTrip

    // Giải thích vì sao chưa bấm được "Bắt đầu"
    val startHint = when {
        !hasAllPermissions -> "Cần cấp quyền Camera và Vị trí để bắt đầu"
        !hasGpsFix -> "Đang xác định vị trí GPS..."
        backendOk == false -> "Chưa kết nối được backend, hãy kiểm tra mạng"
        else -> "Sẵn sàng. Đặt điện thoại cố định, camera hướng ra phía trước."
    }

    fun requestPermissions() {
        permissionLauncher.launch(
            arrayOf(
                Manifest.permission.CAMERA,
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    fun startTrip() {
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
                    "Không thể tạo hành trình. Kiểm tra kết nối backend."

            } finally {
                isStartingTrip = false
            }
        }
    }

    val startPanel: @Composable (Modifier) -> Unit = { panelModifier ->
        StartPanel(
            canStartTrip = canStartTrip,
            isStartingTrip = isStartingTrip,
            hasAllPermissions = hasAllPermissions,
            startHint = startHint,
            startTripError = startTripError,
            onStartTrip = ::startTrip,
            onRequestPermissions = ::requestPermissions,
            onOpenHistory = onOpenHistory,
            onOpenSettings = onOpenSettings,
            modifier = panelModifier
        )
    }

    val statusPanel: @Composable (Modifier) -> Unit = { panelModifier ->
        StatusPanel(
            backendOk = backendOk,
            hasGpsFix = hasGpsFix,
            hasCameraPermission = hasCameraPermission,
            hasLocationPermission = hasLocationPermission,
            onRetryBackend = { backendCheckKey++ },
            modifier = panelModifier
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {

        if (isWideLayout(maxWidth, maxHeight)) {

            // Màn hình ngang / ô tô: trái = hành động, phải = trạng thái
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1.1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    AppTitle()
                    startPanel(Modifier.fillMaxWidth())
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                ) {
                    statusPanel(Modifier.fillMaxWidth())
                }
            }

        } else {

            // Màn hình dọc: 1 cột, căn giữa, giới hạn chiều rộng
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Column(
                    modifier = Modifier.widthIn(max = 560.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    AppTitle()
                    statusPanel(Modifier.fillMaxWidth())
                    startPanel(Modifier.fillMaxWidth())
                }
            }
        }
    }
}


@Composable
private fun AppTitle() {
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "Driving Assistant",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Black
        )

        Text(
            text = "Nhận diện biển báo, đèn giao thông và cảnh báo khi lái xe",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}


@Composable
private fun StatusPanel(
    backendOk: Boolean?,
    hasGpsFix: Boolean,
    hasCameraPermission: Boolean,
    hasLocationPermission: Boolean,
    onRetryBackend: () -> Unit,
    modifier: Modifier = Modifier
) {
    SectionCard(
        title = "Trạng thái hệ thống",
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusRow(
                icon = Icons.Filled.Build,
                label = "Backend",
                value = when (backendOk) {
                    null -> "Đang kiểm tra"
                    true -> "Đã kết nối"
                    false -> "Mất kết nối"
                },
                color = when (backendOk) {
                    null -> StatusIdle
                    true -> StatusGood
                    false -> StatusDanger
                },
                modifier = Modifier.weight(1f)
            )

            if (backendOk == null) {
                Box(
                    modifier = Modifier.size(48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                }
            } else {
                IconButton(
                    onClick = onRetryBackend,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Kiểm tra lại backend"
                    )
                }
            }
        }

        StatusRow(
            icon = Icons.Filled.LocationOn,
            label = "Vị trí GPS",
            value = if (hasGpsFix) "Đã xác định" else "Đang tìm...",
            color = if (hasGpsFix) StatusGood else StatusAttention
        )

        StatusRow(
            icon = Icons.Filled.Lock,
            label = "Quyền Camera",
            value = if (hasCameraPermission) "Đã cấp" else "Chưa cấp",
            color = if (hasCameraPermission) StatusGood else StatusDanger
        )

        StatusRow(
            icon = Icons.Filled.Place,
            label = "Quyền Vị trí",
            value = if (hasLocationPermission) "Đã cấp" else "Chưa cấp",
            color = if (hasLocationPermission) StatusGood else StatusDanger
        )
    }
}


@Composable
private fun StartPanel(
    canStartTrip: Boolean,
    isStartingTrip: Boolean,
    hasAllPermissions: Boolean,
    startHint: String,
    startTripError: String?,
    onStartTrip: () -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {

        if (!hasAllPermissions) {
            OutlinedButton(
                onClick = onRequestPermissions,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null
                )

                Text(
                    text = "  Cấp quyền Camera & GPS",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Nút chính, to nhất màn hình
        Button(
            onClick = onStartTrip,
            enabled = canStartTrip,
            shape = RoundedCornerShape(22.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 76.dp)
        ) {
            if (isStartingTrip) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(26.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(32.dp)
                )
            }

            Text(
                text = if (isStartingTrip) "  Đang bắt đầu..." else "  Bắt đầu hành trình",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Text(
            text = startTripError ?: startHint,
            style = MaterialTheme.typography.bodyMedium,
            color = if (startTripError != null) {
                StatusDanger
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            MenuTile(
                icon = Icons.AutoMirrored.Filled.List,
                title = "Lịch sử",
                subtitle = "Các hành trình đã đi",
                onClick = onOpenHistory,
                modifier = Modifier.weight(1f)
            )

            MenuTile(
                icon = Icons.Filled.Settings,
                title = "Cài đặt",
                subtitle = "Giao diện, cảnh báo",
                onClick = onOpenSettings,
                modifier = Modifier.weight(1f)
            )
        }
    }
}


@Composable
private fun MenuTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .heightIn(min = 110.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(
                MaterialTheme.colorScheme.surface,
                RoundedCornerShape(20.dp)
            )
            .clickable(onClick = onClick)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(
                    MaterialTheme.colorScheme.primaryContainer,
                    RoundedCornerShape(12.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }

        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
