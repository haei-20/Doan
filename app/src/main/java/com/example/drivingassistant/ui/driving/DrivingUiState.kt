package com.example.drivingassistant.ui.driving

import com.example.drivingassistant.collision.CollisionSceneState
import com.example.drivingassistant.collision.VehicleFrame
import com.example.drivingassistant.data.model.GpsStatus
import com.example.drivingassistant.data.model.WarningSeverity
import com.example.drivingassistant.detection.DetectionResult
import com.example.drivingassistant.detection.TrafficSceneState

/**
 * Trạng thái màn lái xe.
 *
 * detectionResult, sceneState: khung hình gần nhất của nhánh biển báo / đèn.
 * vehicleFrame, collisionState: khung hình gần nhất của nhánh va chạm.
 * vehicleProcessed: model xe đã xử lý ít nhất 1 khung hình, tức thực sự chạy; chưa có thì
 * không vẽ hộp xe và HUD va chạm.
 * tripEnded: đã kết thúc hành trình, màn chuyển sang Tóm tắt rồi gọi `onNavigated()`.
 */
data class DrivingUiState(
    val gpsStatus: GpsStatus = GpsStatus.WAITING,
    val detectionResult: DetectionResult? = null,
    val sceneState: TrafficSceneState = TrafficSceneState(),
    val detectionError: String? = null,
    val vehicleFrame: VehicleFrame? = null,
    val collisionState: CollisionSceneState = CollisionSceneState(),
    val vehicleProcessed: Boolean = false,
    val vehicleError: String? = null,
    val isEndingTrip: Boolean = false,
    val endTripError: String? = null,
    val tripEnded: Boolean = false,
    val activeAlert: ActiveAlert? = null
)

/**
 * Cảnh báo đang hiện trên banner.
 * id tăng dần để cùng 1 nội dung phát lại vẫn hẹn giờ ẩn lại từ đầu.
 */
data class ActiveAlert(
    val id: Long,
    val message: String,
    val severity: WarningSeverity
)
