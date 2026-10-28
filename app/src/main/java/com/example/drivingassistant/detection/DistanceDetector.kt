package com.example.drivingassistant.detection

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Chạy model YOLO11-dist "yolo11n_dist_kitti.onnx" (xe, người + khoảng cách).
 *
 * Checkpoint gốc của tác giả fork yolo11-distance-estimation, huấn luyện trên KITTI,
 * CHƯA fine-tune PHENIKAA. Xuất bằng fork: format=onnx, imgsz=640, opset=17, nms=False.
 * - input  "images" [1, 3, 640, 640] float32, RGB 0..1, NCHW, letterbox nền xám 114
 * - output [1, 4 + nc + 1, 8400]: cx, cy, w, h (PIXEL trên ảnh 640, khác model biển báo),
 *   điểm từng class (đã sigmoid), khoảng cách đã chia cho max_dist
 * - khoảng cách mét = giá trị thô * MAX_DIST_M (giống DistPredictor của fork)
 * - nc và tên class đọc từ metadata "names" của file ONNX, không viết cứng
 *
 * Khoảng cách là Z camera (use_euclidean=False), không phải khoảng cách Euclid.
 *
 * Lưu ý: chỉ gọi detect() / close() trên cùng 1 luồng (luồng phân tích ảnh của camera).
 */
class DistanceDetector(
    context: Context,
    private val confidenceThreshold: Float = 0.4f,
    private val iouThreshold: Float = 0.5f,
    numThreads: Int = 4
) {

    private val environment = OrtEnvironment.getEnvironment()

    private val session: OrtSession =
        environment.createSession(
            context.assets.open(MODEL_FILE).use { it.readBytes() },
            OrtSession.SessionOptions().apply {
                setIntraOpNumThreads(numThreads)
            }
        )

    val labels: List<String> =
        parseNames(
            session.metadata.customMetadata["names"]
                ?: error("$MODEL_FILE không có metadata 'names'")
        )

    private val inputName: String = session.inputNames.first()

    private val numClasses = labels.size

    private val numBoxes: Int

    private val inputBuffer: FloatBuffer =
        ByteBuffer
            .allocateDirect(4 * 3 * INPUT_SIZE * INPUT_SIZE)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()

    private val outputValues: FloatArray

    private val letterboxer = YoloLetterboxer(INPUT_SIZE)

    init {
        // output shape: [1, 4 + số class + 1, số box]
        val outputShape =
            (session.outputInfo.values.first().info as ai.onnxruntime.TensorInfo).shape

        require(outputShape[1].toInt() == 4 + numClasses + 1) {
            "Model có ${outputShape[1]} kênh, mong đợi 4 + $numClasses class + 1 khoảng cách"
        }

        numBoxes = outputShape[2].toInt()
        outputValues = FloatArray(outputShape[1].toInt() * numBoxes)
    }

    /**
     * bitmap: khung hình đã xoay đúng chiều.
     * Trả về danh sách xe / người kèm [Detection.distanceM] và thời gian chạy (ms).
     */
    fun detect(bitmap: Bitmap): Pair<List<Detection>, Long> {

        val startTime = SystemClock.elapsedRealtime()

        val letterbox = letterboxer.fill(bitmap, inputBuffer)

        inputBuffer.rewind()

        OnnxTensor.createTensor(
            environment,
            inputBuffer,
            longArrayOf(1, 3, INPUT_SIZE.toLong(), INPUT_SIZE.toLong())
        ).use { input ->

            session.run(mapOf(inputName to input)).use { outputs ->
                (outputs[0] as OnnxTensor).floatBuffer.get(outputValues)
            }
        }

        val detections =
            postprocess(
                letterbox = letterbox,
                frameWidth = bitmap.width,
                frameHeight = bitmap.height
            )

        return detections to (SystemClock.elapsedRealtime() - startTime)
    }

    fun close() {
        session.close()
        letterboxer.close()
    }

    private fun postprocess(
        letterbox: Letterbox,
        frameWidth: Int,
        frameHeight: Int
    ): List<Detection> {

        val candidates = mutableListOf<Detection>()
        val distanceRow = (4 + numClasses) * numBoxes

        for (boxIndex in 0 until numBoxes) {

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

            // Model này trả box theo pixel trên ảnh 640
            val cx = outputValues[boxIndex]
            val cy = outputValues[numBoxes + boxIndex]
            val w = outputValues[2 * numBoxes + boxIndex]
            val h = outputValues[3 * numBoxes + boxIndex]

            val distanceM =
                outputValues[distanceRow + boxIndex] * MAX_DIST_M

            candidates.add(
                Detection(
                    classId = bestClass,
                    label = labels[bestClass],
                    confidence = bestScore,
                    box = letterbox.toFrameBox(
                        cx, cy, w, h,
                        frameWidth, frameHeight
                    ),
                    distanceM = distanceM
                )
            )
        }

        return nonMaxSuppression(
            candidates,
            iouThreshold,
            MAX_DETECTIONS
        )
    }

    companion object {
        const val MODEL_FILE = "yolo11n_dist_kitti.onnx"

        private const val INPUT_SIZE = 640
        private const val MAX_DETECTIONS = 50

        // max_dist trong ultralytics/cfg/default.yaml của fork,
        // checkpoint không ghi đè giá trị này
        private const val MAX_DIST_M = 100f

        /**
         * Ultralytics ghi names dạng "{0: 'Pedestrian', 1: 'Car', ...}".
         */
        internal fun parseNames(raw: String): List<String> {

            val entries =
                Regex("""(\d+)\s*:\s*['"]([^'"]*)['"]""")
                    .findAll(raw)
                    .map { it.groupValues[1].toInt() to it.groupValues[2] }
                    .sortedBy { it.first }
                    .toList()

            require(entries.isNotEmpty() && entries.mapIndexed { i, e -> e.first == i }.all { it }) {
                "Metadata 'names' không hợp lệ: $raw"
            }

            return entries.map { it.second }
        }
    }
}
