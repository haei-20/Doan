package com.example.drivingassistant.detection

import android.graphics.RectF

/**
 * 1 đối tượng model nhận diện được.
 *
 * box: toạ độ đã chuẩn hoá 0..1 theo khung hình camera
 * (đã xoay đúng chiều, đã bỏ phần letterbox).
 *
 * distanceM: độ sâu Z tới camera (mét) do model khoảng cách dự đoán,
 * null với model biển báo / đèn.
 */
data class Detection(
    val classId: Int,
    val label: String,
    val confidence: Float,
    val box: RectF,
    val distanceM: Float? = null
)

/**
 * Kết quả của 1 khung hình.
 *
 * frameWidth / frameHeight: kích thước khung hình sau khi xoay,
 * dùng để vẽ khung đúng tỉ lệ lên màn hình.
 *
 * detections: biển báo / đèn. obstacles: xe, người kèm khoảng cách.
 */
data class DetectionResult(
    val detections: List<Detection>,
    val obstacles: List<Detection> = emptyList(),
    val frameWidth: Int,
    val frameHeight: Int,
    val inferenceTimeMs: Long
)
