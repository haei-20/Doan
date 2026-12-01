package com.example.drivingassistant.collision

/** Cách lấy chiều cao thật H trong d = f × H / h, người dùng chọn trong Cài đặt. */
enum class DistanceMethod {

    // Mặc định: H trung bình của loại vật ([VehicleClass.realHeightMeters]),
    // không cần hiệu chỉnh
    CLASS_HEIGHT,

    // H đo riêng từng vật ([TrackHeightEstimator]) bằng chiều cao camera và đường chân trời;
    // vùng làn cũng đặt theo đường chân trời đó. Cần hiệu chỉnh camera cho xe đang chọn
    OBJECT_HEIGHT;

    companion object {

        val DEFAULT = CLASS_HEIGHT

        /** Đọc giá trị đã lưu; chưa lưu hoặc không nhận ra thì dùng mặc định. */
        fun fromName(name: String?): DistanceMethod =
            entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}
