package com.example.drivingassistant.screen.calibration

import com.example.drivingassistant.ui.theme.goodText
import com.example.drivingassistant.ui.theme.dangerText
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
import androidx.compose.runtime.DisposableEffect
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
import com.example.drivingassistant.collision.BoxHeightAverager
import com.example.drivingassistant.collision.CameraGeometry
import com.example.drivingassistant.collision.CollisionSceneState
import com.example.drivingassistant.collision.DistanceEstimator
import com.example.drivingassistant.collision.FocalSource
import com.example.drivingassistant.collision.HeightMeasurement
import com.example.drivingassistant.collision.VehicleFrame
import com.example.drivingassistant.collision.selectCalibrationTarget
import com.example.drivingassistant.data.local.AppSettings
import com.example.drivingassistant.data.local.VehicleProfile
import com.example.drivingassistant.detection.VehicleAnalyzer
import com.example.drivingassistant.ui.LockLandscapeOrientation
import com.example.drivingassistant.ui.components.ScreenHeader
import com.example.drivingassistant.ui.theme.StatusDanger
import com.example.drivingassistant.ui.theme.StatusGood
import com.example.drivingassistant.widget.CameraPreview
import com.example.drivingassistant.widget.DetectionOverlay
import java.util.Locale
import java.util.concurrent.Executors
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

// Khoảng cách xe mẫu cho phép nhập (mét)
private const val MIN_KNOWN_DISTANCE_M = 2.0
private const val MAX_KNOWN_DISTANCE_M = 50.0
private const val DEFAULT_KNOWN_DISTANCE_TEXT = "10"

// Cần ít nhất ngần này khung hình của cùng 1 xe mới đủ tin để lấy trung bình
private const val MIN_CALIBRATION_FRAMES = 3

private val VietnameseLocale = Locale.forLanguageTag("vi")

/**
 * Hiệu chỉnh cho cách tính khoảng cách bằng đường chân trời
 * ([com.example.drivingassistant.data.local.DistanceMethod.HORIZON]), cho xe đang chọn.
 *
 * Người dùng nhập chiều cao camera (bắt buộc) và chiều cao xe mẫu (để trống thì dùng H
 * trung bình của loại xe), đỗ 1 ô tô phía trước rồi bấm Hiệu chỉnh. App lấy chiều cao và
 * đáy hộp của xe mẫu trung bình qua vài khung hình, tính đường chân trời ([CameraGeometry])
 * và lưu vào hồ sơ xe. Máy không báo tiêu cự thì hỏi thêm khoảng cách đã đo tới xe mẫu để
 * suy ra f = d × h / H.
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

    // Điền sẵn số đã dùng ở lần hiệu chỉnh trước của xe này
    var cameraHeightText by remember {
        mutableStateOf(AppSettings.activeVehicle?.cameraHeightMeters?.let(::metersText) ?: "")
    }

    var referenceHeightText by remember {
        mutableStateOf(AppSettings.activeVehicle?.referenceHeightMeters?.let(::metersText) ?: "")
    }
    var resultMessage by remember { mutableStateOf<ResultMessage?>(null) }

    val averager = remember { BoxHeightAverager() }

    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    val analyzer = remember {
        VehicleAnalyzer(
            context = context.applicationContext,

            egoSpeedKmh = { 0f },

            // Luôn dùng hiệu chỉnh đã lưu (bất kể cách tính đang chọn) để khoảng cách trên
            // khung xe đổi ngay sau khi hiệu chỉnh, người dùng tự kiểm tra được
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

        if (AppSettings.activeVehicle == null) {
            resultMessage = ResultMessage("Chưa chọn xe. Thêm xe ở Trang chủ.", isError = true)
            return
        }

        val cameraHeight = VehicleProfile.parseMeters(cameraHeightText)
        val referenceHeight = VehicleProfile.parseMeters(referenceHeightText)

        val inputError =
            VehicleProfile.validateCalibration(
                cameraHeightMeters = cameraHeight,
                referenceHeightMeters = referenceHeight,
                referenceHeightBlank = referenceHeightText.isBlank()
            )

        if (inputError != null || cameraHeight == null) {
            resultMessage = ResultMessage(inputError ?: "Nhập chiều cao camera", isError = true)
            return
        }

        val knownDistance = VehicleProfile.parseMeters(distanceText)

        if (
            !deviceFocalInUse &&
            (knownDistance == null ||
                    knownDistance < MIN_KNOWN_DISTANCE_M ||
                    knownDistance > MAX_KNOWN_DISTANCE_M)
        ) {
            resultMessage = ResultMessage(
                "Nhập khoảng cách tới xe mẫu từ ${MIN_KNOWN_DISTANCE_M.roundToInt()} " +
                        "đến ${MAX_KNOWN_DISTANCE_M.roundToInt()} m",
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

                val realHeight = referenceHeight ?: target.vehicleClass.realHeightMeters

                val geometry =
                    CameraGeometry.fromCalibration(
                        boxBottomPx = measurement.averageBottomPx,
                        boxHeightPx = measurement.averagePx,
                        frameWidthPx = frame.frameWidth,
                        frameHeightPx = frame.frameHeight,
                        cameraHeightMeters = cameraHeight,
                        vehicleHeightMeters = realHeight
                    )

                if (geometry == null) {
                    resultMessage = ResultMessage(
                        "Đường chân trời tính ra nằm ngoài khung hình, hãy kiểm tra " +
                                "chiều cao camera và chiều cao xe mẫu. Chưa lưu gì",
                        isError = true
                    )
                    return
                }

                // null: dùng tiêu cự máy báo, không tính từ khoảng cách. Dùng tiêu cự máy thì
                // xoá f hiệu chỉnh cũ để nó không còn được dùng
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

                AppSettings.updateCalibratedFocalPx(focal)
                AppSettings.saveCalibration(cameraHeight, referenceHeight, geometry)

                resultMessage = ResultMessage(
                    "Đã hiệu chỉnh xong. Kiểm tra khoảng cách trên khung xe rồi quay lại.",
                    isError = false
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
                    "Gắn điện thoại lên giá như khi lái, đỗ một ô tô phía trước nằm trọn " +
                            "trong khung hình, nhập các số đo rồi bấm Hiệu chỉnh.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Chỉ hiện khi có vấn đề
            val warning =
                modelError ?: if (vehicle == null) "Chưa chọn xe. Thêm xe ở Trang chủ." else null

            if (warning != null) {
                Text(
                    text = warning,
                    style = MaterialTheme.typography.bodyMedium,
                    color = dangerText()
                )
            }

            OutlinedTextField(
                value = cameraHeightText,
                onValueChange = { cameraHeightText = it; resultMessage = null },
                label = { Text("Chiều cao camera (m)") },
                supportingText = { Text("Từ mặt đường lên tới điện thoại trên giá") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .keepAboveKeyboard()
            )

            OutlinedTextField(
                value = referenceHeightText,
                onValueChange = { referenceHeightText = it; resultMessage = null },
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
            if (!deviceFocalInUse) OutlinedTextField(
                value = distanceText,
                onValueChange = { distanceText = it },
                label = { Text("Khoảng cách đã đo (m)") },
                supportingText = { Text("Từ điện thoại tới đuôi xe") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .keepAboveKeyboard()
            )

            resultMessage?.let { message ->
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (message.isError) dangerText() else goodText()
                )
            }

            Button(
                onClick = ::calibrate,
                // Không có model thì không có khung xe để đo
                enabled = modelError == null && hasCameraPermission && vehicle != null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Hiệu chỉnh")
            }

            OutlinedButton(
                onClick = {
                    AppSettings.updateCalibratedFocalPx(null)
                    AppSettings.clearCalibration()

                    resultMessage = ResultMessage(
                        "Đã xoá hiệu chỉnh. Khi lái sẽ dùng chiều cao trung bình cho tới " +
                                "khi hiệu chỉnh lại",
                        isError = false
                    )
                },
                enabled = savedFocal != null || savedGeometry != null,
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
                        subtitle = vehicle?.let { "Xe: ${it.name}" },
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

private data class ResultMessage(
    val text: String,
    val isError: Boolean
)

private fun metersText(value: Double): String =
    String.format(VietnameseLocale, "%.2f", value)
        .trimEnd('0')
        .trimEnd(',', '.')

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
