package com.example.drivingassistant.di

import com.example.drivingassistant.detection.CalibrationVision
import com.example.drivingassistant.detection.CameraCalibrationVision

/** Phân tích ảnh cho màn Hiệu chỉnh: model xe trên điện thoại, đọc hiệu chỉnh đã lưu. */
fun AppContainer.createCalibrationVision(listener: CalibrationVision.Listener): CalibrationVision =
    CameraCalibrationVision(
        context = appContext,
        calibratedFocalPx = { vehicleRepository.calibratedFocalPx },
        cameraGeometry = { vehicleRepository.cameraGeometry },
        listener = listener
    )
