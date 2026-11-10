package com.example.drivingassistant.widget

import android.graphics.Bitmap
import android.graphics.Matrix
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
import java.util.concurrent.Executor
import kotlin.math.max

/**
 * 1 khung hình camera đã xoay đúng chiều và cắt theo vùng đang hiển thị.
 *
 * bitmap: dùng chung cho nhiều bộ phân tích, chỉ đọc, không sửa, không recycle.
 * timestampMs: thời gian cảm biến của khung hình (ms), chỉ dùng hiệu giữa các khung.
 * sourceLongSidePx: cạnh dài của ảnh camera trước khi cắt.
 */
data class CameraFrame(
    val bitmap: Bitmap,
    val timestampMs: Long,
    val sourceLongSidePx: Int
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
                        currentOnFrame?.invoke(
                            CameraFrame(
                                bitmap = image.toUprightBitmap(),
                                timestampMs = image.imageInfo.timestamp / 1_000_000L,
                                sourceLongSidePx = max(image.width, image.height)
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
