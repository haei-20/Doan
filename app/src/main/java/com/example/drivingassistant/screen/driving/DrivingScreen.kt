package com.example.drivingassistant.screen.driving

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.example.drivingassistant.detection.CollisionState
import com.example.drivingassistant.detection.DetectionResult
import com.example.drivingassistant.detection.SignLightAnalyzer
import com.example.drivingassistant.detection.TrafficLightColor
import com.example.drivingassistant.detection.TrafficSceneState
import com.example.drivingassistant.detection.TrafficSignCatalog
import com.example.drivingassistant.detection.TtcStatus
import com.example.drivingassistant.model.GpsData
import com.example.drivingassistant.model.GpsStatus
import com.example.drivingassistant.model.WarningSeverity
import com.example.drivingassistant.network.RetrofitClient
import com.example.drivingassistant.network.TripEndRequest
import com.example.drivingassistant.network.TripSession
import com.example.drivingassistant.network.TripSummary
import com.example.drivingassistant.network.WarningSender
import com.example.drivingassistant.service.LocationTracker
import com.example.drivingassistant.service.TripStatsTracker
import com.example.drivingassistant.service.WarningNotifier
import com.example.drivingassistant.ui.theme.StatusAttention
import com.example.drivingassistant.ui.theme.StatusDanger
import com.example.drivingassistant.ui.theme.StatusGood
import com.example.drivingassistant.ui.theme.StatusIdle
import com.example.drivingassistant.widget.CameraPreview
import com.example.drivingassistant.widget.DetectionOverlay
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.OffsetDateTime

/**
 * Cảnh báo đang hiện trên banner.
 * id tăng dần để cùng 1 nội dung phát lại vẫn hẹn giờ ẩn lại từ đầu.
 */
private data class ActiveAlert(
    val id: Long,
    val message: String,
    val severity: WarningSeverity
)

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

    var showEndTripDialog by remember {
        mutableStateOf(false)
    }

    // Quãng đường / tốc độ của hành trình, gửi backend khi kết thúc
    val tripStatsTracker = remember {
        TripStatsTracker(startTimeMs = SystemClock.elapsedRealtime())
    }

    // Số cảnh báo đã phát (đèn đỏ, quá tốc độ, va chạm) trong hành trình này
    var warningCount by remember {
        mutableIntStateOf(0)
    }

    DisposableEffect(locationTracker) {
        locationTracker.start { newGpsData ->
            gpsData = newGpsData

            tripStatsTracker.onLocation(
                latitude = newGpsData.latitude,
                longitude = newGpsData.longitude,
                speedKmh = newGpsData.speedKmh,
                accuracyMeters = newGpsData.accuracyMeters,
                timestampMs = SystemClock.elapsedRealtime()
            )
        }

        onDispose {
            locationTracker.stop()
        }
    }

    // Giữ màn hình luôn sáng trong lúc lái xe
    val view = LocalView.current

    DisposableEffect(view) {
        view.keepScreenOn = true

        onDispose {
            view.keepScreenOn = false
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

    var collisionState by remember {
        mutableStateOf(CollisionState())
    }

    var detectionError by remember {
        mutableStateOf<String?>(null)
    }

    var activeAlert by remember {
        mutableStateOf<ActiveAlert?>(null)
    }

    val signLightAnalyzer = remember {
        SignLightAnalyzer(
            context = context.applicationContext,

            onResult = { result, state, collision ->
                detectionResult = result
                sceneState = state
                collisionState = collision

                val onAlertShown = { message: String, severity: WarningSeverity ->
                    warningCount++

                    activeAlert = ActiveAlert(
                        id = (activeAlert?.id ?: 0L) + 1,
                        message = message,
                        severity = severity
                    )
                }

                val onSendWarning = {
                        warningType: String,
                        severity: WarningSeverity,
                        message: String,
                        confidence: Float?,
                        details: Map<String, Any> ->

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
                    Unit
                }

                handleTrafficWarnings(
                    state = state,
                    gpsData = gpsData,
                    warningNotifier = warningNotifier,
                    onAlertShown = onAlertShown,
                    onSendWarning = onSendWarning
                )

                handleCollisionWarnings(
                    state = collision,
                    gpsData = gpsData,
                    warningNotifier = warningNotifier,
                    onAlertShown = onAlertShown,
                    onSendWarning = onSendWarning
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

    // Banner cảnh báo tự ẩn sau vài giây
    LaunchedEffect(activeAlert?.id) {
        if (activeAlert != null) {
            delay(ALERT_VISIBLE_MS)
            activeAlert = null
        }
    }

    fun endTrip() {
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

                val stats =
                    tripStatsTracker.stats(
                        nowMs = SystemClock.elapsedRealtime()
                    )

                RetrofitClient.api.endTrip(
                    tripId = tripId,
                    request = TripEndRequest(
                        endedAt =
                            OffsetDateTime.now().toString(),

                        endLatitude =
                            gpsData.latitude,

                        endLongitude =
                            gpsData.longitude,

                        distanceKm = stats.distanceKm,

                        averageSpeedKmh = stats.averageSpeedKmh,

                        maxSpeedKmh = stats.maxSpeedKmh
                    )
                )

                TripSession.finishTrip(
                    TripSummary(
                        tripId = tripId,
                        stats = stats,
                        warningCount = warningCount
                    )
                )

                onEndTrip()

            } catch (e: Exception) {
                endTripError =
                    "Không thể kết thúc hành trình"

            } finally {
                isEndingTrip = false
            }
        }
    }

    val speedLimit = sceneState.speedLimitKmh

    val isOverSpeed =
        speedLimit != null &&
                gpsData.speedKmh > speedLimit + OVER_SPEED_TOLERANCE_KMH

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {

        // Màn hình càng lớn (ô tô, tablet) thì HUD càng to
        val minSide = min(maxWidth, maxHeight)

        val scale = when {
            minSide >= 600.dp -> 1.4f
            minSide >= 480.dp -> 1.2f
            else -> 1f
        }

        val isLandscape = maxWidth > maxHeight
        val edge = (16 * scale).dp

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

        // Phủ tối nhẹ trên / dưới để chữ HUD luôn dễ đọc
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.28f)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent)
                    )
                )
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.28f)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f))
                    )
                )
        )

        // ----- Góc trên trái: tốc độ + biển giới hạn -----
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(edge),
            horizontalArrangement = Arrangement.spacedBy((10 * scale).dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SpeedPanel(
                speedKmh = gpsData.speedKmh.toInt(),
                isOverSpeed = isOverSpeed,
                scale = scale
            )

            if (speedLimit != null) {
                SpeedLimitSign(
                    limitKmh = speedLimit,
                    scale = scale
                )
            }
        }

        // ----- Góc trên phải: trạng thái + đèn giao thông -----
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(edge),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy((8 * scale).dp)
        ) {
            HudChip(
                text = "GPS ${gpsStatusText(gpsData.status)}",
                dotColor = gpsStatusColor(gpsData.status),
                scale = scale
            )

            HudChip(
                text = when {
                    detectionError != null -> "AI lỗi"
                    detectionResult == null -> "AI đang khởi động"
                    else -> "AI hoạt động"
                },
                dotColor = when {
                    detectionError != null -> StatusDanger
                    detectionResult == null -> StatusIdle
                    else -> StatusGood
                },
                scale = scale
            )

            collisionChipText(collisionState)?.let { text ->
                HudChip(
                    text = text,
                    dotColor = when (collisionSeverity(collisionState, gpsData.speedKmh)) {
                        WarningSeverity.DANGER -> StatusDanger
                        WarningSeverity.ATTENTION -> StatusAttention
                        null -> StatusGood
                    },
                    scale = scale
                )
            }

            TrafficLightIndicator(
                color = sceneState.lightColor,
                scale = scale
            )
        }

        // ----- Giữa phía trên: banner cảnh báo -----
        // Màn hình dọc thì đẩy xuống dưới hàng tốc độ để không đè lên nhau
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(
                    top = if (isLandscape) edge else (150 * scale).dp,
                    start = if (isLandscape) (260 * scale).dp else edge,
                    end = if (isLandscape) (200 * scale).dp else edge
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy((8 * scale).dp)
        ) {
            AnimatedVisibility(
                visible = activeAlert != null,
                enter = fadeIn() + slideInVertically { -it },
                exit = fadeOut() + slideOutVertically { -it }
            ) {
                activeAlert?.let { alert ->
                    AlertBanner(
                        message = alert.message,
                        severity = alert.severity,
                        scale = scale
                    )
                }
            }

            gpsNoticeText(gpsData.status)?.let { text ->
                HudNotice(
                    text = text,
                    scale = scale
                )
            }

            detectionError?.let { message ->
                HudNotice(
                    text = message,
                    scale = scale,
                    color = StatusDanger
                )
            }
        }

        // ----- Hàng dưới: biển báo đang thấy + nút kết thúc -----
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(edge),
            verticalArrangement = Arrangement.spacedBy((8 * scale).dp)
        ) {
            endTripError?.let { message ->
                HudNotice(
                    text = message,
                    scale = scale,
                    color = StatusDanger,
                    modifier = Modifier.align(Alignment.End)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom
            ) {
                // Phần còn lại bên trái nút kết thúc dành cho thẻ biển báo
                Box(
                    modifier = Modifier.weight(1f)
                ) {
                    val sign = sceneState.currentSign

                    if (sign != null) {
                        CurrentSignCard(
                            code = TrafficSignCatalog.signCode(sign.label),
                            name = TrafficSignCatalog.displayName(sign.label),
                            scale = scale,
                            modifier = Modifier.widthIn(max = (420 * scale).dp)
                        )
                    }
                }

                Spacer(
                    modifier = Modifier.width((12 * scale).dp)
                )

                Button(
                    onClick = { showEndTripDialog = true },
                    enabled = !isEndingTrip,
                    shape = RoundedCornerShape((18 * scale).dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StatusDanger,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.heightIn(min = (56 * scale).dp)
                ) {
                    if (isEndingTrip) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size((20 * scale).dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = null,
                            modifier = Modifier.size((22 * scale).dp)
                        )
                    }

                    Text(
                        text = if (isEndingTrip) " Đang kết thúc..." else " Kết thúc",
                        fontSize = (16 * scale).sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    // Hỏi lại trước khi kết thúc để tránh bấm nhầm khi đang lái
    if (showEndTripDialog) {
        AlertDialog(
            onDismissRequest = { showEndTripDialog = false },
            title = { Text("Kết thúc hành trình?") },
            text = { Text("Dữ liệu hành trình sẽ được lưu lại trên hệ thống.") },
            confirmButton = {
                Button(
                    onClick = {
                        showEndTripDialog = false
                        endTrip()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StatusDanger,
                        contentColor = Color.White
                    )
                ) {
                    Text("Kết thúc")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showEndTripDialog = false }
                ) {
                    Text("Tiếp tục lái")
                }
            }
        )
    }
}


// Thời gian banner cảnh báo hiện trên màn hình
private const val ALERT_VISIBLE_MS = 4000L

// Đang thấy đèn đỏ mà xe vẫn chạy nhanh hơn mức này -> cảnh báo nguy hiểm
private const val RED_LIGHT_SPEED_KMH = 15f

// Cho phép vượt giới hạn một chút vì GPS có sai số
private const val OVER_SPEED_TOLERANCE_KMH = 5

// Ngưỡng cảnh báo va chạm: GIÁ TRỊ TẠM, chưa kiểm chứng trên dữ liệu có nhãn,
// cần chỉnh theo validation (workflow.md mục E) trước khi đưa vào báo cáo.
// Xe chạy chậm hơn mức này thì không cảnh báo va chạm (tránh báo nhầm khi dừng đèn)
private const val COLLISION_MIN_SPEED_KMH = 10f

private const val TTC_DANGER_S = 1.5f
private const val TTC_ATTENTION_S = 3.0f

// Khoảng cách / tốc độ xe mình nhỏ hơn mức này (giây) -> bám quá sát
private const val HEADWAY_ATTENTION_S = 0.8f


/**
 * Đọc thông báo biển báo mới, cảnh báo đèn đỏ và quá tốc độ.
 * WarningNotifier tự chống lặp theo warningKey + cooldown,
 * chỉ hiện banner / gửi backend khi cảnh báo thực sự được phát.
 */
private fun handleTrafficWarnings(
    state: TrafficSceneState,
    gpsData: GpsData,
    warningNotifier: WarningNotifier,
    onAlertShown: (message: String, severity: WarningSeverity) -> Unit,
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
            onAlertShown(message, WarningSeverity.DANGER)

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
            onAlertShown(message, WarningSeverity.ATTENTION)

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


/**
 * Mức nguy cơ va chạm với vật thể gần nhất phía trước, null = an toàn / chưa đủ dữ liệu.
 */
private fun collisionSeverity(
    state: CollisionState,
    speedKmh: Float
): WarningSeverity? {

    val distance = state.distanceM ?: return null

    if (speedKmh < COLLISION_MIN_SPEED_KMH) {
        return null
    }

    val ttc = state.ttcSeconds.takeIf { state.ttcStatus == TtcStatus.APPROACHING }
    val headway = distance / (speedKmh / 3.6f)

    return when {
        ttc != null && ttc <= TTC_DANGER_S -> WarningSeverity.DANGER
        ttc != null && ttc <= TTC_ATTENTION_S -> WarningSeverity.ATTENTION
        headway < HEADWAY_ATTENTION_S -> WarningSeverity.ATTENTION
        else -> null
    }
}

/**
 * Cảnh báo va chạm phía trước theo TTC và khoảng cách bám xe.
 */
private fun handleCollisionWarnings(
    state: CollisionState,
    gpsData: GpsData,
    warningNotifier: WarningNotifier,
    onAlertShown: (message: String, severity: WarningSeverity) -> Unit,
    onSendWarning: (
        warningType: String,
        severity: WarningSeverity,
        message: String,
        confidence: Float?,
        details: Map<String, Any>
    ) -> Unit
) {
    val lead = state.lead ?: return
    val severity = collisionSeverity(state, gpsData.speedKmh) ?: return
    val name = obstacleName(lead.label)

    val message = when (severity) {
        WarningSeverity.DANGER -> "Nguy hiểm, $name phía trước rất gần, phanh ngay"
        WarningSeverity.ATTENTION -> "Chú ý giữ khoảng cách với $name phía trước"
    }

    val played =
        warningNotifier.notifyWarning(
            warningKey = "collision_${severity.name}",
            message = message,
            severity = severity,
            cooldownMs = if (severity == WarningSeverity.DANGER) 4_000L else 10_000L
        )

    if (played) {
        onAlertShown(message, severity)

        val details = buildMap<String, Any> {
            put("object_class", lead.label)
            put("track_id", state.trackId ?: -1)
            state.distanceM?.let { put("distance_m", it) }
            state.closingSpeedMps?.let { put("closing_speed_mps", it) }
            state.ttcSeconds?.let { put("ttc_s", it) }
            put("ttc_status", state.ttcStatus.name)
        }

        onSendWarning(
            "FORWARD_COLLISION",
            severity,
            message,
            lead.confidence,
            details
        )
    }
}

private fun collisionChipText(
    state: CollisionState
): String? {
    val distance = state.distanceM ?: return null
    val ttc = state.ttcSeconds

    return if (state.ttcStatus == TtcStatus.APPROACHING && ttc != null) {
        "Trước ${"%.1f".format(distance)} m · TTC ${"%.1f".format(ttc)} s"
    } else {
        "Trước ${"%.1f".format(distance)} m"
    }
}

// Tên lớp KITTI của model khoảng cách -> tên đọc cho người lái
private fun obstacleName(label: String): String {
    return when (label) {
        "Pedestrian", "Person_sitting" -> "người đi bộ"
        "Cyclist" -> "người đi xe đạp"
        "Truck" -> "xe tải"
        "Tram" -> "tàu điện"
        else -> "xe"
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

private fun gpsStatusColor(
    status: GpsStatus
): Color {
    return when (status) {
        GpsStatus.WAITING -> StatusIdle
        GpsStatus.GOOD -> StatusGood
        GpsStatus.WEAK -> StatusAttention
        GpsStatus.NO_PERMISSION -> StatusDanger
    }
}

private fun gpsNoticeText(
    status: GpsStatus
): String? {
    return when (status) {
        GpsStatus.WEAK -> "GPS yếu, tốc độ có thể chưa chính xác"
        GpsStatus.WAITING -> "Đang chờ tín hiệu GPS"
        GpsStatus.NO_PERMISSION -> "Không có quyền GPS"
        GpsStatus.GOOD -> null
    }
}
