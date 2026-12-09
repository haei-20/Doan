package com.example.drivingassistant.di

import com.example.drivingassistant.data.model.GpsData
import com.example.drivingassistant.detection.CameraVision
import com.example.drivingassistant.detection.DrivingVision
import com.example.drivingassistant.service.WarningNotifier
import com.example.drivingassistant.service.WarningPlayer
import com.example.drivingassistant.ui.driving.DrivingTrip
import com.example.drivingassistant.ui.driving.RepositoryDrivingTrip

/*
 * Phụ thuộc riêng của màn lái xe. Mỗi lần gọi tạo bản mới; DrivingViewModel giữ và
 * giải phóng chúng trong onCleared.
 */

fun AppContainer.createDrivingTrip(): DrivingTrip =
    RepositoryDrivingTrip(tripRepository, warningRepository)

/** Giọng đọc + rung. */
fun AppContainer.createWarningPlayer(): WarningPlayer =
    WarningNotifier(appContext)

/**
 * Hai model trên điện thoại. Thông số camera của xe đang chọn đọc lại ở mỗi khung hình.
 * gps: GPS hiện tại của hành trình.
 */
fun AppContainer.createDrivingVision(
    gps: () -> GpsData,
    listener: DrivingVision.Listener
): DrivingVision =
    CameraVision(
        context = appContext,
        gps = gps,
        calibratedFocalPx = { vehicleRepository.drivingCalibratedFocalPx },
        cameraGeometry = { vehicleRepository.drivingGeometry },
        bumperOffsetMeters = { vehicleRepository.bumperOffsetMeters },
        listener = listener
    )
