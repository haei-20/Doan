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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.drivingassistant.collision.BoxHeightAverager
import com.example.drivingassistant.collision.CameraGeometry
import com.example.drivingassistant.collision.CollisionSceneState
import com.example.drivingassistant.collision.DistanceEstimator
import com.example.drivingassistant.collision.FocalSource
import com.example.drivingassistant.collision.HeightMeasurement
import com.example.drivingassistant.collision.VehicleFrame
import com.example.drivingassistant.collision.selectCalibrationTarget
import com.example.drivingassistant.data.local.AppSettings
import com.example.drivingassistant.detection.VehicleAnalyzer
import com.example.drivingassistant.ui.LockLandscapeOrientation
import com.example.drivingassistant.ui.components.ScreenHeader
import com.example.drivingassistant.ui.theme.StatusDanger
import com.example.drivingassistant.ui.theme.StatusGood
import com.example.drivingassistant.widget.CameraPreview
import com.example.drivingassistant.widget.DetectionOverlay
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.roundToInt

// Khoảng cách xe mẫu cho phép nhập (mét)
private const val MIN_KNOWN_DISTANCE_M = 2.0
private const val MAX_KNOWN_DISTANCE_M = 50.0
private const val DEFAULT_KNOWN_DISTANCE_TEXT = "10"

// Chiều cao thật của xe mẫu (mét); để trống thì dùng H trung bình của lớp
private const val MIN_VEHICLE_HEIGHT_M = 0.8
private const val MAX_VEHICLE_HEIGHT_M = 4.5

// Cần ít nhất ngần này khung hình của cùng 1 xe mới đủ tin để lấy trung bình
private const val MIN_CALIBRATION_FRAMES = 3

private val VietnameseLocale = Locale.forLanguageTag("vi")

/**
 * Hiệu chỉnh tiêu cự camera: đỗ 1 xe ở khoảng cách đã đo, app lấy chiều cao hộp của xe
 * trung bình qua vài khung hình rồi suy ra f = d × h / H và lưu lại. H là chiều cao thật
 * của xe mẫu nếu người dùng nhập, không thì H trung bình của lớp.
 *
 * Xe đang chọn ở Trang chủ có chiều cao camera thì cùng lúc hiệu chỉnh đường chân trời
 * ([CameraGeometry]) và lưu vào hồ sơ xe đó, để app đo chiều cao thật của từng đối tượng
 * thay H của lớp. Chiều cao camera và khoảng cách tới mũi xe nhập ở Trang chủ, không ở đây.
 * Dùng 1 VehicleAnalyzer riêng (tốc độ xe 0), không chạy nhánh biển báo.
 */
@Composable
fun CalibrationScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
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

    var vehicleFrame by remember { mutableStateOf<VehicleFrame?>(null) }
    var scene by remember { mutableStateOf(CollisionSceneState()) }
    var modelError by remember { mutableStateOf<String?>(null) }

    var distanceText by remember { mutableStateOf(DEFAULT_KNOWN_DISTANCE_TEXT) }
    var vehicleHeightText by remember { mutableStateOf("") }
    var resultMessage by remember { mutableStateOf<ResultMessage?>(null) }

    val averager = remember { BoxHeightAverager() }

    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    val analyzer = remember {
        VehicleAnalyzer(
            context = context.applicationContext,

            egoSpeedKmh = { 0f },

            // Đọc giá trị đã lưu để khoảng cách trực tiếp đổi ngay sau khi hiệu chỉnh
            calibratedFocalPx = { AppSettings.calibratedFocalPx },

            cameraGeometry = { AppSettings.cameraGeometry },

            onResult = { frame, state ->
                vehicleFrame = frame
                scene = state

                val target = selectCalibrationTarget(state)

                if (target != null) {
                    averager.add(target.trackId, target.box, frame.frameHeight)
                } else {
                    averager.reset()
                }
            },

            onError = { message ->
                modelError = message
            }
        )
    }

    DisposableEffect(analyzer) {
        onDispose {
            analyzer.close()
            analysisExecutor.shutdown()
        }
    }

    val target = selectCalibrationTarget(scene)

    // Máy đã báo tiêu cự thì không cần hiệu chỉnh tiêu cự, khoảng cách xe mẫu không dùng tới
    val deviceFocalInUse = scene.focal?.source == FocalSource.DEVICE

    fun calibrate() {

        val knownDistance =
            distanceText.trim().replace(',', '.').toDoubleOrNull()

        if (
            !deviceFocalInUse &&
            (knownDistance == null ||
                    knownDistance < MIN_KNOWN_DISTANCE_M ||
                    knownDistance > MAX_KNOWN_DISTANCE_M)
        ) {
            resultMessage = ResultMessage(
                "Nhập khoảng cách từ ${MIN_KNOWN_DISTANCE_M.roundToInt()} " +
                        "đến ${MAX_KNOWN_DISTANCE_M.roundToInt()} m",
                isError = true
            )
            return
        }

        val vehicleHeight = parseMeters(vehicleHeightText)

        if (
            vehicleHeightText.isNotBlank() &&
            (vehicleHeight == null ||
                    vehicleHeight < MIN_VEHICLE_HEIGHT_M ||
                    vehicleHeight > MAX_VEHICLE_HEIGHT_M)
        ) {
            resultMessage = ResultMessage(
                "Nhập chiều cao xe từ ${metersText(MIN_VEHICLE_HEIGHT_M)} " +
                        "đến ${metersText(MAX_VEHICLE_HEIGHT_M)} m, hoặc để trống",
                isError = true
            )
            return
        }

        // Chiều cao camera của xe đang chọn (nhập ở Trang chủ); chưa có thì chỉ hiệu chỉnh tiêu cự
        val cameraHeight = AppSettings.activeVehicle?.cameraHeightMeters

        if (deviceFocalInUse && cameraHeight == null) {
            resultMessage = ResultMessage(
                "Tiêu cự đã lấy từ máy, chỉ còn hiệu chỉnh vị trí camera: hãy chọn xe và " +
                        "nhập chiều cao camera ở Trang chủ",
                isError = true
            )
            return
        }

        val frame = vehicleFrame

        if (target == null || frame == null) {
            resultMessage = ResultMessage(
                "Chưa thấy xe nào trong khung hình, hãy đưa xe mẫu vào khung",
                isError = true
            )
            return
        }

        when (val measurement = averager.measure()) {

            HeightMeasurement.NoSample ->
                resultMessage = ResultMessage(
                    "Chưa đo được xe, hãy chờ khung xe hiện rồi thử lại",
                    isError = true
                )

            HeightMeasurement.CutOff ->
                resultMessage = ResultMessage(
                    "Xe bị cắt ở mép khung hình, hãy lùi xa hơn",
                    isError = true
                )

            is HeightMeasurement.Height -> {

                if (measurement.frames < MIN_CALIBRATION_FRAMES) {
                    resultMessage = ResultMessage(
                        "Đang đo, hãy giữ yên điện thoại thêm một chút rồi bấm lại",
                        isError = true
                    )
                    return
                }

                val realHeight = vehicleHeight ?: target.vehicleClass.realHeightMeters

                // null: dùng tiêu cự máy báo, không tính tiêu cự từ khoảng cách
                val focal =
                    if (deviceFocalInUse || knownDistance == null) {
                        null
                    } else {
                        DistanceEstimator.focalFromKnownDistance(
                            knownDistanceMeters = knownDistance,
                            boxHeightPx = measurement.averagePx,
                            realHeightMeters = realHeight
                        )
                    }

                val geometry =
                    cameraHeight?.let {
                        CameraGeometry.fromCalibration(
                            boxBottomPx = measurement.averageBottomPx,
                            boxHeightPx = measurement.averagePx,
                            frameWidthPx = frame.frameWidth,
                            frameHeightPx = frame.frameHeight,
                            cameraHeightMeters = it,
                            vehicleHeightMeters = realHeight
                        )
                    }

                if (cameraHeight != null && geometry == null) {
                    resultMessage = ResultMessage(
                        "Đường chân trời tính ra nằm ngoài khung hình, hãy kiểm tra " +
                                "chiều cao camera của xe (sửa ở Trang chủ) và chiều cao xe mẫu. " +
                                "Chưa lưu gì",
                        isError = true
                    )
                    return
                }

                // Dùng tiêu cự máy thì xoá f hiệu chỉnh cũ, để nó không còn hiện hay được dùng
                AppSettings.updateCalibratedFocalPx(focal)

                // Lưu vào xe đang chọn. Xe chưa có chiều cao camera thì xoá đường chân trời
                // cũ của xe, vì nó gắn với góc gắn điện thoại lúc trước
                AppSettings.updateCameraGeometry(geometry)

                resultMessage = ResultMessage(
                    if (geometry != null) {
                        "Đã hiệu chỉnh xong"
                    } else {
                        "Đã lưu tiêu cự. Nhập chiều cao camera của xe để hiệu chỉnh vị trí camera"
                    },
                    isError = geometry == null
                )
            }
        }
    }

    val savedFocal = AppSettings.calibratedFocalPx
    val savedGeometry = AppSettings.cameraGeometry
    val vehicle = AppSettings.activeVehicle

    val cameraArea: @Composable (Modifier) -> Unit = { areaModifier ->
        Box(
            modifier = areaModifier.background(Color.Black)
        ) {
            if (hasCameraPermission) {
                CameraPreview(
                    modifier = Modifier.fillMaxSize(),
                    analysisExecutor = analysisExecutor,
                    onFrame = analyzer::offer
                )

                DetectionOverlay(
                    result = null,
                    vehicleFrame = vehicleFrame,
                    scene = scene,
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
                    if (deviceFocalInUse) {
                        "Đỗ một ô tô phía trước, nằm trọn trong khung hình, rồi nhập chiều " +
                                "cao xe đó."
                    } else {
                        "Đỗ một ô tô phía trước, nằm trọn trong khung hình, rồi nhập khoảng " +
                                "cách và chiều cao xe đó."
                    },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Chỉ hiện khi có vấn đề
            val warning =
                modelError ?: when {
                    vehicle == null -> "Chưa chọn xe. Thêm xe ở Trang chủ."
                    vehicle.cameraHeightMeters == null ->
                        "Xe chưa có chiều cao camera. Nhập ở Trang chủ."
                    else -> null
                }

            if (warning != null) {
                Text(
                    text = warning,
                    style = MaterialTheme.typography.bodyMedium,
                    color = StatusDanger
                )
            }

            // Chỉ cần khi máy không báo tiêu cự
            if (!deviceFocalInUse) OutlinedTextField(
                value = distanceText,
                onValueChange = { distanceText = it },
                label = { Text("Khoảng cách đã đo (m)") },
                supportingText = { Text("Từ điện thoại tới đuôi xe") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = vehicleHeightText,
                onValueChange = { vehicleHeightText = it },
                label = { Text("Chiều cao xe mẫu (m)") },
                supportingText = { Text("Từ mặt đường tới nóc xe") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )

            resultMessage?.let { message ->
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (message.isError) StatusDanger else StatusGood
                )
            }

            Button(
                onClick = ::calibrate,
                // Không có model thì không có khung xe để đo
                enabled = modelError == null && hasCameraPermission,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Hiệu chỉnh")
            }

            OutlinedButton(
                onClick = {
                    AppSettings.updateCalibratedFocalPx(null)
                    AppSettings.updateCameraGeometry(null)

                    resultMessage = ResultMessage(
                        "Đã xoá hiệu chỉnh",
                        isError = false
                    )
                },
                enabled = savedFocal != null || savedGeometry != null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Đặt lại mặc định")
            }
        }
    }

    // Màn luôn nằm ngang (khoá hướng ở trên), kể cả điện thoại nhỏ chiều ngang < 600 dp:
    // camera chiếm trọn chiều cao bên trái, bảng điều khiển (có tiêu đề) cuộn được bên phải.
    // Không xếp dọc vì máy ngang chỉ cao ~360 dp, xếp dọc sẽ tràn khỏi màn hình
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
            ) {
                ScreenHeader(
                    title = "Hiệu chỉnh",
                    subtitle = vehicle?.let { "Xe: ${it.name}" },
                    onBack = onBack
                )

                controls(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }
        }
    }
}

private data class ResultMessage(
    val text: String,
    val isError: Boolean
)

private fun parseMeters(text: String): Double? =
    text.trim().replace(',', '.').toDoubleOrNull()

private fun metersText(value: Double): String =
    String.format(VietnameseLocale, "%.1f", value)
