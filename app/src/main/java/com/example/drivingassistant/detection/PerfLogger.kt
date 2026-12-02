package com.example.drivingassistant.detection

import android.os.SystemClock
import android.util.Log

/**
 * Thời gian (ms) từng bước xử lý 1 khung hình của 1 model, để đo hiệu năng:
 * preprocessMs: co ảnh về kích thước model (letterbox) + chép vào bộ đệm đầu vào;
 * modelMs: chỉ riêng lệnh chạy model (interpreter.run);
 * postprocessMs: đọc đầu ra + lọc ngưỡng + NMS.
 */
data class StageTimes(
    val preprocessMs: Float = 0f,
    val modelMs: Float = 0f,
    val postprocessMs: Float = 0f
) {
    val totalMs: Float
        get() = preprocessMs + modelMs + postprocessMs
}

/** Mili giây (có phần lẻ) đã trôi qua kể từ [startNanos] (lấy bằng System.nanoTime()). */
internal fun elapsedMsSince(startNanos: Long): Float =
    (System.nanoTime() - startNanos) / 1_000_000f

/**
 * Cộng dồn thời gian từng bước rồi ghi trung bình + số khung hình/giây vào Logcat
 * mỗi [intervalMs] (lọc Logcat theo [tag]). Chỉ gọi [add] trên cùng 1 luồng.
 *
 * labels: tên từng bước, theo đúng thứ tự giá trị truyền vào [add].
 */
class PerfLogger(
    private val tag: String,
    private val labels: List<String>,
    private val intervalMs: Long = 5000L
) {

    private val sums = DoubleArray(labels.size)
    private var frames = 0
    private var windowStart = 0L

    fun add(times: StageTimes) =
        add(times.preprocessMs, times.modelMs, times.postprocessMs)

    fun add(vararg stageMs: Float) {
        val now = SystemClock.elapsedRealtime()

        if (windowStart == 0L) {
            windowStart = now
        }

        for (i in sums.indices) {
            sums[i] += stageMs.getOrElse(i) { 0f }.toDouble()
        }
        frames++

        val elapsedMs = now - windowStart

        if (elapsedMs >= intervalMs) {
            val stages =
                labels.indices.joinToString(" | ") { i ->
                    "${labels[i]} %.1f ms".format(sums[i] / frames)
                }

            val total =
                if (labels.size > 1) " | Tổng %.1f ms".format(sums.sum() / frames) else ""

            Log.i(tag, "$stages$total | %.1f FPS".format(frames * 1000f / elapsedMs))

            sums.fill(0.0)
            frames = 0
            windowStart = now
        }
    }

    companion object {
        /** Tên các bước của 1 model, khớp thứ tự với [StageTimes]. */
        val MODEL_STAGES = listOf("Chuẩn bị ảnh", "Model", "Lọc kết quả")
    }
}
