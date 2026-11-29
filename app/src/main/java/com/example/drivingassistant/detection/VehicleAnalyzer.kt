package com.example.drivingassistant.detection

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.drivingassistant.collision.CameraGeometry
import com.example.drivingassistant.collision.CollisionPipeline
import com.example.drivingassistant.collision.CollisionSceneState
import com.example.drivingassistant.collision.VehicleFrame
import com.example.drivingassistant.data.local.AppSettings
import com.example.drivingassistant.widget.CameraFrame
import java.io.FileNotFoundException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Chạy nhánh va chạm (model xe + [CollisionPipeline]) trên 1 luồng nền riêng,
 * song song với nhánh biển báo.
 *
 * - [offer] được gọi từ luồng phân tích ảnh của camera; khung hình bị bỏ nếu khung trước
 *   chưa xử lý xong (không xếp hàng, để độ trễ không tích luỹ).
 * - Bitmap dùng chung với nhánh biển báo: chỉ đọc, không sửa, không recycle.
 * - Model nạp ở luồng nền ngay khung hình đầu tiên. Thiếu file model hoặc model sai định dạng
 *   thì báo lỗi 1 lần và nhánh va chạm tắt, nhánh biển báo vẫn chạy bình thường.
 * - 1 analyzer = 1 hành trình: track ID bắt đầu lại từ đầu.
 */
class VehicleAnalyzer(
    context: Context,
    private val egoSpeedKmh: () -> Float,
    private val calibratedFocalPx: () -> Double?,
    private val cameraGeometry: () -> CameraGeometry?,
    // Khoảng cách camera → mũi xe (m); 0 = đo từ camera (màn hiệu chỉnh)
    private val bumperOffsetMeters: () -> Double = { 0.0 },
    // Tốc độ GPS mới và tốt để lọc xe ngược chiều; null = không lọc (màn hiệu chỉnh)
    private val trustedEgoSpeedKmh: () -> Float? = { null },
    private val onResult: (VehicleFrame, CollisionSceneState) -> Unit,
    private val onError: (String) -> Unit = {}
) {

    private val appContext = context.applicationContext

    private val mainExecutor =
        ContextCompat.getMainExecutor(appContext)

    private val executor: ExecutorService =
        Executors.newSingleThreadExecutor()

    private val busy = AtomicBoolean(false)

    private val pipeline = CollisionPipeline()

    // Chỉ truy cập trên [executor]
    private var detector: VehicleDetector? = null

    private var loadFailed = false

    @Volatile
    private var closed = false

    /**
     * Gọi từ luồng phân tích ảnh của camera, trả về ngay.
     */
    fun offer(frame: CameraFrame) {

        if (closed || !busy.compareAndSet(false, true)) {
            return
        }

        try {
            executor.execute {
                try {
                    process(frame)
                } catch (e: Exception) {
                    Log.e(TAG, "Lỗi xử lý khung hình", e)
                } finally {
                    busy.set(false)
                }
            }
        } catch (e: RejectedExecutionException) {
            // Đã close()
            busy.set(false)
        }
    }

    private fun process(frame: CameraFrame) {

        if (closed || loadFailed) {
            return
        }

        val vehicleDetector = vehicleDetector() ?: return

        val vehicleFrame =
            vehicleDetector.detect(
                bitmap = frame.bitmap,
                timestampMs = frame.timestampMs,
                sourceLongSidePx = frame.sourceLongSidePx,
                deviceFocalPx = frame.deviceFocalPx
            )

        logPerformance(vehicleFrame.inferenceTimeMs)

        val state =
            pipeline.process(
                frame = vehicleFrame,
                calibratedFocalPx = calibratedFocalPx(),
                egoSpeedKmh = egoSpeedKmh(),
                geometry = cameraGeometry(),
                bumperOffsetMeters = bumperOffsetMeters(),
                trustedEgoSpeedKmh = trustedEgoSpeedKmh()
            )

        mainExecutor.execute {
            if (!closed) {
                // Để màn Cài đặt hiện tiêu cự máy báo cả khi không mở camera
                vehicleFrame.deviceFocalPx?.let(AppSettings::updateDeviceFocalPx)

                onResult(vehicleFrame, state)
            }
        }
    }

    private fun vehicleDetector(): VehicleDetector? {

        if (loadFailed) {
            return null
        }

        return detector ?: try {
            VehicleDetector(appContext).also {
                detector = it
            }
        } catch (e: Exception) {
            Log.e(TAG, "Không nạp được model phát hiện xe", e)
            loadFailed = true

            val message =
                when (e) {
                    is FileNotFoundException ->
                        MISSING_MODEL_MESSAGE

                    is IllegalStateException ->
                        e.message ?: INVALID_MODEL_MESSAGE

                    else ->
                        INVALID_MODEL_MESSAGE
                }

            mainExecutor.execute {
                if (!closed) {
                    onError(message)
                }
            }
            null
        }
    }

    private var perfFrames = 0
    private var perfTotalMs = 0L
    private var perfWindowStart = 0L

    /**
     * Ghi thời gian suy luận trung bình và FPS vào Logcat mỗi 5 giây
     * (lọc Logcat theo tag "VehicleAnalyzer").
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
        try {
            executor.execute {
                detector?.close()
                detector = null
            }
        } catch (e: RejectedExecutionException) {
            // Đã đóng rồi
        }

        executor.shutdown()
    }

    companion object {
        private const val TAG = "VehicleAnalyzer"
        private const val PERF_LOG_INTERVAL_MS = 5000L

        private const val MISSING_MODEL_MESSAGE =
            "Chưa có model phát hiện xe (${VehicleDetector.MODEL_FILE}), " +
                    "cảnh báo va chạm đang tắt"

        private const val INVALID_MODEL_MESSAGE =
            "Không khởi động được model phát hiện xe, cảnh báo va chạm đang tắt"
    }
}
