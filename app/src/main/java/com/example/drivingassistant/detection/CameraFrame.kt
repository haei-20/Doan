package com.example.drivingassistant.detection

import android.graphics.Bitmap
import java.util.concurrent.ExecutorService
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/**
 * 1 khung hình camera đã xoay đúng chiều và cắt theo vùng đang hiển thị.
 *
 * bitmap: dùng chung cho nhiều bộ phân tích, chỉ đọc, không sửa, không recycle.
 * timestampMs: thời gian cảm biến của khung hình (ms), chỉ dùng hiệu giữa các khung.
 * sourceLongSidePx: cạnh dài của ảnh camera trước khi cắt.
 * deviceFocalPx: tiêu cự (pixel) của khung hình, tính từ thông số máy báo; null khi chưa
 * đọc được hoặc máy không báo.
 */
data class CameraFrame(
    val bitmap: Bitmap,
    val timestampMs: Long,
    val sourceLongSidePx: Int,
    val deviceFocalPx: Double? = null
)

/**
 * Luồng nhận ảnh camera: chỉ chuyển ảnh rồi giao cho các model, không chạy model.
 * Khung hình tới sau khi đã đóng thì bỏ qua: camera có thể còn gửi khung sau khi màn đã đóng.
 */
internal fun newFrameExecutor(): ExecutorService =
    ThreadPoolExecutor(
        1, 1, 0L, TimeUnit.MILLISECONDS,
        LinkedBlockingQueue(),
        ThreadPoolExecutor.DiscardPolicy()
    )
