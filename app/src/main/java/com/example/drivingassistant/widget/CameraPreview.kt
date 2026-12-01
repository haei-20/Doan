package com.example.drivingassistant.widget

import android.graphics.Bitmap
import android.graphics.Matrix
import android.hardware.camera2.CameraCharacteristics
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.CameraInfo
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.drivingassistant.collision.CameraIntrinsics
import com.example.drivingassistant.detection.PerfLogger
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.max

/**
 * 1 khung hình camera đã xoay đúng chiều và cắt theo vùng đang hiển thị.
 *
 * bitmap: dùng chung cho nhiều bộ phân tích, chỉ đọc, không sửa, không recycle.
 * timestampMs: thời gian cảm biến của khung hình (ms), chỉ dùng hiệu giữa các khung.
 * sourceLongSidePx: cạnh dài của ảnh camera trước khi cắt.
 * deviceFocalPx: tiêu cự (pixel) của khung hình, tính từ thông số máy báo; null khi chưa
 * đọc được hoặc máy không báo.
 */
data class CameraFrame(
    val bitmap: Bitmap,
    val timestampMs: Long,
    val sourceLongSidePx: Int,
    val deviceFocalPx: Double? = null
)

/**
 * analysisExecutor + onFrame: nếu truyền vào thì mỗi khung hình camera
 * (đã xoay đúng chiều, cắt theo đúng vùng đang hiển thị) được gửi cho onFrame
 * trên analysisExecutor. Khung hình cũ bị bỏ qua nếu xử lý chưa xong.
 */
@Composable
fun CameraPreview(
    modifier: Modifier = Modifier,
    analysisExecutor: Executor? = null,
    onFrame: ((CameraFrame) -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val currentOnFrame by rememberUpdatedState(onFrame)

    val intrinsicsReader = remember { IntrinsicsReader() }

    // Thời gian chuyển ảnh camera -> Bitmap và số khung hình camera đưa vào mỗi giây
    // (lọc Logcat theo tag "CameraFrame"); chỉ dùng trên analysisExecutor
    val cameraPerfLogger = remember {
        PerfLogger("CameraFrame", listOf("Chuyển ảnh camera"))
    }

    val cameraController = remember {
        LifecycleCameraController(context).apply {

            cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

            if (analysisExecutor != null) {

                // Chỉ xem trước + phân tích ảnh, không bật chụp ảnh (app không chụp)
                setEnabledUseCases(
                    CameraController.IMAGE_ANALYSIS
                )

                imageAnalysisBackpressureStrategy =
                    ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST

                imageAnalysisOutputImageFormat =
                    ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888

                setImageAnalysisAnalyzer(analysisExecutor) { image ->
                    try {
                        // Camera đã mở (đang có khung hình) thì mới đọc được thông số
                        intrinsicsReader.requestIfNeeded(this)

                        val convertStart = System.nanoTime()
                        val bitmap = image.toUprightBitmap()
                        cameraPerfLogger.add(
                            (System.nanoTime() - convertStart) / 1_000_000f
                        )

                        currentOnFrame?.invoke(
                            CameraFrame(
                                bitmap = bitmap,
                                timestampMs = image.imageInfo.timestamp / 1_000_000L,
                                sourceLongSidePx = max(image.width, image.height),
                                deviceFocalPx =
                                    intrinsicsReader.intrinsics?.focalPx(image.width, image.height)
                            )
                        )
                    } finally {
                        image.close()
                    }
                }

            } else {

                setEnabledUseCases(
                    CameraController.IMAGE_CAPTURE
                )
            }
        }
    }

    DisposableEffect(lifecycleOwner) {

        cameraController.bindToLifecycle(lifecycleOwner)

        onDispose {
            cameraController.clearImageAnalysisAnalyzer()
            cameraController.unbind()
        }
    }

    AndroidView(
        modifier = modifier.fillMaxSize(),
        factory = { context ->
            PreviewView(context).apply {

                scaleType = PreviewView.ScaleType.FILL_CENTER

                controller = cameraController
            }
        }
    )
}

/**
 * Đọc thông số ống kính / cảm biến của camera đang mở 1 lần.
 * [requestIfNeeded] gọi từ luồng phân tích ảnh; việc đọc chạy trên luồng chính
 * vì CameraController chỉ được dùng trên luồng chính.
 */
private class IntrinsicsReader {

    @Volatile
    var intrinsics: CameraIntrinsics? = null
        private set

    // Đã đọc xong (có hoặc máy không báo) thì không đọc lại
    @Volatile
    private var done = false

    private val pending = AtomicBoolean(false)

    fun requestIfNeeded(controller: CameraController) {

        if (done || !pending.compareAndSet(false, true)) {
            return
        }

        mainHandler.post {
            try {
                val info = controller.cameraInfo

                // null: camera chưa sẵn sàng, khung hình sau thử lại
                if (info != null) {
                    intrinsics = readIntrinsics(info)
                    done = true

                    Log.i(
                        TAG,
                        intrinsics?.let { "Thông số camera: $it" }
                            ?: "Máy không báo đủ thông số ống kính, dùng tiêu cự hiệu chỉnh / ước lượng"
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Không đọc được thông số camera", e)
                done = true
            } finally {
                pending.set(false)
            }
        }
    }

    private companion object {
        const val TAG = "CameraPreview"
        val mainHandler = Handler(Looper.getMainLooper())
    }
}

@OptIn(ExperimentalCamera2Interop::class)
private fun readIntrinsics(info: CameraInfo): CameraIntrinsics? {

    val camera2 = Camera2CameraInfo.from(info)

    val focal =
        camera2.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
            ?.firstOrNull() ?: return null

    val physical =
        camera2.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
            ?: return null

    val pixelArray =
        camera2.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE)
            ?: return null

    val active =
        camera2.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE)
            ?: return null

    return CameraIntrinsics(
        focalLengthMm = focal.toDouble(),
        sensorWidthMm = physical.width.toDouble(),
        sensorHeightMm = physical.height.toDouble(),
        pixelArrayWidth = pixelArray.width,
        pixelArrayHeight = pixelArray.height,
        activeWidth = active.width(),
        activeHeight = active.height()
    )
}

/**
 * Cắt theo cropRect (vùng khớp với khung xem trước)
 * rồi xoay theo hướng cầm máy.
 */
private fun ImageProxy.toUprightBitmap(): Bitmap {

    val source = toBitmap()
    val crop = cropRect

    val matrix = Matrix().apply {
        postRotate(imageInfo.rotationDegrees.toFloat())
    }

    return Bitmap.createBitmap(
        source,
        crop.left,
        crop.top,
        crop.width(),
        crop.height(),
        matrix,
        true
    )
}
