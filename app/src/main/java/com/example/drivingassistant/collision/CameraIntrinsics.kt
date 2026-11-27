package com.example.drivingassistant.collision

import kotlin.math.max
import kotlin.math.min

/**
 * Thông số ống kính / cảm biến do điện thoại báo (Camera2 CameraCharacteristics),
 * dùng để tính tiêu cự theo pixel của ảnh phân tích mà không cần hiệu chỉnh.
 *
 * focalLengthMm: LENS_INFO_AVAILABLE_FOCAL_LENGTHS (lấy giá trị đầu, camera chính).
 * sensorWidthMm / sensorHeightMm: SENSOR_INFO_PHYSICAL_SIZE, ứng với toàn bộ pixel array.
 * pixelArrayWidth / pixelArrayHeight: SENSOR_INFO_PIXEL_ARRAY_SIZE.
 * activeWidth / activeHeight: SENSOR_INFO_ACTIVE_ARRAY_SIZE, vùng ảnh đầu ra được lấy từ đây.
 */
data class CameraIntrinsics(
    val focalLengthMm: Double,
    val sensorWidthMm: Double,
    val sensorHeightMm: Double,
    val pixelArrayWidth: Int,
    val pixelArrayHeight: Int,
    val activeWidth: Int,
    val activeHeight: Int
) {

    /**
     * Tiêu cự (pixel) của ảnh đầu ra kích thước [imageWidth] × [imageHeight] (theo hướng
     * cảm biến hoặc đã xoay đều được), hoặc null khi thông số máy báo không hợp lệ.
     *
     * Ảnh đầu ra lấy từ vùng active array: khác tỉ lệ khung thì bị cắt giữa, rồi thu nhỏ,
     * nên hệ số thu nhỏ = max(cạnh dài ảnh / cạnh dài active, cạnh ngắn ảnh / cạnh ngắn active).
     * Cắt ảnh sau đó (theo vùng preview) không đổi tỉ lệ pixel nên không ảnh hưởng.
     */
    fun focalPx(imageWidth: Int, imageHeight: Int): Double? {

        if (
            focalLengthMm <= 0.0 || sensorWidthMm <= 0.0 || sensorHeightMm <= 0.0 ||
            pixelArrayWidth <= 0 || pixelArrayHeight <= 0 ||
            activeWidth <= 0 || activeHeight <= 0 ||
            imageWidth <= 0 || imageHeight <= 0
        ) {
            return null
        }

        // Kích thước 1 pixel cảm biến (mm), theo cạnh dài của cảm biến
        val pixelPitchMm =
            max(sensorWidthMm, sensorHeightMm) / max(pixelArrayWidth, pixelArrayHeight)

        val focalSensorPx = focalLengthMm / pixelPitchMm

        val scale =
            max(
                max(imageWidth, imageHeight).toDouble() / max(activeWidth, activeHeight),
                min(imageWidth, imageHeight).toDouble() / min(activeWidth, activeHeight)
            )

        val focal = focalSensorPx * scale

        // Loại thông số máy báo sai: camera chính điện thoại có f / cạnh dài khoảng 0,5–1,2
        val ratio = focal / max(imageWidth, imageHeight)

        return focal.takeIf { ratio in MIN_FOCAL_TO_LONG_SIDE..MAX_FOCAL_TO_LONG_SIDE }
    }

    companion object {
        const val MIN_FOCAL_TO_LONG_SIDE = 0.4
        const val MAX_FOCAL_TO_LONG_SIDE = 1.6
    }
}
