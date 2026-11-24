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
import com.example.drivingassistant.collision.CameraGeometry
import com.example.drivingassistant.collision.CollisionSceneState
import com.example.drivingassistant.collision.DistanceEstimator
import com.example.drivingassistant.collision.HeightMeasurement
import com.example.drivingassistant.collision.VehicleFrame
import com.example.drivingassistant.collision.selectCalibrationTarget
import com.example.drivingassistant.data.local.AppSettings
import com.example.drivingassistant.detection.VehicleAnalyzer
import com.example.drivingassistant.ui.LockLandscapeOrientation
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

// Chiều cao thật của xe mẫu (mét); để trống thì dùng H trung bình của lớp
private const val MIN_VEHICLE_HEIGHT_M = 0.8
private const val MAX_VEHICLE_HEIGHT_M = 4.5

// Chiều cao camera so với mặt đường (mét); để trống thì không hiệu chỉnh vị trí camera
private const val MIN_CAMERA_HEIGHT_M = 0.5
private const val MAX_CAMERA_HEIGHT_M = 3.0

// Cần ít nhất ngần này khung hình của cùng 1 xe mới đủ tin để lấy trung bình
private const val MIN_CALIBRATION_FRAMES = 3

private val VietnameseLocale = Locale.forLanguageTag("vi")

/**
 * Hiệu chỉnh tiêu cự camera: đỗ 1 xe ở khoảng cách đã đo, app lấy chiều cao hộp của xe
 * trung bình qua vài khung hình rồi suy ra f = d × h / H và lưu lại. H là chiều cao thật
 * của xe mẫu nếu người dùng nhập, không thì H trung bình của lớp.
 *
 * Nhập thêm chiều cao camera so với mặt đường thì cùng lúc hiệu chỉnh đường chân trời
 * ([CameraGeometry]), để app đo chiều cao thật của từng đối tượng thay H của lớp.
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
    var cameraHeightText by remember {
        mutableStateOf(
            AppSettings.cameraGeometry?.let {
                String.format(VietnameseLocale, "%.2f", it.cameraHeightMeters)
            } ?: ""
        )
    }
    var resultMessage by remember { mutableStateOf<ResultMessage?>(null) }

    var bumperOffsetText by remember {
        mutableStateOf(String.format(VietnameseLocale, "%.2f", AppSettings.bumperOffsetMeters))
    }
    var bumperMessage by remember { mutableStateOf<ResultMessage?>(null) }

    fun saveBumperOffset() {
        val value = parseMeters(bumperOffsetText)

        if (value == null || value < 0.0 || value > AppSettings.MAX_BUMPER_OFFSET_M) {
            bumperMessage = ResultMessage(
                "Nhập từ 0 đến ${metersText(AppSettings.MAX_BUMPER_OFFSET_M)} m",
                isError = true
            )
            return
        }

        AppSettings.updateBumperOffsetMeters(value)

        bumperMessage = ResultMessage(
            String.format(
                VietnameseLocale,
                "Đã lưu %.2f m: khoảng cách và TTC khi lái tính tới mũi xe",
                value
            ),
            isError = false
        )
    }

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

        val cameraHeight = parseMeters(cameraHeightText)

        if (
            cameraHeightText.isNotBlank() &&
            (cameraHeight == null ||
                    cameraHeight < MIN_CAMERA_HEIGHT_M ||
                    cameraHeight > MAX_CAMERA_HEIGHT_M)
        ) {
            resultMessage = ResultMessage(
                "Nhập chiều cao camera từ ${metersText(MIN_CAMERA_HEIGHT_M)} " +
                        "đến ${metersText(MAX_CAMERA_HEIGHT_M)} m, hoặc để trống",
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

                val focal =
                    DistanceEstimator.focalFromKnownDistance(
                        knownDistanceMeters = knownDistance,
                        boxHeightPx = measurement.averagePx,
                        realHeightMeters = realHeight
                    )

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
                                "chiều cao camera và chiều cao xe. Chưa lưu gì",
                        isError = true
                    )
                    return
                }

                AppSettings.updateCalibratedFocalPx(focal)

                // Hiệu chỉnh lại mà không nhập chiều cao camera thì xoá đường chân trời cũ,
                // vì nó gắn với góc gắn điện thoại lúc trước
                AppSettings.updateCameraGeometry(geometry)

                val heightNote =
                    if (vehicleHeight != null) {
                        String.format(VietnameseLocale, "xe cao %.2f m", vehicleHeight)
                    } else {
                        String.format(
                            VietnameseLocale,
                            "H mặc định %.2f m",
                            target.vehicleClass.realHeightMeters
                        )
                    }

                val geometryNote =
                    geometry?.horizonY(frame.frameWidth, frame.frameHeight)?.let {
                        String.format(VietnameseLocale, ", đường chân trời y = %.2f", it)
                    } ?: ", chưa hiệu chỉnh vị trí camera"

                resultMessage = ResultMessage(
                    "Đã lưu f = ${focal.roundToInt()} px " +
                            "(${target.vehicleClass.displayName}, $heightNote, " +
                            "đo trên ${measurement.frames} khung hình)$geometryNote",
                    isError = false
                )
            }
        }
    }

    val savedFocal = AppSettings.calibratedFocalPx
    val savedGeometry = AppSettings.cameraGeometry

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
                    text = "Gắn điện thoại nằm ngang trên giá, đúng vị trí và góc như khi lái " +
                            "(đổi góc gắn thì hiệu chỉnh lại). Đỗ một xe phía trước ở khoảng " +
                            "cách đã đo, ví dụ 10 m, chờ khung xe hiện rồi nhập khoảng cách. " +
                            "Đo thêm chiều cao thật của xe mẫu và chiều cao camera so với mặt " +
                            "đường để app đo được chiều cao từng người, từng xe (trẻ em, xe " +
                            "cao) thay vì dùng chiều cao trung bình.",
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

                Text(
                    text = geometryText(savedGeometry, scene.geometryApplied),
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
                        "Đo từ điện thoại (camera) tới đuôi xe mẫu, từ " +
                                "${MIN_KNOWN_DISTANCE_M.roundToInt()} " +
                                "đến ${MAX_KNOWN_DISTANCE_M.roundToInt()} m"
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = vehicleHeightText,
                onValueChange = { vehicleHeightText = it },
                label = { Text("Chiều cao xe mẫu (m)") },
                supportingText = {
                    Text("Đo từ mặt đường tới nóc xe; để trống thì dùng H mặc định của lớp")
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = cameraHeightText,
                onValueChange = { cameraHeightText = it },
                label = { Text("Chiều cao camera so với mặt đường (m)") },
                supportingText = {
                    Text("Để trống thì không đo chiều cao từng đối tượng")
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
                    AppSettings.updateCameraGeometry(null)

                    resultMessage = ResultMessage(
                        "Đã đặt lại, đang dùng ước lượng mặc định",
                        isError = false
                    )
                },
                enabled = savedFocal != null || savedGeometry != null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Đặt lại mặc định")
            }

            SectionCard(title = "Đầu xe") {
                Text(
                    text = "Va chạm xảy ra ở mũi xe, không phải ở camera. Đo theo phương " +
                            "ngang từ điện thoại tới cản trước (xe con thường 1,8–2,3 m). " +
                            "Khi lái, khoảng cách và TTC được trừ đi đoạn này. Khoảng cách " +
                            "ở mục Trạng thái phía trên vẫn tính từ camera.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = bumperOffsetText,
                    onValueChange = { bumperOffsetText = it },
                    label = { Text("Camera → mũi xe (m)") },
                    supportingText = {
                        Text(
                            "Mặc định ${metersText(AppSettings.DEFAULT_BUMPER_OFFSET_M)} m; " +
                                    "0 = tính từ camera"
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )

                bumperMessage?.let { message ->
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (message.isError) StatusDanger else StatusGood
                    )
                }

                OutlinedButton(
                    onClick = ::saveBumperOffset,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Lưu khoảng cách đầu xe")
                }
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

private fun parseMeters(text: String): Double? =
    text.trim().replace(',', '.').toDoubleOrNull()

private fun metersText(value: Double): String =
    String.format(VietnameseLocale, "%.1f", value)

private fun geometryText(saved: CameraGeometry?, applied: Boolean): String =
    when {
        saved == null ->
            "Chưa hiệu chỉnh vị trí camera, dùng chiều cao trung bình theo lớp"

        applied ->
            String.format(
                VietnameseLocale,
                "Camera cao %.2f m, đang đo chiều cao từng đối tượng",
                saved.cameraHeightMeters
            )

        // Bản cũ chưa khoá hướng: có thể đã hiệu chỉnh lúc máy dọc
        !saved.landscape ->
            "Vị trí camera đã lưu lúc máy dọc, không dùng được khi lái (máy ngang): " +
                    "hãy hiệu chỉnh lại"

        else ->
            String.format(
                VietnameseLocale,
                "Đã lưu vị trí camera (cao %.2f m), chờ khung hình để áp dụng",
                saved.cameraHeightMeters
            )
    }

private fun focalText(saved: Double?, current: Double?): String =
    when {
        saved != null -> "f đã lưu: ${saved.roundToInt()} px"

        current != null ->
            "Chưa hiệu chỉnh, đang dùng f mặc định ≈ ${current.roundToInt()} px"

        else -> "Chưa hiệu chỉnh, đang dùng ước lượng mặc định"
    }
