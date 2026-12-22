package com.example.drivingassistant.ui.calibration

import com.example.drivingassistant.ui.theme.StatusDanger
import com.example.drivingassistant.ui.theme.StatusGood
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.drivingassistant.utils.LockLandscapeOrientation
import com.example.drivingassistant.ui.components.ScreenHeader
import com.example.drivingassistant.detection.CameraFrame
import com.example.drivingassistant.ui.widget.CameraPreview
import com.example.drivingassistant.ui.widget.DetectionOverlay
import java.util.concurrent.Executor
import kotlinx.coroutines.delay

/**
 * Hiệu chỉnh cho cách tính khoảng cách bằng đường chân trời
 * ([com.example.drivingassistant.data.local.DistanceMethod.HORIZON]), cho xe đang chọn.
 *
 * Người dùng nhập chiều cao camera (bắt buộc) và chiều cao xe mẫu (để trống thì dùng H
 * trung bình của loại xe), đỗ 1 ô tô phía trước rồi bấm Hiệu chỉnh. Đo và lưu do
 * [CalibrationViewModel] làm; màn này chỉ xin quyền camera, khoá hướng ngang, gắn camera
 * và vẽ.
 * Dùng 1 bộ phân tích ảnh riêng (tốc độ xe 0), không chạy nhánh biển báo.
 */
@Composable
fun CalibrationScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CalibrationViewModel = viewModel(factory = CalibrationViewModel.Factory)
) {
    val context = LocalContext.current

    // Cùng hướng ngang với màn lái xe: hiệu chỉnh vị trí camera lưu kèm hướng khung hình,
    // hiệu chỉnh lúc máy dọc thì khi lái (máy ngang) không dùng được
    LockLandscapeOrientation()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            hasCameraPermission = granted
        }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    CalibrationContent(
        uiState = uiState,
        hasCameraPermission = hasCameraPermission,
        analysisExecutor = viewModel.frameExecutor,
        needsFrame = viewModel::needsFrame,
        onFrame = viewModel::onFrame,
        onCameraHeightChange = viewModel::onCameraHeightChange,
        onReferenceHeightChange = viewModel::onReferenceHeightChange,
        onDistanceChange = viewModel::onDistanceChange,
        onCalibrate = viewModel::calibrate,
        onReset = viewModel::reset,
        onBack = onBack,
        modifier = modifier
    )
}

/** [onFrame] được gọi trên [analysisExecutor] cho mỗi khung hình camera. */
@Composable
private fun CalibrationContent(
    uiState: CalibrationUiState,
    hasCameraPermission: Boolean,
    analysisExecutor: Executor,
    needsFrame: () -> Boolean,
    onFrame: (CameraFrame) -> Unit,
    onCameraHeightChange: (String) -> Unit,
    onReferenceHeightChange: (String) -> Unit,
    onDistanceChange: (String) -> Unit,
    onCalibrate: () -> Unit,
    onReset: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cameraArea: @Composable (Modifier) -> Unit = { areaModifier ->
        Box(
            modifier = areaModifier.background(Color.Black)
        ) {
            if (hasCameraPermission) {
                CameraPreview(
                    modifier = Modifier.fillMaxSize(),
                    analysisExecutor = analysisExecutor,
                    needsFrame = needsFrame,
                    onFrame = onFrame
                )

                DetectionOverlay(
                    result = null,
                    vehicleFrame = uiState.vehicleFrame,
                    scene = uiState.scene,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = "Cần cấp quyền camera để hiệu chỉnh",
                    color = Color.White,
                    modifier = Modifier
                        .align(androidx.compose.ui.Alignment.Center)
                        .padding(16.dp)
                )
            }
        }
    }

    val controls: @Composable (Modifier) -> Unit = { controlsModifier ->
        Column(
            modifier = controlsModifier
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text =
                    "Gắn điện thoại lên giá như khi lái, đỗ một ô tô phía trước nằm trọn " +
                            "trong khung hình, nhập các số đo rồi bấm Hiệu chỉnh.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Chỉ hiện khi có vấn đề
            val warning = uiState.warning

            if (warning != null) {
                Text(
                    text = warning,
                    style = MaterialTheme.typography.bodyMedium,
                    color = StatusDanger
                )
            }

            OutlinedTextField(
                value = uiState.cameraHeightText,
                onValueChange = onCameraHeightChange,
                label = { Text("Chiều cao camera (m)") },
                supportingText = { Text("Từ mặt đường lên tới điện thoại trên giá") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .keepAboveKeyboard()
            )

            OutlinedTextField(
                value = uiState.referenceHeightText,
                onValueChange = onReferenceHeightChange,
                label = { Text("Chiều cao xe mẫu (m)") },
                supportingText = {
                    Text("Từ mặt đường tới nóc ô tô phía trước; để trống nếu không biết")
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .keepAboveKeyboard()
            )

            // Chỉ cần khi máy không báo tiêu cự
            if (!uiState.deviceFocalInUse) OutlinedTextField(
                value = uiState.distanceText,
                onValueChange = onDistanceChange,
                label = { Text("Khoảng cách đã đo (m)") },
                supportingText = { Text("Từ điện thoại tới đuôi xe") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .keepAboveKeyboard()
            )

            uiState.resultMessage?.let { message ->
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (message.isError) StatusDanger else StatusGood
                )
            }

            Button(
                onClick = onCalibrate,
                // Không có model thì không có khung xe để đo
                enabled = uiState.canCalibrate && hasCameraPermission,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Hiệu chỉnh")
            }

            OutlinedButton(
                onClick = onReset,
                enabled = uiState.hasSavedCalibration,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Xoá hiệu chỉnh")
            }
        }
    }

    // Màn luôn nằm ngang (khoá hướng ở trên), kể cả điện thoại nhỏ chiều ngang < 600 dp:
    // camera chiếm trọn chiều cao bên trái, bảng điều khiển (có tiêu đề) cuộn được bên phải.
    // Không xếp dọc vì máy ngang chỉ cao ~360 dp, xếp dọc sẽ tràn khỏi màn hình
    // Bàn phím mở thì ẩn tiêu đề để dành chỗ cho ô đang nhập (máy ngang chỉ cao ~360 dp)
    @OptIn(ExperimentalLayoutApi::class)
    val keyboardOpen = WindowInsets.isImeVisible

    BoxWithConstraints(
        modifier = modifier.fillMaxSize()
    ) {
        val panelWidth = (maxWidth * 0.42f).coerceIn(260.dp, 380.dp)

        Row(modifier = Modifier.fillMaxSize()) {
            cameraArea(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )

            Column(
                modifier = Modifier
                    .width(panelWidth)
                    .fillMaxHeight()
                    // Chỉ cột này chừa chỗ cho bàn phím, camera giữ nguyên kích thước
                    .imePadding()
            ) {
                if (!keyboardOpen) {
                    ScreenHeader(
                        title = "Hiệu chỉnh",
                        subtitle = uiState.vehicle?.let { "Xe: ${it.name}" },
                        onBack = onBack
                    )
                }

                controls(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(top = if (keyboardOpen) 8.dp else 0.dp)
                )
            }
        }
    }
}

/**
 * Ô nhập đang được chọn tự cuộn lên trên bàn phím. Bàn phím hiện ra sau khi ô nhận focus
 * (và cột co lại sau đó), nên phải cuộn lại khi bàn phím đã mở xong.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
private fun Modifier.keepAboveKeyboard(): Modifier = composed {
    val requester = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    val keyboardOpen = WindowInsets.isImeVisible

    LaunchedEffect(focused, keyboardOpen) {
        if (focused && keyboardOpen) {
            // Chờ cột co lại theo bàn phím rồi mới cuộn
            delay(150)
            requester.bringIntoView()
        }
    }

    this
        .bringIntoViewRequester(requester)
        .onFocusChanged { focused = it.isFocused }
}
