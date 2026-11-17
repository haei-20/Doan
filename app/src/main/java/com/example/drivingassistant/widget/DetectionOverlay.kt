package com.example.drivingassistant.widget

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.drivingassistant.collision.CollisionSceneState
import com.example.drivingassistant.collision.FrontZone
import com.example.drivingassistant.collision.HeightSource
import com.example.drivingassistant.collision.TrackedObject
import com.example.drivingassistant.collision.TtcStatus
import com.example.drivingassistant.collision.VehicleFrame
import com.example.drivingassistant.detection.DetectionResult
import com.example.drivingassistant.detection.TrafficLightColor
import com.example.drivingassistant.detection.TrafficSignCatalog
import com.example.drivingassistant.model.WarningSeverity
import java.util.Locale
import kotlin.math.max

// Màu khung xe: nguy hiểm, chú ý, bình thường
private val VehicleDangerColor = Color(0xFFFF3B30)
private val VehicleAttentionColor = Color(0xFFFFB020)
private val VehicleNeutralColor = Color(0xFFCFD8DC)

private val VietnameseLocale = Locale.forLanguageTag("vi")

/**
 * Vẽ khung các đối tượng nhận diện được lên trên CameraPreview.
 * Tính toạ độ theo cùng kiểu FILL_CENTER của PreviewView.
 *
 * result: biển báo / đèn. vehicleFrame + scene: các xe đang được theo dõi
 * và vùng làn trước mặt (vẽ để người dùng chỉnh góc gắn điện thoại).
 */
@Composable
fun DetectionOverlay(
    result: DetectionResult?,
    modifier: Modifier = Modifier,
    vehicleFrame: VehicleFrame? = null,
    scene: CollisionSceneState? = null
) {
    Canvas(
        modifier = modifier.fillMaxSize()
    ) {
        val labelPaint = android.graphics.Paint().apply {
            color = android.graphics.Color.WHITE
            textSize = 12.sp.toPx()
            isAntiAlias = true
            isFakeBoldText = true
        }

        val labelBackground = android.graphics.Paint()

        if (result != null && result.frameWidth > 0 && result.frameHeight > 0) {
            drawSigns(result, labelPaint, labelBackground)
        }

        if (
            vehicleFrame != null && scene != null &&
            vehicleFrame.frameWidth > 0 && vehicleFrame.frameHeight > 0
        ) {
            drawVehicles(vehicleFrame, scene, scene.frontZone, labelPaint, labelBackground)
        }
    }
}

private fun DrawScope.drawSigns(
    result: DetectionResult,
    labelPaint: android.graphics.Paint,
    labelBackground: android.graphics.Paint
) {
    // FILL_CENTER: phóng to cho phủ kín màn hình, phần thừa bị cắt đều 2 bên
    val scale =
        max(
            size.width / result.frameWidth,
            size.height / result.frameHeight
        )

    val offsetX = (size.width - result.frameWidth * scale) / 2f
    val offsetY = (size.height - result.frameHeight * scale) / 2f

    result.detections.forEach { detection ->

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

        drawLabeledBox(
            left = offsetX + detection.box.left * result.frameWidth * scale,
            top = offsetY + detection.box.top * result.frameHeight * scale,
            right = offsetX + detection.box.right * result.frameWidth * scale,
            bottom = offsetY + detection.box.bottom * result.frameHeight * scale,
            color = color,
            text = text,
            labelPaint = labelPaint,
            labelBackground = labelBackground
        )
    }
}

private fun DrawScope.drawVehicles(
    frame: VehicleFrame,
    scene: CollisionSceneState,
    frontZone: FrontZone,
    labelPaint: android.graphics.Paint,
    labelBackground: android.graphics.Paint
) {
    val scale =
        max(
            size.width / frame.frameWidth,
            size.height / frame.frameHeight
        )

    val offsetX = (size.width - frame.frameWidth * scale) / 2f
    val offsetY = (size.height - frame.frameHeight * scale) / 2f

    fun screenX(normalized: Float) = offsetX + normalized * frame.frameWidth * scale
    fun screenY(normalized: Float) = offsetY + normalized * frame.frameHeight * scale

    // Vùng làn trước mặt: đường viền mảnh, mờ
    val corners = frontZone.corners()

    val zonePath =
        Path().apply {
            corners.forEachIndexed { index, (x, y) ->
                if (index == 0) {
                    moveTo(screenX(x), screenY(y))
                } else {
                    lineTo(screenX(x), screenY(y))
                }
            }
            close()
        }

    drawPath(
        path = zonePath,
        color = Color.White.copy(alpha = 0.35f),
        style = Stroke(width = 1.dp.toPx())
    )

    scene.objects.forEach { obj ->

        val color = vehicleColor(obj, scene)

        drawLabeledBox(
            left = screenX(obj.box.left),
            top = screenY(obj.box.top),
            right = screenX(obj.box.right),
            bottom = screenY(obj.box.bottom),
            color = color,
            text = vehicleLabel(obj),
            labelPaint = labelPaint,
            labelBackground = labelBackground,
            darkText = color != VehicleDangerColor
        )
    }
}

/**
 * Đỏ: đối tượng gây cảnh báo va chạm mức nguy hiểm.
 * Hổ phách: đối tượng cảnh báo va chạm mức chú ý hoặc đối tượng vi phạm khoảng cách an toàn.
 */
private fun vehicleColor(obj: TrackedObject, scene: CollisionSceneState): Color {

    val collision = scene.collisionRisk

    if (collision != null && collision.target.trackId == obj.trackId) {
        return if (collision.severity == WarningSeverity.DANGER) {
            VehicleDangerColor
        } else {
            VehicleAttentionColor
        }
    }

    if (scene.distanceRisk?.target?.trackId == obj.trackId) {
        return VehicleAttentionColor
    }

    return VehicleNeutralColor
}

private fun vehicleLabel(obj: TrackedObject): String {

    val builder = StringBuilder("#${obj.trackId} ${obj.vehicleClass.displayName}")

    obj.motion.distanceMeters?.let {
        builder.append(String.format(VietnameseLocale, " %.0f m", it))
    }

    // Chiều cao đo riêng cho đối tượng này (đã hiệu chỉnh vị trí camera)
    if (obj.height.source == HeightSource.MEASURED) {
        builder.append(String.format(VietnameseLocale, " · cao %.1f m", obj.height.meters))
    }

    if (obj.motion.ttcStatus == TtcStatus.VALID) {
        obj.motion.ttcSeconds?.let {
            builder.append(String.format(VietnameseLocale, " · TTC %.1f s", it))
        }
    }

    return builder.toString()
}

private fun DrawScope.drawLabeledBox(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    color: Color,
    text: String,
    labelPaint: android.graphics.Paint,
    labelBackground: android.graphics.Paint,
    // Nền nhạt (xám nhạt, hổ phách) cần chữ tối mới đọc được
    darkText: Boolean = false
) {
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

    labelPaint.color =
        if (darkText) android.graphics.Color.BLACK else android.graphics.Color.WHITE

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
