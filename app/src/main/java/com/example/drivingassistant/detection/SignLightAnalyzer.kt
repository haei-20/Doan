package com.example.drivingassistant.detection

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Chạy model biển báo / đèn (LiteRT) trên 1 luồng nền riêng
 * và trả kết quả về luồng chính.
 *
 * Model được nạp ở luồng nền ngay khung hình đầu tiên
 * để không làm giật giao diện khi mở màn hình lái xe.
 */
class SignLightAnalyzer(
    context: Context,
    private val onResult: (DetectionResult, TrafficSceneState) -> Unit,
    private val onError: (String) -> Unit = {}
) {

    private val appContext = context.applicationContext

    private val mainExecutor =
        ContextCompat.getMainExecutor(appContext)

    // Camera gọi analyze() trên executor này
    val executor: ExecutorService =
        Executors.newSingleThreadExecutor()

    private val tracker = TrafficSceneTracker()

    private var detector: SignLightDetector? = null

    private var loadFailed = false

    @Volatile
    private var closed = false

    /**
     * Chỉ được gọi trên [executor].
     */
    fun analyze(bitmap: Bitmap) {

        if (closed || loadFailed) {
            return
        }

        val nowMs = SystemClock.elapsedRealtime()

        val result =
            signDetector()?.detect(bitmap) ?: return

        perfLogger.add(result.stageTimes)

        val state =
            tracker.update(
                result = result,
                nowMs = nowMs
            )

        mainExecutor.execute {
            if (!closed) {
                onResult(result, state)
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

    /**
     * Ghi thời gian trung bình từng bước (chuẩn bị ảnh / model / lọc kết quả) và FPS
     * vào Logcat mỗi 5 giây để đo hiệu năng (lọc Logcat theo tag "SignLightAnalyzer").
     */
    private val perfLogger = PerfLogger(TAG, PerfLogger.MODEL_STAGES)

    fun close() {
        closed = true

        // Đóng model trên chính luồng đã dùng nó
        executor.execute {
            detector?.close()
            detector = null
        }

        executor.shutdown()
    }

    companion object {
        private const val TAG = "SignLightAnalyzer"
    }
}
