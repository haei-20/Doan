package com.example.drivingassistant.data.remote

import com.example.drivingassistant.data.local.VehicleProfile
import com.google.gson.annotations.SerializedName

/** Toàn bộ thông số 1 xe; `PUT /vehicles/{id}` ghi đè hết, trường null = xoá giá trị cũ. */
data class VehicleRequest(
    val name: String,

    @SerializedName("bumper_offset_m")
    val bumperOffsetMeters: Double,

    @SerializedName("camera_height_m")
    val cameraHeightMeters: Double?,

    @SerializedName("reference_height_m")
    val referenceHeightMeters: Double?,

    @SerializedName("horizon_offset_px")
    val horizonOffsetPx: Double?,

    @SerializedName("horizon_landscape")
    val horizonLandscape: Boolean?,

    @SerializedName("calibrated_focal_px")
    val calibratedFocalPx: Double?,

    @SerializedName("calibrated_device_id")
    val calibratedDeviceId: String?
)

data class VehicleResponse(
    val id: String,

    val name: String,

    @SerializedName("bumper_offset_m")
    val bumperOffsetMeters: Double,

    @SerializedName("camera_height_m")
    val cameraHeightMeters: Double? = null,

    @SerializedName("reference_height_m")
    val referenceHeightMeters: Double? = null,

    @SerializedName("horizon_offset_px")
    val horizonOffsetPx: Double? = null,

    @SerializedName("horizon_landscape")
    val horizonLandscape: Boolean? = null,

    @SerializedName("calibrated_focal_px")
    val calibratedFocalPx: Double? = null,

    @SerializedName("calibrated_device_id")
    val calibratedDeviceId: String? = null
)

fun VehicleProfile.toRequest() =
    VehicleRequest(
        name = name,
        bumperOffsetMeters = bumperOffsetMeters,
        cameraHeightMeters = cameraHeightMeters,
        referenceHeightMeters = referenceHeightMeters,
        horizonOffsetPx = horizonOffsetPx,
        horizonLandscape = horizonLandscape,
        calibratedFocalPx = calibratedFocalPx,
        calibratedDeviceId = calibratedDeviceId
    )

fun VehicleResponse.toProfile() =
    VehicleProfile(
        id = id,
        name = name,
        cameraHeightMeters = cameraHeightMeters,
        bumperOffsetMeters = bumperOffsetMeters,
        horizonOffsetPx = horizonOffsetPx,
        horizonLandscape = horizonLandscape,
        referenceHeightMeters = referenceHeightMeters,
        calibratedFocalPx = calibratedFocalPx,
        calibratedDeviceId = calibratedDeviceId
    )
