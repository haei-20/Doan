package com.example.drivingassistant.ui.driving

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import com.example.drivingassistant.data.model.GpsStatus
import com.example.drivingassistant.detection.CameraFrame
import com.example.drivingassistant.detection.TrafficSignCatalog
import com.example.drivingassistant.ui.theme.StatusDanger
import com.example.drivingassistant.ui.widget.CameraPreview
import com.example.drivingassistant.ui.widget.DetectionOverlay
import com.example.drivingassistant.utils.LockLandscapeOrientation
import com.example.drivingassistant.utils.findActivity
import kotlinx.coroutines.delay
import java.util.concurrent.Executor


@Composable
fun DrivingScreen(
    onEndTrip: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DrivingViewModel = viewModel(factory = DrivingViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val showDetections by viewModel.showDetections.collectAsStateWithLifecycle()

    var showEndTripDialog by remember {
        mutableStateOf(false)
    }

    // Kết thúc xong thì sang màn Tóm tắt
    LaunchedEffect(uiState.tripEnded) {
        if (uiState.tripEnded) {
            onEndTrip()
            viewModel.onNavigated()
        }
    }

    // Banner cảnh báo tự ẩn sau vài giây
    LaunchedEffect(uiState.activeAlert?.id) {
        uiState.activeAlert?.let { alert ->
            delay(ALERT_VISIBLE_MS)
            viewModel.onAlertTimeout(alert.id)
        }
    }

    // Lái xe dùng màn hình ngang: camera nhìn được rộng hơn, khung hình
    // đưa vào model ít bị cắt; rời màn lái xe thì trả lại như cũ.
    // Màn hiệu chỉnh khoá cùng hướng này
    LockLandscapeOrientation()

    // Nút Back của hệ thống: hỏi kết thúc hành trình thay vì thoát ngang
    BackHandler(enabled = !uiState.isEndingTrip) {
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
        uiState = uiState,
        showDetections = showDetections,
        analysisExecutor = viewModel.frameExecutor,
        needsFrame = viewModel::needsFrame,
        onFrame = viewModel::onFrame,
        onEndTripClick = { showEndTripDialog = true },
        modifier = modifier
    )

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

@Composable
private fun DrivingContent(
    uiState: DrivingUiState,
    showDetections: Boolean,
    analysisExecutor: Executor,
    needsFrame: () -> Boolean,
    onFrame: (CameraFrame) -> Unit,
    onEndTripClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isEndingTrip = uiState.isEndingTrip
    val sceneState = uiState.sceneState
    val collisionState = uiState.collisionState
    val vehicleProcessed = uiState.vehicleProcessed
    val activeAlert = uiState.activeAlert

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

            // Camera chiếm toàn bộ màn hình, mỗi khung hình được đưa vào model
            CameraPreview(
                modifier = Modifier.fillMaxSize(),
                analysisExecutor = analysisExecutor,
                needsFrame = needsFrame,
                onFrame = onFrame
            )

            // Khung các biển báo / đèn nhận diện được (tắt được trong Cài đặt)
            if (showDetections) {
                DetectionOverlay(
                    result = uiState.detectionResult,
                    vehicleFrame = uiState.vehicleFrame.takeIf { vehicleProcessed },
                    scene = collisionState.takeIf { vehicleProcessed },
                    modifier = Modifier.fillMaxSize()
                )
            }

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
                        visible = sceneState.lightColor != null,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        TrafficLightIndicator(
                            color = sceneState.lightColor,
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
                            start = if (isLandscape) (150 * scale).dp else 0.dp,
                            end = if (isLandscape) (150 * scale).dp else 0.dp
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy((8 * scale).dp)
                ) {
                    // Giữ cảnh báo cuối cùng để hiệu ứng ẩn vẫn còn nội dung
                    var shownAlert by remember { mutableStateOf(activeAlert) }

                    if (activeAlert != null) {
                        shownAlert = activeAlert
                    }

                    AnimatedVisibility(
                        visible = activeAlert != null,
                        enter = fadeIn() + slideInVertically { -it },
                        exit = fadeOut() + slideOutVertically { -it }
                    ) {
                        shownAlert?.let { alert ->
                            AlertBanner(
                                message = alert.message,
                                severity = alert.severity,
                                scale = scale
                            )
                        }
                    }

                    gpsNoticeText(uiState.gpsStatus)?.let { text ->
                        HudNotice(
                            text = text,
                            scale = scale
                        )
                    }

                    uiState.detectionError?.let { message ->
                        HudNotice(
                            text = message,
                            scale = scale,
                            color = StatusDanger
                        )
                    }

                    uiState.vehicleError?.let { message ->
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
                    uiState.endTripError?.let { message ->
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
                            val signs = sceneState.currentSigns.take(MAX_VISIBLE_SIGNS)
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
                                    verticalArrangement = Arrangement.spacedBy((6 * scale).dp)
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
                            modifier = Modifier.width((12 * scale).dp)
                        )

                        Button(
                            onClick = onEndTripClick,
                            enabled = !isEndingTrip,
                            shape = RoundedCornerShape((18 * scale).dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StatusDanger,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(
                                horizontal = (20 * scale).dp,
                                vertical = (12 * scale).dp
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
                                text = if (isEndingTrip) "Đang lưu..." else "Kết thúc",
                                fontSize = (16 * scale).sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                modifier = Modifier.padding(start = (6 * scale).dp)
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

// Thời gian banner cảnh báo hiện trên màn hình
private const val ALERT_VISIBLE_MS = 4000L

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
