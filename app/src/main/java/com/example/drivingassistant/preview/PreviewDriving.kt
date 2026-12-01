package com.example.drivingassistant.preview

import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import com.example.drivingassistant.collision.CollisionRiskEvaluator
import com.example.drivingassistant.collision.CollisionSceneState
import com.example.drivingassistant.collision.MotionState
import com.example.drivingassistant.collision.NormBox
import com.example.drivingassistant.collision.TrackedObject
import com.example.drivingassistant.collision.TtcStatus
import com.example.drivingassistant.collision.VehicleClass
import com.example.drivingassistant.collision.VehicleFrame
import com.example.drivingassistant.detection.Detection
import com.example.drivingassistant.detection.DetectionResult

/** Cảnh lái xe mẫu cho @Preview, thay cho camera và hai model. */
internal object PreviewDriving {

    private const val FRAME_WIDTH = 1280
    private const val FRAME_HEIGHT = 720

    // Hộp xe vẽ đúng tỉ lệ d = f × H / h với tiêu cự ước lượng (0,75 × cạnh dài ảnh)
    private const val FOCAL_PX = 0.75 * FRAME_WIDTH

    // Khoảng cách tính tới mũi xe, còn hộp vẽ theo khoảng cách tính từ camera
    private const val BUMPER_OFFSET_M = 2.0

    val vehicleFrame =
        VehicleFrame(
            detections = emptyList(),
            frameWidth = FRAME_WIDTH,
            frameHeight = FRAME_HEIGHT,
            sourceLongSidePx = FRAME_WIDTH,
            timestampMs = 0L,
            inferenceTimeMs = 0L
        )

    /**
     * 1 ô tô trước mặt. Mức nguy cơ do [CollisionRiskEvaluator] thật tính ra.
     * closingMps: tốc độ lại gần (m/s), 0 = giữ nguyên khoảng cách.
     */
    fun scene(
        distanceMeters: Double,
        closingMps: Double,
        speedKmh: Float
    ): CollisionSceneState {

        val approaching = closingMps > 0.0

        val heightNorm =
            (FOCAL_PX * VehicleClass.CAR.realHeightMeters /
                    (distanceMeters + BUMPER_OFFSET_M) / FRAME_HEIGHT).toFloat()

        val halfWidthNorm = heightNorm * FRAME_HEIGHT * 0.6f / FRAME_WIDTH
        val bottom = 0.50f + heightNorm * 0.85f

        val car = TrackedObject(
            trackId = 1,
            vehicleClass = VehicleClass.CAR,
            confidence = 0.9f,
            box = NormBox(0.5f - halfWidthNorm, bottom - heightNorm, 0.5f + halfWidthNorm, bottom),
            inFrontZone = true,
            motion = MotionState(
                distanceMeters = distanceMeters,
                closingSpeedMps = closingMps,
                ttcSeconds = if (approaching) distanceMeters / closingMps else null,
                ttcStatus = if (approaching) TtcStatus.VALID else TtcStatus.NOT_APPROACHING
            )
        )

        val evaluator = CollisionRiskEvaluator()
        val objects = listOf(car)
        val lead = evaluator.leadVehicle(objects)

        return CollisionSceneState(
            objects = objects,
            leadVehicle = lead,
            collisionRisk = evaluator.collisionRisk(objects),
            distanceRisk = evaluator.distanceRisk(lead, speedKmh),
            bumperOffsetMeters = BUMPER_OFFSET_M
        )
    }

    /** Biển báo / đèn theo nhãn trong labels.txt, đặt cạnh nhau bên phải khung hình. */
    fun signs(labels: List<String>): List<Detection> =
        labels.mapIndexed { index, label ->
            val left = 0.74f + index * 0.07f

            Detection(
                classId = index,
                label = label,
                confidence = 0.8f,
                box = RectF(left, 0.30f, left + 0.045f, 0.38f)
            )
        }

    fun result(signs: List<Detection>) =
        DetectionResult(
            detections = signs,
            frameWidth = FRAME_WIDTH,
            frameHeight = FRAME_HEIGHT,
            inferenceTimeMs = 0L
        )
}

/** Nền đường vẽ tay thay cho hình camera. */
@Composable
internal fun PreviewRoad() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val horizon = size.height * 0.5f

        drawRect(Color(0xFF9DB7CF), size = Size(size.width, horizon))

        drawRect(
            Color(0xFF6F7F5C),
            topLeft = Offset(0f, horizon),
            size = Size(size.width, size.height - horizon)
        )

        drawPath(
            Path().apply {
                moveTo(size.width * 0.47f, horizon)
                lineTo(size.width * 0.53f, horizon)
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            },
            Color(0xFF4A4F55)
        )
    }
}
