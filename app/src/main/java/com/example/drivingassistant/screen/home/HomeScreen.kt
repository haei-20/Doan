package com.example.drivingassistant.screen.home

import com.example.drivingassistant.ui.APP_NAME
import com.example.drivingassistant.ui.theme.dangerText
import com.example.drivingassistant.ui.theme.SignBlue
import com.example.drivingassistant.data.local.TripStore
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.mutableIntStateOf
import com.example.drivingassistant.ui.theme.CardShape
import com.example.drivingassistant.ui.theme.ControlShape
import android.Manifest
import android.os.Build
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.drivingassistant.data.local.AppSettings
import com.example.drivingassistant.data.local.AuthSession
import com.example.drivingassistant.model.GpsData
import com.example.drivingassistant.network.RetrofitClient
import com.example.drivingassistant.network.TripCreateRequest
import com.example.drivingassistant.network.TripResponse
import com.example.drivingassistant.network.TripSession
import com.example.drivingassistant.screen.history.tripSubtitle
import com.example.drivingassistant.screen.history.tripTitle
import com.example.drivingassistant.service.LocationTracker
import com.example.drivingassistant.ui.components.SectionTitle
import com.example.drivingassistant.ui.components.TripRow
import com.example.drivingassistant.ui.components.isWideLayout
import com.example.drivingassistant.ui.theme.BrandBlue
import com.example.drivingassistant.ui.theme.StatusDanger
import com.example.drivingassistant.service.TripTracking
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException
import com.example.drivingassistant.network.toUserMessage
import java.time.LocalTime
import java.time.OffsetDateTime

// Thông báo (Android 13+) chỉ để hiện "Đang ghi hành trình" khi chạy nền,
// từ chối vẫn lái được nên không bắt buộc
private val requiredPermissions =
    listOfNotNull(
        Manifest.permission.CAMERA,
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION,
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.POST_NOTIFICATIONS
        } else {
            null
        }
    ).toTypedArray()

@Composable
fun HomeScreen(
    onStartTrip: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenTrip: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCalibration: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    fun hasPermissions(): Boolean {
        val camera =
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED

        val location =
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED ||
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED

        return camera && location
    }

    var hasAllPermissions by remember {
        mutableStateOf(hasPermissions())
    }

    // Lấy vị trí sẵn để gửi điểm bắt đầu hành trình
    val locationTracker = remember {
        LocationTracker(context.applicationContext)
    }

    var gpsData by remember {
        mutableStateOf(GpsData())
    }

    DisposableEffect(locationTracker, hasAllPermissions) {
        if (hasAllPermissions) {
            locationTracker.start { newGpsData ->
                gpsData = newGpsData
            }
        }

        onDispose {
            locationTracker.stop()
        }
    }

    // Hành trình vẫn đang chạy (vd. mở lại app từ thông báo) -> quay lại màn lái xe
    LaunchedEffect(Unit) {
        if (TripTracking.isRunning) {
            onStartTrip()
        }
    }

    var isStartingTrip by remember {
        mutableStateOf(false)
    }

    var errorMessage by remember {
        mutableStateOf<String?>(null)
    }

    fun startTrip() {
        coroutineScope.launch {

            isStartingTrip = true
            errorMessage = null

            val startedAt = OffsetDateTime.now().toString()

            // Hành trình ghi lại của xe đang chọn, để Lịch sử lọc theo xe
            val vehicle = AppSettings.activeVehicle

            // Điện thoại này: Lịch sử trên máy khác hiện "tên xe (tên máy)"
            val deviceId = AppSettings.deviceId
            val deviceName = AppSettings.deviceName

            try {
                val trip =
                    RetrofitClient.api.createTrip(
                        TripCreateRequest(
                            startedAt = startedAt,
                            startLatitude = gpsData.latitude,
                            startLongitude = gpsData.longitude,
                            vehicleId = vehicle?.id,
                            vehicleName = vehicle?.name,
                            deviceId = deviceId,
                            deviceName = deviceName
                        )
                    )

                TripSession.startTrip(
                    serverId = trip.id,
                    startedAt = startedAt,
                    startLatitude = gpsData.latitude,
                    startLongitude = gpsData.longitude,
                    vehicleId = vehicle?.id,
                    vehicleName = vehicle?.name,
                    deviceId = deviceId,
                    deviceName = deviceName
                )

                onStartTrip()

            } catch (e: HttpException) {
                // Máy chủ trả lỗi (401 thì app tự về màn Đăng nhập)
                errorMessage = e.toUserMessage()

            } catch (e: IOException) {
                // Mất mạng: vẫn cho lái, hành trình lưu trong máy
                // và tự gửi lên máy chủ khi có mạng
                TripSession.startTrip(
                    serverId = null,
                    startedAt = startedAt,
                    startLatitude = gpsData.latitude,
                    startLongitude = gpsData.longitude,
                    vehicleId = vehicle?.id,
                    vehicleName = vehicle?.name,
                    deviceId = deviceId,
                    deviceName = deviceName
                )

                onStartTrip()

            } catch (e: CancellationException) {
                throw e

            } catch (e: Exception) {
                errorMessage = e.toUserMessage()

            } finally {
                isStartingTrip = false
            }
        }
    }

    // Cấp quyền xong thì bắt đầu luôn, không bắt người dùng bấm lại
    val permissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestMultiplePermissions()
        ) {
            hasAllPermissions = hasPermissions()

            if (hasAllPermissions) {
                startTrip()
            } else {
                errorMessage =
                    "Ứng dụng cần quyền Camera và Vị trí để nhận diện biển báo và đo tốc độ."
            }
        }

    fun onStartClick() {
        if (hasAllPermissions) {
            startTrip()
        } else {
            permissionLauncher.launch(requiredPermissions)
        }
    }

    // Hành trình gần đây. Lỗi mạng thì báo và cho thử lại, không ẩn đi
    var recentTrips by remember {
        mutableStateOf<List<TripResponse>?>(null)
    }

    var recentTripsFailed by remember {
        mutableStateOf(false)
    }

    var recentTripsReload by remember {
        mutableIntStateOf(0)
    }

    LaunchedEffect(recentTripsReload) {
        recentTripsFailed = false

        try {
            recentTrips = RetrofitClient.api
                .getTrips()
                .sortedByDescending { it.startedAt }
                .take(3)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            recentTripsFailed = true
        }
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize()
    ) {

        val hero: @Composable (Modifier) -> Unit = { heroModifier ->
            StartCard(
                isStartingTrip = isStartingTrip,
                errorMessage = errorMessage,
                vehicleName = AppSettings.activeVehicle?.name,
                onStart = ::onStartClick,
                modifier = heroModifier
            )
        }

        val vehicles: @Composable (Modifier) -> Unit = { vehiclesModifier ->
            VehicleSection(
                onCalibrate = onOpenCalibration,
                modifier = vehiclesModifier
            )
        }

        val recent: @Composable (Modifier) -> Unit = { recentModifier ->
            RecentTrips(
                trips = recentTrips,
                failed = recentTripsFailed,
                pendingCount = TripStore.pending().size,
                onRetry = { recentTripsReload++ },
                onOpenTrip = onOpenTrip,
                onOpenHistory = onOpenHistory,
                modifier = recentModifier
            )
        }

        if (isWideLayout(maxWidth, maxHeight)) {

            // Màn hình ngang / ô tô: trái = bắt đầu, phải = hành trình gần đây
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 16.dp)
            ) {
                HomeHeader(onOpenSettings = onOpenSettings)

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        hero(Modifier.fillMaxWidth())
                        vehicles(Modifier.fillMaxWidth())
                    }

                    recent(
                        Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                    )
                }
            }

        } else {

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier.widthIn(max = 560.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    HomeHeader(onOpenSettings = onOpenSettings)
                    hero(Modifier.fillMaxWidth())
                    vehicles(Modifier.fillMaxWidth())
                    recent(Modifier.fillMaxWidth())
                }
            }
        }
    }
}


@Composable
private fun HomeHeader(
    onOpenSettings: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f)
        ) {
            val firstName =
                AuthSession.user?.fullName?.trim()?.split(" ")?.lastOrNull()

            Text(
                text = if (firstName.isNullOrBlank()) greeting() else "${greeting()}, $firstName",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = APP_NAME,
                style = MaterialTheme.typography.headlineMedium
            )
        }

        IconButton(
            onClick = onOpenSettings,
            modifier = Modifier
                .size(48.dp)
                .clip(ControlShape)
                .background(MaterialTheme.colorScheme.surface)
        ) {
            Icon(
                imageVector = Icons.Filled.Settings,
                contentDescription = "Cài đặt"
            )
        }
    }
}


/**
 * Thẻ chính: lời nhắc + nút Bắt đầu hành trình.
 */
@Composable
private fun StartCard(
    isStartingTrip: Boolean,
    errorMessage: String?,
    vehicleName: String?,
    onStart: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CardShape)
                .background(SignBlue)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Sẵn sàng lên đường",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White
                )

                Text(
                    text = "Đặt điện thoại cố định trên giá, camera sau hướng về phía trước xe.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White
                )

                Text(
                    text = if (vehicleName != null) {
                        "Xe: $vehicleName"
                    } else {
                        "Chưa chọn xe, đang dùng thông số mặc định"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
            }

            Button(
                onClick = onStart,
                enabled = !isStartingTrip,
                shape = ControlShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = BrandBlue,
                    disabledContainerColor = Color.White,
                    disabledContentColor = BrandBlue
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
            ) {
                if (isStartingTrip) {
                    CircularProgressIndicator(
                        color = BrandBlue,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(22.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Text(
                    text = if (isStartingTrip) "Đang chuẩn bị..." else "Bắt đầu hành trình",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
        }

        if (errorMessage != null) {
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = dangerText(),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}


@Composable
private fun RecentTrips(
    trips: List<TripResponse>?,
    failed: Boolean,
    pendingCount: Int,
    onRetry: () -> Unit,
    onOpenTrip: (Long) -> Unit,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionTitle(
                text = "Hành trình gần đây",
                modifier = Modifier.weight(1f)
            )

            TextButton(onClick = onOpenHistory) {
                Text("Xem tất cả")
            }
        }

        // Hành trình kết thúc lúc mất mạng nằm trong máy, chưa có trên máy chủ
        if (pendingCount > 0) {
            Text(
                text = "$pendingCount hành trình đã lưu trên máy, sẽ tự gửi lên khi có mạng.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        when {
            failed && trips == null -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CardShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 8.dp)
                ) {
                    Text(
                        text = "Chưa tải được hành trình. Kiểm tra kết nối mạng rồi thử lại.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    TextButton(
                        onClick = onRetry,
                        contentPadding = PaddingValues(horizontal = 0.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Thử lại")
                    }
                }
            }

            // Đang tải lần đầu
            trips == null -> Unit

            trips.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CardShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(20.dp)
                ) {
                    Text(
                        text = "Chưa có hành trình nào. Các chuyến đi sẽ được lưu lại tại đây.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            else -> {
                trips.forEach { trip ->
                    TripRow(
                        title = tripTitle(trip, withDay = true),
                        subtitle = tripSubtitle(trip),
                        icon = Icons.Filled.DateRange,
                        onClick = { onOpenTrip(trip.id) }
                    )
                }
            }
        }
    }
}


private fun greeting(): String {
    val hour = LocalTime.now().hour

    return when (hour) {
        in 5..10 -> "Chào buổi sáng"
        in 11..13 -> "Chào buổi trưa"
        in 14..17 -> "Chào buổi chiều"
        else -> "Chào buổi tối"
    }
}
