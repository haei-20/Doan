package com.example.drivingassistant.detection

import android.graphics.Bitmap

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
