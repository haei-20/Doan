package com.example.drivingassistant.detection

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel

/**
 * Chạy model YOLO11n "sign_light_v3.tflite" (60 loại biển báo + 3 màu đèn giao thông + lớp "sign_other").
 *
 * Thông số lấy theo model_info.json của bản xuất:
 * - input  [1, 3, 640, 640] float32, RGB 0..1, NCHW, letterbox nền xám 114
 * - output [1, 4 + 64, 8400]: cx, cy, w, h (chuẩn hoá 0..1) + điểm của từng class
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

    private val letterboxer = YoloLetterboxer(INPUT_SIZE)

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

        val letterbox =
            letterboxer.fill(bitmap, inputBuffer.asFloatBuffer())

        inputBuffer.rewind()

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
        letterboxer.close()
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

            // Lớp điểm cao nhất là "biển khác" (sign_other) thì bỏ cả box,
            // không lấy lớp điểm cao thứ hai thay vào
            if (bestClass < 0 || TrafficSignCatalog.isIgnored(labels[bestClass])) {
                continue
            }

            // Toạ độ chuẩn hoá 0..1 trên ảnh 640 -> pixel 640
            val cx = outputValues[boxIndex] * INPUT_SIZE
            val cy = outputValues[numBoxes + boxIndex] * INPUT_SIZE
            val w = outputValues[2 * numBoxes + boxIndex] * INPUT_SIZE
            val h = outputValues[3 * numBoxes + boxIndex] * INPUT_SIZE

            candidates.add(
                Detection(
                    classId = bestClass,
                    label = labels[bestClass],
                    confidence = bestScore,
                    box = letterbox.toFrameBox(
                        cx, cy, w, h,
                        frameWidth, frameHeight
                    )
                )
            )
        }

        return nonMaxSuppression(
            candidates,
            iouThreshold,
            MAX_DETECTIONS
        )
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
        const val MODEL_FILE = "sign_light_v3.tflite"
        const val LABELS_FILE = "labels.txt"

        private const val INPUT_SIZE = 640
        private const val MAX_DETECTIONS = 50
    }
}
