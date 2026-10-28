package com.example.drivingassistant.detection

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import kotlin.math.max
import kotlin.math.min

/**
 * Chạy model YOLO11n "sign_light_v1.tflite" (biển báo + đèn giao thông).
 *
 * Thông số lấy theo model_info.json của bản xuất:
 * - input  [1, 3, 640, 640] float32, RGB 0..1, NCHW, letterbox nền xám 114
 * - output [1, 4 + 55, 8400]: cx, cy, w, h (chuẩn hoá 0..1) + điểm của từng class
 * - lọc điểm < 0.4, rồi NMS IoU 0.5
 *
 * Lưu ý: Interpreter không thread-safe, chỉ gọi detect() / close()
 * trên cùng 1 luồng (luồng phân tích ảnh của camera).
 */
class SignLightDetector(
    context: Context,
    private val confidenceThreshold: Float = 0.4f,
    private val iouThreshold: Float = 0.5f,
    numThreads: Int = 4
) {

    val labels: List<String> =
        context.assets.open(LABELS_FILE)
            .bufferedReader(Charsets.UTF_8)
            .readLines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }

    private val interpreter: Interpreter =
        Interpreter(
            loadModel(context),
            Interpreter.Options().apply {
                setNumThreads(numThreads)
            }
        )

    private val numClasses: Int
    private val numBoxes: Int

    private val inputBuffer: ByteBuffer =
        ByteBuffer
            .allocateDirect(4 * 3 * INPUT_SIZE * INPUT_SIZE)
            .order(ByteOrder.nativeOrder())

    private val outputBuffer: ByteBuffer

    private val outputValues: FloatArray

    // Ảnh vuông 640x640 dùng cho letterbox, tái sử dụng mỗi khung hình
    private val letterboxBitmap =
        Bitmap.createBitmap(
            INPUT_SIZE,
            INPUT_SIZE,
            Bitmap.Config.ARGB_8888
        )

    private val letterboxCanvas = Canvas(letterboxBitmap)

    private val letterboxPaint =
        Paint(Paint.FILTER_BITMAP_FLAG)

    private val pixels = IntArray(INPUT_SIZE * INPUT_SIZE)

    init {
        // output shape: [1, 4 + số class, số box]
        val outputShape =
            interpreter.getOutputTensor(0).shape()

        numClasses = outputShape[1] - 4
        numBoxes = outputShape[2]

        require(numClasses == labels.size) {
            "Model có $numClasses class nhưng labels.txt có ${labels.size} dòng"
        }

        outputValues = FloatArray(outputShape[1] * numBoxes)

        outputBuffer =
            ByteBuffer
                .allocateDirect(4 * outputValues.size)
                .order(ByteOrder.nativeOrder())
    }

    /**
     * bitmap: khung hình đã xoay đúng chiều.
     */
    fun detect(bitmap: Bitmap): DetectionResult {

        val startTime = SystemClock.elapsedRealtime()

        val letterbox = preprocess(bitmap)

        outputBuffer.rewind()
        interpreter.run(inputBuffer, outputBuffer)

        outputBuffer.rewind()
        outputBuffer.asFloatBuffer().get(outputValues)

        val detections =
            postprocess(
                letterbox = letterbox,
                frameWidth = bitmap.width,
                frameHeight = bitmap.height
            )

        return DetectionResult(
            detections = detections,
            frameWidth = bitmap.width,
            frameHeight = bitmap.height,
            inferenceTimeMs =
                SystemClock.elapsedRealtime() - startTime
        )
    }

    fun close() {
        interpreter.close()
        letterboxBitmap.recycle()
    }


    private data class Letterbox(
        val scale: Float,
        val padX: Float,
        val padY: Float
    )

    private fun preprocess(bitmap: Bitmap): Letterbox {

        // Thu nhỏ giữ nguyên tỉ lệ, phần thừa tô xám 114 (giống Ultralytics)
        val scale =
            min(
                INPUT_SIZE.toFloat() / bitmap.width,
                INPUT_SIZE.toFloat() / bitmap.height
            )

        val newWidth = bitmap.width * scale
        val newHeight = bitmap.height * scale

        val padX = (INPUT_SIZE - newWidth) / 2f
        val padY = (INPUT_SIZE - newHeight) / 2f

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
            INPUT_SIZE,
            0,
            0,
            INPUT_SIZE,
            INPUT_SIZE
        )

        // NCHW: toàn bộ kênh R, rồi G, rồi B
        val floats = inputBuffer.asFloatBuffer()
        val planeSize = INPUT_SIZE * INPUT_SIZE

        for (i in 0 until planeSize) {
            val pixel = pixels[i]

            floats.put(i, ((pixel shr 16) and 0xFF) / 255f)
            floats.put(planeSize + i, ((pixel shr 8) and 0xFF) / 255f)
            floats.put(2 * planeSize + i, (pixel and 0xFF) / 255f)
        }

        inputBuffer.rewind()

        return Letterbox(scale, padX, padY)
    }

    private fun postprocess(
        letterbox: Letterbox,
        frameWidth: Int,
        frameHeight: Int
    ): List<Detection> {

        val candidates = mutableListOf<Detection>()

        for (boxIndex in 0 until numBoxes) {

            // Tìm class có điểm cao nhất của box này
            var bestClass = -1
            var bestScore = confidenceThreshold

            for (classIndex in 0 until numClasses) {
                val score =
                    outputValues[(4 + classIndex) * numBoxes + boxIndex]

                if (score > bestScore) {
                    bestScore = score
                    bestClass = classIndex
                }
            }

            if (bestClass < 0) {
                continue
            }

            // Toạ độ chuẩn hoá 0..1 trên ảnh 640 -> pixel 640
            val cx = outputValues[boxIndex] * INPUT_SIZE
            val cy = outputValues[numBoxes + boxIndex] * INPUT_SIZE
            val w = outputValues[2 * numBoxes + boxIndex] * INPUT_SIZE
            val h = outputValues[3 * numBoxes + boxIndex] * INPUT_SIZE

            // Bỏ letterbox -> pixel khung hình gốc -> chuẩn hoá 0..1
            val left =
                ((cx - w / 2f - letterbox.padX) / letterbox.scale) / frameWidth
            val top =
                ((cy - h / 2f - letterbox.padY) / letterbox.scale) / frameHeight
            val right =
                ((cx + w / 2f - letterbox.padX) / letterbox.scale) / frameWidth
            val bottom =
                ((cy + h / 2f - letterbox.padY) / letterbox.scale) / frameHeight

            candidates.add(
                Detection(
                    classId = bestClass,
                    label = labels[bestClass],
                    confidence = bestScore,
                    box = RectF(
                        left.coerceIn(0f, 1f),
                        top.coerceIn(0f, 1f),
                        right.coerceIn(0f, 1f),
                        bottom.coerceIn(0f, 1f)
                    )
                )
            )
        }

        return nonMaxSuppression(candidates)
    }

    /**
     * NMS theo từng class (giống mặc định của Ultralytics).
     */
    private fun nonMaxSuppression(
        candidates: List<Detection>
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
            .take(MAX_DETECTIONS)
    }

    private fun iou(a: RectF, b: RectF): Float {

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

    private fun loadModel(context: Context): MappedByteBuffer {

        context.assets.openFd(MODEL_FILE).use { fileDescriptor ->

            FileInputStream(fileDescriptor.fileDescriptor).use { inputStream ->

                return inputStream.channel.map(
                    FileChannel.MapMode.READ_ONLY,
                    fileDescriptor.startOffset,
                    fileDescriptor.declaredLength
                )
            }
        }
    }

    companion object {
        const val MODEL_FILE = "sign_light_v1.tflite"
        const val LABELS_FILE = "labels.txt"

        private const val INPUT_SIZE = 640
        private const val PAD_VALUE = 114
        private const val MAX_DETECTIONS = 50
    }
}
