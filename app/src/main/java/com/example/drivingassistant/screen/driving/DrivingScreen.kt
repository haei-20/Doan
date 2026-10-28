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
import com.example.drivingassistant.detection.DetectionResult
import com.example.drivingassistant.detection.SignLightAnalyzer
import com.example.drivingassistant.detection.TrafficLightColor
import com.example.drivingassistant.detection.TrafficSceneState
import com.example.drivingassistant.detection.TrafficSignCatalog
import com.example.drivingassistant.model.GpsData
import com.example.drivingassistant.model.GpsStatus
import com.example.drivingassistant.model.WarningSeverity
import com.example.drivingassistant.network.RetrofitClient
import com.example.drivingassistant.network.TripEndRequest
import com.example.drivingassistant.network.TripSession
import com.example.drivingassistant.network.WarningSender
import com.example.drivingassistant.service.LocationTracker
import com.example.drivingassistant.service.WarningNotifier
import com.example.drivingassistant.widget.CameraPreview
import com.example.drivingassistant.widget.DetectionOverlay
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

    val warningNotifier = remember {
        WarningNotifier(context.applicationContext)
    }

    // Kết quả AI nhận diện biển báo + đèn giao thông
    var detectionResult by remember {
        mutableStateOf<DetectionResult?>(null)
    }

    var sceneState by remember {
        mutableStateOf(TrafficSceneState())
    }

    var detectionError by remember {
        mutableStateOf<String?>(null)
    }

    val signLightAnalyzer = remember {
        SignLightAnalyzer(
            context = context.applicationContext,

            onResult = { result, state ->
                detectionResult = result
                sceneState = state

                handleTrafficWarnings(
                    state = state,
                    gpsData = gpsData,
                    warningNotifier = warningNotifier,
                    onSendWarning = { warningType, severity, message, confidence, details ->
                        coroutineScope.launch {
                            WarningSender.sendWarning(
                                context = context.applicationContext,
                                warningType = warningType,
                                severity = severity.name,
                                message = message,
                                speedKmh = gpsData.speedKmh.toDouble(),
                                latitude = gpsData.latitude,
                                longitude = gpsData.longitude,
                                confidence = confidence?.toDouble(),
                                details = details
                            )
                        }
                    }
                )
            },

            onError = { message ->
                detectionError = message
            }
        )
    }

    DisposableEffect(signLightAnalyzer) {
        onDispose {
            signLightAnalyzer.close()
            warningNotifier.release()
        }
    }

    Box(
        modifier = modifier.fillMaxSize()
    ) {

        // Camera chiếm toàn bộ màn hình, mỗi khung hình được đưa vào model
        CameraPreview(
            modifier = Modifier.fillMaxSize(),
            analysisExecutor = signLightAnalyzer.executor,
            onFrame = signLightAnalyzer::analyze
        )

        // Khung các biển báo / đèn nhận diện được
        DetectionOverlay(
            result = detectionResult,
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
                text = "Giới hạn: " + (
                        sceneState.speedLimitKmh
                            ?.let { "$it km/h" }
                            ?: "--"
                        )
            )

            detectionResult?.let {
                SmallInfoHud(
                    text = "AI: ${it.inferenceTimeMs} ms"
                )
            }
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
                text = "Biển báo: " + (
                        sceneState.currentSign
                            ?.let { TrafficSignCatalog.displayName(it.label) }
                            ?: "--"
                        )
            )

            SmallInfoHud(
                text = "Đèn GT: " + when (sceneState.lightColor) {
                    TrafficLightColor.RED -> "Đỏ"
                    TrafficLightColor.YELLOW -> "Vàng"
                    TrafficLightColor.GREEN -> "Xanh"
                    null -> "--"
                }
            )
        }

        // Lỗi nạp model nhận diện
        detectionError?.let { message ->
            WarningHud(
                text = message,
                modifier = Modifier
                    .align(Alignment.Center)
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


// Đang thấy đèn đỏ mà xe vẫn chạy nhanh hơn mức này -> cảnh báo nguy hiểm
private const val RED_LIGHT_SPEED_KMH = 15f

// Cho phép vượt giới hạn một chút vì GPS có sai số
private const val OVER_SPEED_TOLERANCE_KMH = 5


/**
 * Đọc thông báo biển báo mới, cảnh báo đèn đỏ và quá tốc độ.
 * WarningNotifier tự chống lặp theo warningKey + cooldown,
 * chỉ gửi backend khi cảnh báo thực sự được phát.
 */
private fun handleTrafficWarnings(
    state: TrafficSceneState,
    gpsData: GpsData,
    warningNotifier: WarningNotifier,
    onSendWarning: (
        warningType: String,
        severity: WarningSeverity,
        message: String,
        confidence: Float?,
        details: Map<String, Any>
    ) -> Unit
) {
    val speedKmh = gpsData.speedKmh

    // 1. Biển báo mới xuất hiện -> đọc tên biển
    state.newSign?.let { sign ->
        warningNotifier.notifyWarning(
            warningKey = "sign_${sign.label}",
            message = TrafficSignCatalog.displayName(sign.label),
            severity = WarningSeverity.ATTENTION,
            cooldownMs = 15_000L
        )
    }

    // 2. Đèn đỏ phía trước mà xe chưa giảm tốc
    if (
        state.lightColor == TrafficLightColor.RED &&
        speedKmh >= RED_LIGHT_SPEED_KMH
    ) {
        val message = "Đèn đỏ phía trước, hãy giảm tốc độ"

        val played =
            warningNotifier.notifyWarning(
                warningKey = "red_light",
                message = message,
                severity = WarningSeverity.DANGER,
                cooldownMs = 8_000L
            )

        if (played) {
            onSendWarning(
                "RED_LIGHT",
                WarningSeverity.DANGER,
                message,
                null,
                mapOf("light_color" to "red")
            )
        }
    }

    // 3. Chạy quá tốc độ theo biển giới hạn gần nhất
    val speedLimit = state.speedLimitKmh

    if (
        speedLimit != null &&
        speedKmh > speedLimit + OVER_SPEED_TOLERANCE_KMH
    ) {
        val message = "Bạn đang chạy quá tốc độ cho phép $speedLimit km/h"

        val played =
            warningNotifier.notifyWarning(
                warningKey = "over_speed",
                message = message,
                severity = WarningSeverity.ATTENTION,
                cooldownMs = 15_000L
            )

        if (played) {
            onSendWarning(
                "OVER_SPEED",
                WarningSeverity.ATTENTION,
                message,
                state.currentSign
                    ?.takeIf { TrafficSignCatalog.speedLimitKmh(it.label) != null }
                    ?.confidence,
                mapOf(
                    "speed_limit_kmh" to speedLimit,
                    "speed_kmh" to speedKmh
                )
            )
        }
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