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
import com.example.drivingassistant.collision.CollisionSceneState
import com.example.drivingassistant.collision.DistanceEstimator
import com.example.drivingassistant.collision.HeightMeasurement
import com.example.drivingassistant.collision.VehicleFrame
import com.example.drivingassistant.collision.selectCalibrationTarget
import com.example.drivingassistant.data.local.AppSettings
import com.example.drivingassistant.detection.VehicleAnalyzer
import com.example.drivingassistant.ui.components.ScreenHeader
import com.example.drivingassistant.ui.components.SectionCard
import com.example.drivingassistant.ui.components.isWideLayout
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

// Cần ít nhất ngần này khung hình của cùng 1 xe mới đủ tin để lấy trung bình
private const val MIN_CALIBRATION_FRAMES = 3

private val VietnameseLocale = Locale.forLanguageTag("vi")

/**
 * Hiệu chỉnh tiêu cự camera: đỗ 1 xe ở khoảng cách đã đo, app lấy chiều cao hộp của xe
 * trung bình qua vài khung hình rồi suy ra f = d × h / H và lưu lại.
 * Dùng 1 VehicleAnalyzer riêng (tốc độ xe 0), không chạy nhánh biển báo.
 */
@Composable
fun CalibrationScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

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
    var resultMessage by remember { mutableStateOf<ResultMessage?>(null) }

    val averager = remember { BoxHeightAverager() }

    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    val analyzer = remember {
        VehicleAnalyzer(
            context = context.applicationContext,

            egoSpeedKmh = { 0f },

            // Đọc giá trị đã lưu để khoảng cách trực tiếp đổi ngay sau khi hiệu chỉnh
            calibratedFocalPx = { AppSettings.calibratedFocalPx },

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

    fun calibrate() {

        val knownDistance =
            distanceText.trim().replace(',', '.').toDoubleOrNull()

        if (
            knownDistance == null ||
            knownDistance < MIN_KNOWN_DISTANCE_M ||
            knownDistance > MAX_KNOWN_DISTANCE_M
        ) {
            resultMessage = ResultMessage(
                "Nhập khoảng cách từ ${MIN_KNOWN_DISTANCE_M.roundToInt()} " +
                        "đến ${MAX_KNOWN_DISTANCE_M.roundToInt()} m",
                isError = true
            )
            return
        }

        if (target == null) {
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

                val focal =
                    DistanceEstimator.focalFromKnownDistance(
                        knownDistanceMeters = knownDistance,
                        boxHeightPx = measurement.averagePx,
                        realHeightMeters = target.vehicleClass.realHeightMeters
                    )

                AppSettings.updateCalibratedFocalPx(focal)

                resultMessage = ResultMessage(
                    "Đã lưu f = ${focal.roundToInt()} px " +
                            "(${target.vehicleClass.displayName}, " +
                            "đo trên ${measurement.frames} khung hình)",
                    isError = false
                )
            }
        }
    }

    val savedFocal = AppSettings.calibratedFocalPx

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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionCard(title = "Cách hiệu chỉnh") {
                Text(
                    text = "Gắn điện thoại đúng vị trí khi lái. Đỗ một xe phía trước ở khoảng " +
                            "cách đã đo, ví dụ 10 m, chờ khung xe hiện rồi nhập khoảng cách.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            SectionCard(title = "Trạng thái") {
                val error = modelError

                if (error != null) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodyMedium,
                        color = StatusDanger
                    )
                }

                Text(
                    text = targetText(target?.trackId, target?.vehicleClass?.displayName),
                    style = MaterialTheme.typography.bodyLarge
                )

                Text(
                    text = distanceText(target?.motion?.distanceMeters),
                    style = MaterialTheme.typography.bodyLarge
                )

                Text(
                    text = focalText(savedFocal, scene.focal?.pixels),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            OutlinedTextField(
                value = distanceText,
                onValueChange = { distanceText = it },
                label = { Text("Khoảng cách đã đo (m)") },
                supportingText = {
                    Text(
                        "Từ ${MIN_KNOWN_DISTANCE_M.roundToInt()} " +
                                "đến ${MAX_KNOWN_DISTANCE_M.roundToInt()} m"
                    )
                },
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

                    resultMessage = ResultMessage(
                        "Đã đặt lại, đang dùng ước lượng mặc định",
                        isError = false
                    )
                },
                enabled = savedFocal != null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Đặt lại mặc định")
            }
        }
    }

    Column(
        modifier = modifier.fillMaxSize()
    ) {
        ScreenHeader(
            title = "Hiệu chỉnh khoảng cách",
            onBack = onBack
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            if (isWideLayout(maxWidth, maxHeight)) {
                Row(modifier = Modifier.fillMaxSize()) {
                    cameraArea(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )

                    controls(
                        Modifier
                            .width(360.dp)
                            .fillMaxHeight()
                    )
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    cameraArea(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )

                    controls(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                    )
                }
            }
        }
    }
}

private data class ResultMessage(
    val text: String,
    val isError: Boolean
)

private fun targetText(trackId: Int?, className: String?): String =
    if (trackId != null && className != null) {
        "Xe đang đo: #$trackId $className"
    } else {
        "Chưa thấy xe trong khung hình"
    }

private fun distanceText(distanceMeters: Double?): String =
    if (distanceMeters != null) {
        String.format(VietnameseLocale, "Khoảng cách ước lượng: %.1f m", distanceMeters)
    } else {
        "Khoảng cách ước lượng: chưa đo được"
    }

private fun focalText(saved: Double?, current: Double?): String =
    when {
        saved != null -> "f đã lưu: ${saved.roundToInt()} px"

        current != null ->
            "Chưa hiệu chỉnh, đang dùng f mặc định ≈ ${current.roundToInt()} px"

        else -> "Chưa hiệu chỉnh, đang dùng ước lượng mặc định"
    }
