package com.example.drivingassistant.widget

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.drivingassistant.detection.DetectionResult
import com.example.drivingassistant.detection.TrafficLightColor
import com.example.drivingassistant.detection.TrafficSignCatalog
import kotlin.math.max

/**
 * Vẽ khung các đối tượng nhận diện được lên trên CameraPreview.
 * Tính toạ độ theo cùng kiểu FILL_CENTER của PreviewView.
 */
@Composable
fun DetectionOverlay(
    result: DetectionResult?,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier.fillMaxSize()
    ) {
        if (result == null || result.frameWidth == 0 || result.frameHeight == 0) {
            return@Canvas
        }

        // FILL_CENTER: phóng to cho phủ kín màn hình, phần thừa bị cắt đều 2 bên
        val scale =
            max(
                size.width / result.frameWidth,
                size.height / result.frameHeight
            )

        val offsetX = (size.width - result.frameWidth * scale) / 2f
        val offsetY = (size.height - result.frameHeight * scale) / 2f

        val labelPaint = android.graphics.Paint().apply {
            color = android.graphics.Color.WHITE
            textSize = 12.sp.toPx()
            isAntiAlias = true
            isFakeBoldText = true
        }

        val labelBackground = android.graphics.Paint()

        val signs =
            result.detections.map { detection ->

                val color =
                    when (TrafficSignCatalog.lightColor(detection.label)) {
                        TrafficLightColor.RED -> Color(0xFFFF3B30)
                        TrafficLightColor.YELLOW -> Color(0xFFFFCC00)
                        TrafficLightColor.GREEN -> Color(0xFF34C759)
                        null -> Color(0xFF00B0FF)
                    }

                // Đèn ghi màu đèn, biển báo ghi mã biển cho gọn
                val text =
                    if (TrafficSignCatalog.isTrafficLight(detection.label)) {
                        TrafficSignCatalog.displayName(detection.label)
                    } else {
                        TrafficSignCatalog.signCode(detection.label)
                    }

                Triple(detection, color, text)
            }

        // Xe / người: màu cam, nhãn kèm khoảng cách Z
        val obstacles =
            result.obstacles.map { detection ->
                Triple(
                    detection,
                    Color(0xFFFF9500),
                    "${detection.label} ${"%.1f".format(detection.distanceM ?: 0f)} m"
                )
            }

        (obstacles + signs).forEach { (detection, color, text) ->

            val left = offsetX + detection.box.left * result.frameWidth * scale
            val top = offsetY + detection.box.top * result.frameHeight * scale
            val right = offsetX + detection.box.right * result.frameWidth * scale
            val bottom = offsetY + detection.box.bottom * result.frameHeight * scale

            drawRect(
                color = color,
                topLeft = Offset(left, top),
                size = Size(right - left, bottom - top),
                style = Stroke(width = 2.dp.toPx())
            )

            val textWidth = labelPaint.measureText(text)
            val textHeight = labelPaint.textSize
            val padding = 3.dp.toPx()
            val labelTop = (top - textHeight - 2 * padding).coerceAtLeast(0f)

            labelBackground.color = android.graphics.Color.argb(
                200,
                (color.red * 255).toInt(),
                (color.green * 255).toInt(),
                (color.blue * 255).toInt()
            )

            drawContext.canvas.nativeCanvas.apply {
                drawRect(
                    left,
                    labelTop,
                    left + textWidth + 2 * padding,
                    labelTop + textHeight + 2 * padding,
                    labelBackground
                )

                drawText(
                    text,
                    left + padding,
                    labelTop + padding + textHeight * 0.85f,
                    labelPaint
                )
            }
        }
    }
}
