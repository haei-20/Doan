package com.example.drivingassistant.screen.driving

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.drivingassistant.collision.CollisionWarnings
import com.example.drivingassistant.detection.TrafficLightColor
import com.example.drivingassistant.detection.TrafficSignCatalog
import com.example.drivingassistant.model.GpsStatus
import com.example.drivingassistant.preview.LandscapePreview
import com.example.drivingassistant.preview.PreviewApp
import com.example.drivingassistant.preview.PreviewDriving
import com.example.drivingassistant.preview.PreviewRoad
import com.example.drivingassistant.ui.LockLandscapeOrientation
import com.example.drivingassistant.ui.findActivity
import com.example.drivingassistant.ui.theme.StatusDanger
import com.example.drivingassistant.widget.CameraPreview
import com.example.drivingassistant.widget.DetectionOverlay

@Composable
fun DrivingScreen(
    onEndTrip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val viewModel = viewModel { DrivingViewModel.create(context) }

    // Trạng thái đổi theo từng khung hình: không đọc trực tiếp ở đây mà qua derivedStateOf
    // hoặc trong lambda, để mỗi khung hình chỉ vẽ lại khung nhận diện
    val uiState = viewModel.uiState.collectAsStateWithLifecycle()

    val hud = remember(uiState) { derivedStateOf { uiState.value.hud } }
    val isEndingTrip by remember(uiState) { derivedStateOf { uiState.value.hud.isEndingTrip } }
    val isTripEnded by remember(uiState) { derivedStateOf { uiState.value.isTripEnded } }

    var showEndTripDialog by remember {
        mutableStateOf(false)
    }

    LaunchedEffect(isTripEnded) {
        if (isTripEnded) {
            onEndTrip()
        }
    }

    // Lái xe dùng màn hình ngang: camera nhìn được rộng hơn, khung hình
    // đưa vào model ít bị cắt; rời màn lái xe thì trả lại như cũ.
    // Màn hiệu chỉnh khoá cùng hướng này
    LockLandscapeOrientation()

    // Nút Back của hệ thống: hỏi kết thúc hành trình thay vì thoát ngang
    BackHandler(enabled = !isEndingTrip) {
        showEndTripDialog = true
    }

    // Giữ màn hình luôn sáng và ẩn thanh trạng thái / điều hướng khi lái xe
    // (vuốt từ mép màn hình để hiện tạm)
    val view = LocalView.current

    DisposableEffect(view) {
        view.keepScreenOn = true

        val window = view.context.findActivity()?.window

        val insetsController =
            window?.let { WindowCompat.getInsetsController(it, view) }

        insetsController?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

        insetsController?.hide(WindowInsetsCompat.Type.systemBars())

        onDispose {
            view.keepScreenOn = false
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    DrivingContent(
        state = { hud.value },
        onEndClick = { showEndTripDialog = true },
        modifier = modifier
    ) {
        // Camera chiếm toàn bộ màn hình, mỗi khung hình được đưa vào model
        CameraPreview(
            modifier = Modifier.fillMaxSize(),
            analysisExecutor = viewModel.frameExecutor,
            onFrame = viewModel::onFrame
        )

        // Khung các biển báo / đèn nhận diện được (tắt được trong Cài đặt)
        if (viewModel.showDetections) {
            val current = uiState.value

            DetectionOverlay(
                result = current.detection,
                vehicleFrame = current.vehicleFrame,
                scene = current.collision,
                modifier = Modifier.fillMaxSize()
            )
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
                        viewModel.endTrip()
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


/**
 * Phần vẽ của màn lái xe: không cần camera hay GPS nên xem được bằng @Preview.
 * background: camera và khung nhận diện, nằm dưới HUD.
 */
@Composable
private fun DrivingContent(
    state: () -> DrivingHudState,
    onEndClick: () -> Unit,
    modifier: Modifier = Modifier,
    background: @Composable () -> Unit
) {
    // HUD có kích thước cố định, không phóng theo cỡ chữ hệ thống,
    // để chữ không tràn / đè lên nhau khi người dùng đặt cỡ chữ lớn
    val density = LocalDensity.current

    CompositionLocalProvider(
        LocalDensity provides Density(density.density, fontScale = 1f)
    ) {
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

            val hud = state()

            background()

            // Các khối HUD nằm trong vùng an toàn (tai thỏ, góc bo màn hình)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(edge)
            ) {

                // ----- Góc trên phải: đèn giao thông -----
                Column(
                    modifier = Modifier.align(Alignment.TopEnd),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy((8 * scale).dp)
                ) {
                    // Đèn giao thông chỉ hiện khi thấy đèn
                    AnimatedVisibility(
                        visible = hud.lightColor != null,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        TrafficLightIndicator(
                            color = hud.lightColor,
                            scale = scale
                        )
                    }
                }

                // ----- Giữa phía trên: cảnh báo và thông báo -----
                // Chừa chỗ cho đèn giao thông ở góc trên phải
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(
                            top = if (isLandscape) 0.dp else (56 * scale).dp,
                            start = if (isLandscape) (152 * scale).dp else 0.dp,
                            end = if (isLandscape) (152 * scale).dp else 0.dp
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy((8 * scale).dp)
                ) {
                    AnimatedVisibility(
                        visible = hud.alert != null,
                        enter = fadeIn() + slideInVertically { -it },
                        exit = fadeOut() + slideOutVertically { -it }
                    ) {
                        hud.alert?.let { alert ->
                            AlertBanner(
                                message = alert.message,
                                severity = alert.severity,
                                scale = scale
                            )
                        }
                    }

                    gpsNoticeText(hud.gpsStatus)?.let { text ->
                        HudNotice(
                            text = text,
                            scale = scale
                        )
                    }

                    hud.detectionError?.let { message ->
                        HudNotice(
                            text = message,
                            scale = scale,
                            color = StatusDanger
                        )
                    }

                    hud.vehicleError?.let { message ->
                        HudNotice(
                            text = message,
                            scale = scale
                        )
                    }

                    hud.distanceNotice?.let { message ->
                        HudNotice(
                            text = message,
                            scale = scale
                        )
                    }
                }

                // ----- Hàng dưới: biển báo đang thấy + nút kết thúc -----
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy((8 * scale).dp)
                ) {
                    hud.endTripError?.let { message ->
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
                            // Giữ danh sách cuối cùng để hiệu ứng mờ dần vẫn còn nội dung
                            val signs = hud.signs.take(MAX_VISIBLE_SIGNS)
                            var shownSigns by remember { mutableStateOf(signs) }

                            if (signs.isNotEmpty()) {
                                shownSigns = signs
                            }

                            androidx.compose.animation.AnimatedVisibility(
                                visible = signs.isNotEmpty(),
                                enter = fadeIn(),
                                exit = fadeOut()
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy((8 * scale).dp)
                                ) {
                                    shownSigns.forEach { sign ->
                                        key(sign.label) {
                                            CurrentSignCard(
                                                code = TrafficSignCatalog.signCode(sign.label),
                                                name = TrafficSignCatalog.displayName(sign.label),
                                                scale = scale,
                                                modifier = Modifier.widthIn(max = (420 * scale).dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(
                            modifier = Modifier.width((16 * scale).dp)
                        )

                        Button(
                            onClick = onEndClick,
                            enabled = !hud.isEndingTrip,
                            shape = RoundedCornerShape((16 * scale).dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StatusDanger,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(
                                horizontal = (24 * scale).dp,
                                vertical = (12 * scale).dp
                            ),
                            modifier = Modifier.heightIn(min = (56 * scale).dp)
                        ) {
                            if (hud.isEndingTrip) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size((24 * scale).dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = null,
                                    modifier = Modifier.size((24 * scale).dp)
                                )
                            }

                            Text(
                                text = if (hud.isEndingTrip) "Đang lưu..." else "Kết thúc",
                                fontSize = (16 * scale).sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                modifier = Modifier.padding(start = (8 * scale).dp)
                            )
                        }
                    }
                }
            }
        }
    }
}


// Số thẻ biển báo hiện cùng lúc, để không che quá nhiều camera
private const val MAX_VISIBLE_SIGNS = 3

/**
 * Thông báo nhỏ khi GPS chưa sẵn sàng; GPS tốt thì không hiện gì.
 */
private fun gpsNoticeText(
    status: GpsStatus
): String? {
    return when (status) {
        GpsStatus.WEAK -> "Tín hiệu GPS yếu"
        GpsStatus.WAITING -> "Đang tìm tín hiệu GPS..."
        GpsStatus.NO_PERMISSION -> "Chưa cấp quyền vị trí"
        GpsStatus.GOOD -> null
    }
}

// ----- Xem trước trong Android Studio (bấm Split) -----

// Thử đổi distanceMeters / closingMps rồi xem cảnh báo đổi theo: mức cảnh báo và câu chữ
// do CollisionRiskEvaluator và CollisionWarnings thật tính ra.

@LandscapePreview
@Composable
private fun DrivingNormalPreview() = PreviewApp {
    DrivingPreviewContent(
        distanceMeters = 38.0,
        closingMps = 0.0,
        hud = DrivingHudState(lightColor = TrafficLightColor.GREEN)
    )
}

/** TTC = 18 / 8 = 2,25 s: dưới 3 s nên là ATTENTION. */
@LandscapePreview
@Composable
private fun DrivingAttentionPreview() = PreviewApp {
    DrivingPreviewContent(distanceMeters = 18.0, closingMps = 8.0)
}

/** TTC = 12 / 8 = 1,5 s: dưới 2 s nên là DANGER. */
@LandscapePreview
@Composable
private fun DrivingDangerPreview() = PreviewApp {
    DrivingPreviewContent(
        distanceMeters = 12.0,
        closingMps = 8.0,
        hud = DrivingHudState(lightColor = TrafficLightColor.RED)
    )
}

/** Không lại gần, nhưng 15 m < 22 m (quãng đường 2 giây ở 40 km/h): nhắc giữ khoảng cách. */
@LandscapePreview
@Composable
private fun DrivingDistancePreview() = PreviewApp {
    DrivingPreviewContent(
        distanceMeters = 15.0,
        closingMps = 0.0,
        hud = DrivingHudState(signs = PreviewDriving.signs(listOf("P.127*50")))
    )
}

@LandscapePreview
@Composable
private fun DrivingWeakGpsPreview() = PreviewApp {
    DrivingPreviewContent(
        distanceMeters = 38.0,
        closingMps = 0.0,
        hud = DrivingHudState(
            gpsStatus = GpsStatus.WEAK,
            signs = PreviewDriving.signs(listOf("W.224", "W.225", "P.102"))
        )
    )
}

@LandscapePreview
@Composable
private fun DrivingNotCalibratedPreview() = PreviewApp {
    DrivingPreviewContent(
        distanceMeters = 38.0,
        closingMps = 0.0,
        hud = DrivingHudState(
            distanceNotice = "Xe chưa hiệu chỉnh, khoảng cách tính theo loại vật"
        )
    )
}

@Composable
private fun DrivingPreviewContent(
    distanceMeters: Double,
    closingMps: Double,
    hud: DrivingHudState = DrivingHudState(),
    speedKmh: Float = 40f
) {
    val scene = PreviewDriving.scene(distanceMeters, closingMps, speedKmh)
    val warning = CollisionWarnings.decide(scene, speedKmh)

    DrivingContent(
        state = {
            hud.copy(alert = warning?.let { ActiveAlert(message = it.message, severity = it.severity) })
        },
        onEndClick = {}
    ) {
        PreviewRoad()

        DetectionOverlay(
            result = PreviewDriving.result(hud.signs),
            vehicleFrame = PreviewDriving.vehicleFrame,
            scene = scene
        )
    }
}
