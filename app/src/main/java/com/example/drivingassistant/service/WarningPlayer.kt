package com.example.drivingassistant.service

import com.example.drivingassistant.data.model.WarningSeverity

/** Phát cảnh báo cho người lái (giọng đọc + rung). App dùng [WarningNotifier], unit test dùng bản giả. */
interface WarningPlayer {

    // Tắt thì chỉ rung, không đọc (theo Cài đặt của người dùng)
    var voiceEnabled: Boolean

    /** false: cùng warningKey vừa phát chưa quá cooldownMs nên bị bỏ qua. */
    fun notifyWarning(
        warningKey: String,
        message: String,
        severity: WarningSeverity,
        cooldownMs: Long = 5000L
    ): Boolean

    fun release()
}
