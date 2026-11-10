package com.example.drivingassistant.collision

/**
 * Đếm phương tiện theo hành trình (bước 6): dùng lại track ID của [VehicleTracker],
 * mỗi ID được đếm đúng 1 lần, lúc track được xác nhận. Người đi bộ không đếm.
 *
 * Giới hạn đã biết: xe bị che hoặc mất dấu lâu hơn thời gian giữ track
 * rồi xuất hiện lại nhận ID mới và bị đếm thêm lần nữa.
 */
class VehicleCounter {

    private val counts = IntArray(VehicleClass.entries.size)

    fun onConfirmed(vehicleClass: VehicleClass) {
        if (vehicleClass.isCounted) {
            counts[vehicleClass.ordinal]++
        }
    }

    /** Đủ 5 lớp được đếm, theo thứ tự [VehicleClass.counted]. */
    fun snapshot(): Map<VehicleClass, Int> =
        VehicleClass.counted.associateWith { counts[it.ordinal] }

    companion object {
        val EMPTY: Map<VehicleClass, Int> =
            VehicleClass.counted.associateWith { 0 }
    }
}
