package com.example.drivingassistant.detection

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import android.os.SystemClock
import com.example.drivingassistant.collision.NormBox
import com.example.drivingassistant.collision.VehicleClass
import com.example.drivingassistant.collision.VehicleDetection
import com.example.drivingassistant.collision.VehicleFrame
import org.tensorflow.lite.DataType
import org.tensorflow.lite.Interpreter
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Chạy model YOLO11n COCO "vehicle_yolo11n.tflite" (80 lớp), chỉ giữ 6 lớp của [VehicleClass].
 *
 * Model xuất bằng `YOLO("yolo11n.pt").export(format="tflite", imgsz=640)`:
 * - input  [1, 3, S, S] (NCHW) hoặc [1, S, S, 3] (NHWC) float32, RGB 0..1, letterbox nền xám 114
 * - output [1, 84, N] hoặc [1, N, 84]: cx, cy, w, h (chuẩn hoá 0..1) + điểm 80 lớp COCO
 * - không có file labels: chỉ số lớp chính là id COCO
 * - lọc điểm < 0.25 (mặc định của Ultralytics), NMS IoU 0.5 theo lớp, rồi loại box trùng giữa các lớp cùng nhóm
 *   ([VehicleClass.trackGroup]) để 1 xe nhận cả "ô tô" lẫn "xe tải" không bị theo dõi 2 lần
 *
 * Bản xuất int8 chưa được hỗ trợ (cần float32).
 *
 * Lưu ý: Interpreter không thread-safe, chỉ gọi detect() / close() trên cùng 1 luồng.
 */
class VehicleDetector(
    context: Context,
    private val confidenceThreshold: Float = 0.25f,
    private val iouThreshold: Float = 0.5f,
    private val groupIouThreshold: Float = 0.7f,
    numThreads: Int = 2
) {

    private val interpreter: Interpreter =
        Interpreter(
            loadTfliteModel(context, MODEL_FILE),
            Interpreter.Options().apply {
                setNumThreads(numThreads)
            }
        )

    private val inputSize: Int
    private val channelsLast: Boolean

    // true: output [1, 84, N]; false: output [1, N, 84]
    private val attributesFirst: Boolean
    private val numBoxes: Int

    private val inputBuffer: ByteBuffer
    private val outputBuffer: ByteBuffer
    private val outputValues: FloatArray

    private val letterboxer: YoloLetterboxer

    init {
        try {
            val inputTensor = interpreter.getInputTensor(0)
            val inputShape = inputTensor.shape()

            check(inputTensor.dataType() == DataType.FLOAT32) {
                "Model xe phải là float32, model hiện tại là ${inputTensor.dataType()} " +
                        "(bản xuất int8 chưa được hỗ trợ)"
            }

            when {
                inputShape.size == 4 && inputShape[1] == 3 &&
                        inputShape[2] == inputShape[3] -> {
                    channelsLast = false
                    inputSize = inputShape[2]
                }

                inputShape.size == 4 && inputShape[3] == 3 &&
                        inputShape[1] == inputShape[2] -> {
                    channelsLast = true
                    inputSize = inputShape[1]
                }

                else -> throw IllegalStateException(
                    "Input của model xe có dạng ${inputShape.contentToString()}, " +
                            "cần [1,3,S,S] hoặc [1,S,S,3]"
                )
            }

            val outputShape = interpreter.getOutputTensor(0).shape()

            when {
                outputShape.size == 3 && outputShape[1] == OUTPUT_ATTRIBUTES -> {
                    attributesFirst = true
                    numBoxes = outputShape[2]
                }

                outputShape.size == 3 && outputShape[2] == OUTPUT_ATTRIBUTES -> {
                    attributesFirst = false
                    numBoxes = outputShape[1]
                }

                else -> throw IllegalStateException(
                    "Output của model xe có dạng ${outputShape.contentToString()}, " +
                            "cần [1,84,N] hoặc [1,N,84] (4 + 80 lớp COCO)"
                )
            }

            inputBuffer =
                ByteBuffer
                    .allocateDirect(4 * 3 * inputSize * inputSize)
                    .order(ByteOrder.nativeOrder())

            outputValues = FloatArray(OUTPUT_ATTRIBUTES * numBoxes)

            outputBuffer =
                ByteBuffer
                    .allocateDirect(4 * outputValues.size)
                    .order(ByteOrder.nativeOrder())

            letterboxer = YoloLetterboxer(inputSize)

        } catch (e: Exception) {
            interpreter.close()
            throw e
        }
    }

    /** Chỉ số trong mảng output phẳng của thuộc tính [attribute] của box [box]. */
    private fun index(attribute: Int, box: Int): Int =
        if (attributesFirst) {
            attribute * numBoxes + box
        } else {
            box * OUTPUT_ATTRIBUTES + attribute
        }

    /**
     * bitmap: khung hình đã xoay đúng chiều. Chỉ đọc, không sửa, không recycle.
     * sourceLongSidePx, deviceFocalPx: chuyển tiếp vào [VehicleFrame].
     */
    fun detect(
        bitmap: Bitmap,
        timestampMs: Long,
        sourceLongSidePx: Int,
        deviceFocalPx: Double? = null
    ): VehicleFrame {

        val startTime = SystemClock.elapsedRealtime()
        val preprocessStart = System.nanoTime()

        val letterbox =
            letterboxer.fill(bitmap, inputBuffer.asFloatBuffer(), channelsLast)

        inputBuffer.rewind()
        val preprocessMs = elapsedMsSince(preprocessStart)

        val modelStart = System.nanoTime()
        outputBuffer.rewind()
        interpreter.run(inputBuffer, outputBuffer)
        val modelMs = elapsedMsSince(modelStart)

        val postprocessStart = System.nanoTime()
        outputBuffer.rewind()
        outputBuffer.asFloatBuffer().get(outputValues)

        val detections =
            postprocess(letterbox, bitmap.width, bitmap.height)

        return VehicleFrame(
            detections = detections,
            frameWidth = bitmap.width,
            frameHeight = bitmap.height,
            sourceLongSidePx = sourceLongSidePx,
            deviceFocalPx = deviceFocalPx,
            timestampMs = timestampMs,
            inferenceTimeMs = SystemClock.elapsedRealtime() - startTime,
            stageTimes = StageTimes(
                preprocessMs = preprocessMs,
                modelMs = modelMs,
                postprocessMs = elapsedMsSince(postprocessStart)
            )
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
    ): List<VehicleDetection> {

        val candidates = mutableListOf<Detection>()

        for (boxIndex in 0 until numBoxes) {

            var bestClass = -1
            var bestScore = confidenceThreshold

            for (classIndex in 0 until NUM_COCO_CLASSES) {
                val score = outputValues[index(4 + classIndex, boxIndex)]

                if (score >= bestScore) {
                    bestScore = score
                    bestClass = classIndex
                }
            }

            if (bestClass < 0) {
                continue
            }

            // Lớp điểm cao nhất không thuộc 6 lớp giữ lại thì bỏ cả box
            val vehicleClass = VehicleClass.fromCocoId(bestClass) ?: continue

            val cx = outputValues[index(0, boxIndex)] * inputSize
            val cy = outputValues[index(1, boxIndex)] * inputSize
            val w = outputValues[index(2, boxIndex)] * inputSize
            val h = outputValues[index(3, boxIndex)] * inputSize

            candidates.add(
                Detection(
                    classId = bestClass,
                    label = vehicleClass.name,
                    confidence = bestScore,
                    box = letterbox.toFrameBox(
                        cx, cy, w, h,
                        frameWidth, frameHeight
                    )
                )
            )
        }

        val perClass =
            nonMaxSuppression(candidates, iouThreshold, MAX_DETECTIONS)

        return suppressWithinGroup(perClass)
            .map { detection ->
                VehicleDetection(
                    vehicleClass = VehicleClass.fromCocoId(detection.classId)!!,
                    confidence = detection.confidence,
                    box = detection.box.toNormBox()
                )
            }
    }

    /**
     * Hai box cùng nhóm lớp (ô tô / xe buýt / xe tải, xe đạp / xe máy) trùng nhau
     * quá [groupIouThreshold] là cùng 1 vật thể: giữ box điểm cao hơn.
     */
    private fun suppressWithinGroup(detections: List<Detection>): List<Detection> {

        val kept = mutableListOf<Detection>()

        detections
            .sortedByDescending { it.confidence }
            .forEach { candidate ->

                val group = groupOf(candidate)

                val duplicate =
                    kept.any {
                        groupOf(it) == group &&
                                iou(it.box, candidate.box) > groupIouThreshold
                    }

                if (!duplicate) {
                    kept.add(candidate)
                }
            }

        return kept
    }

    private fun groupOf(detection: Detection): Int =
        VehicleClass.fromCocoId(detection.classId)!!.trackGroup

    private fun RectF.toNormBox() = NormBox(left, top, right, bottom)

    companion object {
        const val MODEL_FILE = "vehicle_yolo11n.tflite"

        private const val NUM_COCO_CLASSES = 80
        private const val OUTPUT_ATTRIBUTES = 4 + NUM_COCO_CLASSES
        private const val MAX_DETECTIONS = 50
    }
}
