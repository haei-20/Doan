package com.example.drivingassistant.screen.calibration

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.drivingassistant.collision.VehicleClass
import com.example.drivingassistant.data.local.CalibrationStatus
import com.example.drivingassistant.data.local.VehicleProfile
import com.example.drivingassistant.preview.LandscapePreview
import com.example.drivingassistant.preview.PreviewApp
import com.example.drivingassistant.preview.PreviewData
import com.example.drivingassistant.preview.PreviewDriving
import com.example.drivingassistant.preview.PreviewRoad
import com.example.drivingassistant.ui.LockLandscapeOrientation
import com.example.drivingassistant.ui.components.CardShape
import com.example.drivingassistant.ui.components.ScreenHeader
import com.example.drivingassistant.ui.components.SecondaryButton
import com.example.drivingassistant.ui.components.StatusLine
import com.example.drivingassistant.ui.formatMeters
import com.example.drivingassistant.ui.theme.good
import com.example.drivingassistant.widget.CameraPreview
import com.example.drivingassistant.widget.DetectionOverlay

@Composable
fun CalibrationScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val viewModel = viewModel { CalibrationViewModel.create(context) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // Cùng hướng ngang với màn lái xe: đường chân trời lưu kèm hướng khung hình,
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

    CalibrationContent(
        state = state,
        vehicle = viewModel.vehicle,
        hasCameraPermission = hasCameraPermission,
        onCalibrate = viewModel::calibrate,
        onReset = viewModel::reset,
        onBack = onBack,
        modifier = modifier
    ) {
        CameraPreview(
            modifier = Modifier.fillMaxSize(),
            analysisExecutor = viewModel.frameExecutor,
            onFrame = viewModel::onFrame
        )
    }
}


/**
 * Phần vẽ của màn Hiệu chỉnh: không cần camera nên xem được bằng @Preview.
 * camera: hình camera, nằm dưới khung xe.
 *
 * Màn luôn nằm ngang: camera chiếm bên trái, bảng điều khiển cuộn được bên phải. Không xếp
 * dọc vì điện thoại nằm ngang chỉ cao khoảng 360 dp.
 */
@Composable
private fun CalibrationContent(
    state: CalibrationUiState,
    vehicle: VehicleProfile?,
    hasCameraPermission: Boolean,
    onCalibrate: () -> Unit,
    onReset: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    camera: @Composable () -> Unit
) {
    BoxWithConstraints(
        modifier = modifier.fillMaxSize()
    ) {
        val panelWidth = (maxWidth * 0.42f).coerceIn(260.dp, 380.dp)
        val cameraWidth = maxWidth - panelWidth

        // Khung camera luôn rộng hơn cao, kể cả máy tính bảng gần vuông: ảnh được cắt theo
        // khung này, cắt thành ảnh dọc thì kết quả không dùng được ở màn lái xe
        val cameraHeight = min(maxHeight, cameraWidth * 0.75f)

        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .width(cameraWidth)
                    .fillMaxHeight()
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                if (hasCameraPermission) {
                    Box(Modifier.size(cameraWidth, cameraHeight)) {
                        camera()

                        DetectionOverlay(
                            result = null,
                            vehicleFrame = state.vehicleFrame,
                            scene = state.scene,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                } else {
                    Text(
                        text = "Cần cấp quyền camera để hiệu chỉnh",
                        color = Color.White,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .width(panelWidth)
                    .fillMaxHeight()
            ) {
                ScreenHeader(
                    title = "Hiệu chỉnh",
                    subtitle = vehicle?.let { "Xe: ${it.name}" },
                    onBack = onBack
                )

                CalibrationPanel(
                    state = state,
                    vehicle = vehicle,
                    // Không có model thì không có khung xe để đo
                    canCalibrate = hasCameraPermission && state.modelError == null,
                    onCalibrate = onCalibrate,
                    onReset = onReset,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }
        }
    }
}


@Composable
private fun CalibrationPanel(
    state: CalibrationUiState,
    vehicle: VehicleProfile?,
    canCalibrate: Boolean,
    onCalibrate: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cameraHeight = vehicle?.cameraHeightMeters

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Gắn điện thoại như khi lái, trên đường bằng. Để một ô tô đỗ phía trước nằm " +
                    "trọn trong khung hình, chờ khung xe hiện rồi bấm Hiệu chỉnh.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        val problem =
            state.modelError ?: when {
                vehicle == null -> "Chưa chọn xe. Thêm xe ở Trang chủ."
                cameraHeight == null -> "Xe chưa có chiều cao camera. Nhập ở Trang chủ."
                else -> null
            }

        if (problem != null) {
            StatusLine(
                text = problem,
                icon = Icons.Filled.Warning,
                color = MaterialTheme.colorScheme.error
            )
        }

        if (cameraHeight != null) {
            Text(
                text = "Camera cao ${formatMeters(cameraHeight)} m · " + referenceText(vehicle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        state.message?.let { message ->
            StatusLine(
                text = message.text,
                icon = if (message.isError) Icons.Filled.Warning else Icons.Filled.CheckCircle,
                color = MaterialTheme.colorScheme.run { if (message.isError) error else good }
            )
        }

        Button(
            onClick = onCalibrate,
            enabled = canCalibrate && cameraHeight != null,
            shape = CardShape,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text("Hiệu chỉnh")
        }

        SecondaryButton(
            text = "Xoá hiệu chỉnh",
            onClick = onReset,
            enabled = vehicle?.calibration == CalibrationStatus.CALIBRATED,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private fun referenceText(vehicle: VehicleProfile): String =
    vehicle.referenceHeightMeters?.let { "Xe mẫu cao ${formatMeters(it)} m" }
        ?: ("Chưa nhập chiều cao xe mẫu, dùng trung bình theo loại xe (ô tô " +
                "${formatMeters(VehicleClass.CAR.realHeightMeters)} m)")

// ----- Xem trước trong Android Studio (bấm Split) -----

@LandscapePreview
@Composable
private fun CalibrationPreview() = PreviewApp {
    CalibrationPreviewContent(
        vehicle = PreviewData.vehicles.first(),
        message = CalibrationMessage("Đã hiệu chỉnh xong", isError = false)
    )
}

@LandscapePreview
@Composable
private fun CalibrationMissingHeightPreview() = PreviewApp {
    CalibrationPreviewContent(vehicle = PreviewData.vehicles.last(), message = null)
}

@Composable
private fun CalibrationPreviewContent(
    vehicle: VehicleProfile,
    message: CalibrationMessage?
) {
    val scene = PreviewDriving.scene(distanceMeters = 8.0, closingMps = 0.0, speedKmh = 0f)

    CalibrationContent(
        state = CalibrationUiState(
            vehicleFrame = PreviewDriving.vehicleFrame,
            scene = scene,
            message = message
        ),
        vehicle = vehicle,
        hasCameraPermission = true,
        onCalibrate = {},
        onReset = {},
        onBack = {}
    ) {
        // Khối phải dùng biến ở đây để R8 bỏ được khỏi bản release, xem HomePreview
        if (scene.objects.isNotEmpty()) {
            PreviewRoad()
        }
    }
}
