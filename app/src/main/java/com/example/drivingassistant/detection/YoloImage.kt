package com.example.drivingassistant.detection

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import java.nio.FloatBuffer
import kotlin.math.max
import kotlin.math.min

/**
 * Tỉ lệ thu nhỏ và phần đệm của 1 lần letterbox,
 * dùng để đưa toạ độ từ ảnh vuông của model về khung hình gốc.
 */
data class Letterbox(
    val scale: Float,
    val padX: Float,
    val padY: Float
)

/**
 * Letterbox giống Ultralytics: thu nhỏ giữ nguyên tỉ lệ, phần thừa tô xám 114,
 * ghi ra tensor NCHW float32 RGB 0..1.
 *
 * Dùng chung cho mọi model YOLO của app. Không thread-safe:
 * mỗi detector giữ 1 bản riêng và chỉ gọi trên luồng phân tích ảnh.
 */
class YoloLetterboxer(
    val inputSize: Int
) {

    private val letterboxBitmap =
        Bitmap.createBitmap(
            inputSize,
            inputSize,
            Bitmap.Config.ARGB_8888
        )

    private val letterboxCanvas = Canvas(letterboxBitmap)

    private val letterboxPaint =
        Paint(Paint.FILTER_BITMAP_FLAG)

    private val pixels = IntArray(inputSize * inputSize)

    /**
     * Ghi khung hình vào [floats] (đủ 3 * inputSize * inputSize phần tử).
     */
    fun fill(bitmap: Bitmap, floats: FloatBuffer): Letterbox {

        val scale =
            min(
                inputSize.toFloat() / bitmap.width,
                inputSize.toFloat() / bitmap.height
            )

        val newWidth = bitmap.width * scale
        val newHeight = bitmap.height * scale

        val padX = (inputSize - newWidth) / 2f
        val padY = (inputSize - newHeight) / 2f

        letterboxCanvas.drawColor(
            Color.rgb(PAD_VALUE, PAD_VALUE, PAD_VALUE)
        )

        letterboxCanvas.drawBitmap(
            bitmap,
            null,
            RectF(
                padX,
                padY,
                padX + newWidth,
                padY + newHeight
            ),
            letterboxPaint
        )

        letterboxBitmap.getPixels(
            pixels,
            0,
            inputSize,
            0,
            0,
            inputSize,
            inputSize
        )

        // NCHW: toàn bộ kênh R, rồi G, rồi B
        val planeSize = inputSize * inputSize

        for (i in 0 until planeSize) {
            val pixel = pixels[i]

            floats.put(i, ((pixel shr 16) and 0xFF) / 255f)
            floats.put(planeSize + i, ((pixel shr 8) and 0xFF) / 255f)
            floats.put(2 * planeSize + i, (pixel and 0xFF) / 255f)
        }

        return Letterbox(scale, padX, padY)
    }

    fun close() {
        letterboxBitmap.recycle()
    }

    companion object {
        private const val PAD_VALUE = 114
    }
}

/**
 * Đổi box cx, cy, w, h (pixel trên ảnh vuông của model)
 * về toạ độ chuẩn hoá 0..1 theo khung hình gốc.
 */
fun Letterbox.toFrameBox(
    cx: Float,
    cy: Float,
    w: Float,
    h: Float,
    frameWidth: Int,
    frameHeight: Int
): RectF {

    val left = ((cx - w / 2f - padX) / scale) / frameWidth
    val top = ((cy - h / 2f - padY) / scale) / frameHeight
    val right = ((cx + w / 2f - padX) / scale) / frameWidth
    val bottom = ((cy + h / 2f - padY) / scale) / frameHeight

    return RectF(
        left.coerceIn(0f, 1f),
        top.coerceIn(0f, 1f),
        right.coerceIn(0f, 1f),
        bottom.coerceIn(0f, 1f)
    )
}

/**
 * NMS theo từng class (giống mặc định của Ultralytics).
 */
fun nonMaxSuppression(
    candidates: List<Detection>,
    iouThreshold: Float,
    maxDetections: Int
): List<Detection> {

    val kept = mutableListOf<Detection>()

    candidates
        .groupBy { it.classId }
        .values
        .forEach { sameClass ->

            val sorted =
                sameClass
                    .sortedByDescending { it.confidence }
                    .toMutableList()

            while (sorted.isNotEmpty()) {
                val best = sorted.removeAt(0)
                kept.add(best)

                sorted.removeAll {
                    iou(best.box, it.box) > iouThreshold
                }
            }
        }

    return kept
        .sortedByDescending { it.confidence }
        .take(maxDetections)
}

fun iou(a: RectF, b: RectF): Float {

    val interLeft = max(a.left, b.left)
    val interTop = max(a.top, b.top)
    val interRight = min(a.right, b.right)
    val interBottom = min(a.bottom, b.bottom)

    val interArea =
        max(0f, interRight - interLeft) *
                max(0f, interBottom - interTop)

    val unionArea =
        a.width() * a.height() +
                b.width() * b.height() -
                interArea

    return if (unionArea <= 0f) 0f else interArea / unionArea
}
