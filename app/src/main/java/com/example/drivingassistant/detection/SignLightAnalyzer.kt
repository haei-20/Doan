package com.example.drivingassistant.detection

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Chạy 2 model trên 1 luồng nền riêng và trả kết quả về luồng chính:
 * biển báo / đèn (LiteRT) và xe, người + khoảng cách (ONNX Runtime).
 * Cả 2 model chạy trên mọi khung hình.
 *
 * Model được nạp ở luồng nền ngay khung hình đầu tiên
 * để không làm giật giao diện khi mở màn hình lái xe.
 * Model khoảng cách lỗi thì nhận diện biển báo vẫn chạy, và ngược lại.
 */
class SignLightAnalyzer(
    context: Context,
    private val onResult: (DetectionResult, TrafficSceneState, CollisionState) -> Unit,
    private val onError: (String) -> Unit = {}
) {

    private val appContext = context.applicationContext

    private val mainExecutor =
        ContextCompat.getMainExecutor(appContext)

    // Camera gọi analyze() trên executor này
    val executor: ExecutorService =
        Executors.newSingleThreadExecutor()

    private val tracker = TrafficSceneTracker()

    private val collisionTracker = CollisionTracker()

    private var detector: SignLightDetector? = null

    private var loadFailed = false

    private var distanceDetector: DistanceDetector? = null

    private var distanceLoadFailed = false

    @Volatile
    private var closed = false

    /**
     * Chỉ được gọi trên [executor].
     */
    fun analyze(bitmap: Bitmap) {

        if (closed || (loadFailed && distanceLoadFailed)) {
            return
        }

        val nowMs = SystemClock.elapsedRealtime()

        val signResult =
            signDetector()?.detect(bitmap)
                ?: DetectionResult(
                    detections = emptyList(),
                    frameWidth = bitmap.width,
                    frameHeight = bitmap.height,
                    inferenceTimeMs = 0L
                )

        val (obstacles, distanceTimeMs) =
            distanceDetector()?.detect(bitmap)
                ?: (emptyList<Detection>() to 0L)

        val result =
            signResult.copy(
                obstacles = obstacles,
                inferenceTimeMs = signResult.inferenceTimeMs + distanceTimeMs
            )

        logPerformance(result.inferenceTimeMs)

        val state =
            tracker.update(
                result = result,
                nowMs = nowMs
            )

        val collisionState =
            collisionTracker.update(
                obstacles = obstacles,
                nowMs = nowMs
            )

        mainExecutor.execute {
            if (!closed) {
                onResult(result, state, collisionState)
            }
        }
    }

    private fun signDetector(): SignLightDetector? {

        if (loadFailed) {
            return null
        }

        return detector ?: try {
            SignLightDetector(appContext).also {
                detector = it
            }
        } catch (e: Exception) {
            Log.e(TAG, "Không nạp được model biển báo", e)
            loadFailed = true

            mainExecutor.execute {
                onError("Không khởi động được tính năng nhận diện biển báo")
            }
            null
        }
    }

    private fun distanceDetector(): DistanceDetector? {

        if (distanceLoadFailed) {
            return null
        }

        return distanceDetector ?: try {
            DistanceDetector(appContext).also {
                distanceDetector = it
            }
        } catch (e: Exception) {
            Log.e(TAG, "Không nạp được model khoảng cách", e)
            distanceLoadFailed = true

            mainExecutor.execute {
                onError("Không khởi động được tính năng đo khoảng cách")
            }
            null
        }
    }

    private var perfFrames = 0
    private var perfTotalMs = 0L
    private var perfWindowStart = 0L

    /**
     * Ghi thời gian suy luận trung bình và FPS vào Logcat mỗi 5 giây
     * để đo hiệu năng (lọc Logcat theo tag "SignLightAnalyzer").
     */
    private fun logPerformance(inferenceTimeMs: Long) {
        val now = SystemClock.elapsedRealtime()

        if (perfWindowStart == 0L) {
            perfWindowStart = now
        }

        perfFrames++
        perfTotalMs += inferenceTimeMs

        val elapsedMs = now - perfWindowStart

        if (elapsedMs >= PERF_LOG_INTERVAL_MS) {
            Log.i(
                TAG,
                "Suy luận TB ${perfTotalMs / perfFrames} ms, " +
                        "%.1f FPS".format(perfFrames * 1000f / elapsedMs)
            )

            perfFrames = 0
            perfTotalMs = 0L
            perfWindowStart = now
        }
    }

    fun close() {
        closed = true

        // Đóng model trên chính luồng đã dùng nó
        executor.execute {
            detector?.close()
            detector = null

            distanceDetector?.close()
            distanceDetector = null
        }

        executor.shutdown()
    }

    companion object {
        private const val TAG = "SignLightAnalyzer"
        private const val PERF_LOG_INTERVAL_MS = 5000L
    }
}
