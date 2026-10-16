package com.example.drivingassistant.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "pending_warnings")
data class PendingWarningEntity(

    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val tripId: Long,

    val warningType: String,

    val severity: String,

    val message: String?,

    val speedKmh: Double?,

    val latitude: Double?,

    val longitude: Double?,

    val confidence: Double?,

    // details từ API sẽ được đổi thành JSON String
    // trước khi lưu vào Room
    val detailsJson: String?,

    val occurredAt: String,

    // Thời điểm warning được lưu vào hàng đợi local
    val createdAt: Long = System.currentTimeMillis()
)