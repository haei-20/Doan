package com.example.drivingassistant.collision

/**
 * 6 lớp được giữ lại từ model YOLO11n COCO (80 lớp). Các lớp COCO khác bị bỏ.
 *
 * cocoId: chỉ số lớp trong bộ COCO của Ultralytics (cố định theo model).
 * realHeightMeters: chiều cao thực trung bình H dùng trong d = f × H / h.
 * Ô tô, xe máy, xe tải, người lấy theo phương pháp của nhóm; xe buýt 3,2 m và
 * xe đạp 1,6 m (tính cả người đạp) do nhóm chọn thêm. Tất cả chưa kiểm chứng
 * trên dữ liệu đo thật.
 * minHeightMeters..maxHeightMeters: khoảng chiều cao hợp lý của lớp; chiều cao đo
 * theo từng track ([TrackHeightEstimator]) nằm ngoài khoảng này bị bỏ. Giá trị khởi
 * đầu, chưa kiểm chứng.
 * apiKey: khoá trong vehicle_counts gửi backend; null = không đếm (người đi bộ).
 * trackGroup: các lớp cùng nhóm được phép ghép chung 1 track, vì model hay
 * nhảy nhãn giữa ô tô / xe tải / xe buýt hoặc xe đạp / xe máy của cùng một xe.
 */
enum class VehicleClass(
    val cocoId: Int,
    val displayName: String,
    val realHeightMeters: Double,
    val minHeightMeters: Double,
    val maxHeightMeters: Double,
    val apiKey: String?,
    val trackGroup: Int
) {
    // Người: từ trẻ nhỏ tới người lớn cao
    PERSON(0, "Người đi bộ", 1.65, 0.7, 2.1, null, 0),
    BICYCLE(1, "Xe đạp", 1.6, 0.9, 2.1, "bicycle", 1),
    CAR(2, "Ô tô", 1.5, 1.2, 2.1, "car", 2),
    MOTORCYCLE(3, "Xe máy", 1.6, 0.9, 2.1, "motorcycle", 1),
    BUS(5, "Xe buýt", 3.2, 2.4, 4.2, "bus", 2),
    TRUCK(7, "Xe tải", 3.0, 1.8, 4.5, "truck", 2);

    /** Phương tiện (dùng cho cảnh báo khoảng cách với xe phía trước). */
    val isVehicle: Boolean get() = this != PERSON

    /** Được đếm theo hành trình. */
    val isCounted: Boolean get() = apiKey != null

    companion object {

        private val byCocoId = entries.associateBy { it.cocoId }

        /** null nếu lớp COCO này không thuộc 6 lớp giữ lại. */
        fun fromCocoId(cocoId: Int): VehicleClass? = byCocoId[cocoId]

        fun fromApiKey(key: String): VehicleClass? =
            entries.firstOrNull { it.apiKey == key }

        /** Các lớp được đếm, theo thứ tự hiển thị. */
        val counted: List<VehicleClass> =
            listOf(MOTORCYCLE, CAR, TRUCK, BUS, BICYCLE)
    }
}
