package com.example.drivingassistant.detection

enum class TrafficLightColor {
    RED,
    YELLOW,
    GREEN
}

/**
 * Tra cứu ý nghĩa của các nhãn trong labels.txt
 * (mã biển theo QCVN 41:2019/BGTVT + 3 class đèn).
 * Tên biển lấy theo classes_vie.txt của bộ dữ liệu VNTS (Kaggle maitam/vietnamese-traffic-signs).
 */
object TrafficSignCatalog {

    // Khóa là nhãn đầy đủ trong labels.txt, tên giữ nguyên theo classes_vie.txt
    // (bỏ dấu * chú thích ở cuối tên; sửa lỗi chính tả "ngoại" -> "ngại" ở W.246a)
    private val signNames = mapOf(
        "W.224" to "Đường người đi bộ cắt ngang",
        "W.205c" to "Đường giao nhau (ngã ba bên phải)",
        "P.102" to "Cấm đi ngược chiều",
        "R.302a" to "Phải đi vòng sang bên phải",
        "W.205a" to "Giao nhau với đường đồng cấp",
        "W.207" to "Giao nhau với đường không ưu tiên",
        "W.201a" to "Chỗ ngoặt nguy hiểm vòng bên trái",
        "P.123a" to "Cấm rẽ trái",
        "I.434a" to "Bến xe buýt",
        "R.303" to "Nơi giao nhau chạy theo vòng xuyến",
        "P.130" to "Cấm dừng và đỗ xe",
        "I.409" to "Chỗ quay xe",
        "R.415a" to "Biển gộp làn đường theo phương tiện",
        "W.245a" to "Đi chậm",
        "P.106a*Xe tải" to "Cấm xe tải",
        "W.203c" to "Đường bị thu hẹp về phía phải",
        "P.117*" to "Giới hạn chiều cao",
        "P.124a*" to "Cấm quay đầu",
        "P.107" to "Cấm ô tô khách và ô tô tải",
        "P.124d" to "Cấm rẽ phải và quay đầu",
        "P.103a" to "Cấm ô tô",
        "W.203b" to "Đường bị thu hẹp về phía trái",
        "W.221b" to "Gồ giảm tốc phía trước",
        "P.111" to "Cấm xe hai và ba bánh",
        "P.129" to "Kiểm tra",
        "S.505a*Xe máy" to "Chỉ dành cho xe máy",
        "W.246a" to "Chướng ngại vật phía trước",
        "W.225" to "Trẻ em",
        "S.505a*Xe tải và công" to "Xe tải và xe công",
        "P.104" to "Cấm mô tô và xe máy",
        "S.505a*Xe tải" to "Chỉ dành cho xe tải",
        "Camera" to "Đường có camera giám sát",
        "P.123b" to "Cấm rẽ phải",
        "W.202b" to "Nhiều chỗ ngoặt nguy hiểm liên tiếp, chỗ đầu tiên sang phải",
        "B.8a" to "Cấm xe sơ-mi rơ-moóc",
        "P.137" to "Cấm rẽ trái và phải",
        "P.139" to "Cấm đi thẳng và rẽ phải",
        "W.205b" to "Đường giao nhau (ngã ba bên trái)",
        "P.127*50" to "Giới hạn tốc độ (50km/h)",
        "P.127*60" to "Giới hạn tốc độ (60km/h)",
        "P.127*80" to "Giới hạn tốc độ (80km/h)",
        "P.127*40" to "Giới hạn tốc độ (40km/h)",
        "R.301e" to "Các xe chỉ được rẽ trái",
        "W.239b*" to "Chiều cao tĩnh không thực tế",
        "W.233" to "Nguy hiểm khác",
        "I.407a" to "Đường một chiều",
        "P.131a" to "Cấm đỗ xe",
        "P.124b1" to "Cấm ô tô quay đầu xe (được rẽ trái)",
        "W.210" to "Giao nhau với đường sắt có rào chắn",
        "P.124c" to "Cấm rẽ trái và quay đầu xe",
        "W.201b" to "Chỗ ngoặt nguy hiểm vòng bên phải",
        "W.246c" to "Chú ý chướng ngại vật – vòng tránh sang bên phải",

        // Lớp mới ở model v2 (tên theo QCVN 41:2019/BGTVT)
        "DP.127" to "Hết hạn chế tốc độ tối đa",
        "DP.135" to "Hết tất cả các lệnh cấm",
        "P.127*30" to "Giới hạn tốc độ (30km/h)",
        "P.127*70" to "Giới hạn tốc độ (70km/h)",
        "P.127*90" to "Giới hạn tốc độ (90km/h)",
        "P.127*100" to "Giới hạn tốc độ (100km/h)",
        "P.127*110" to "Giới hạn tốc độ (110km/h)",
        "P.127*120" to "Giới hạn tốc độ (120km/h)"
    )

    /**
     * Lớp "sign_other" của model v3: biển báo không thuộc danh sách đã học.
     * App bỏ qua hoàn toàn (không vẽ khung, không hiện thẻ, không đọc).
     */
    fun isIgnored(label: String): Boolean =
        label == "sign_other"

    fun isTrafficLight(label: String): Boolean =
        label.startsWith("light_")

    fun lightColor(label: String): TrafficLightColor? =
        when (label) {
            "light_red" -> TrafficLightColor.RED
            "light_yellow" -> TrafficLightColor.YELLOW
            "light_green" -> TrafficLightColor.GREEN
            else -> null
        }

    /**
     * "P.127*50" -> 50. Không phải biển giới hạn tốc độ -> null.
     */
    fun speedLimitKmh(label: String): Int? {
        if (!label.startsWith("P.127*")) {
            return null
        }

        return label.substringAfter("*").toIntOrNull()
    }

    /**
     * Biển hết hạn chế: DP.127 "Hết hạn chế tốc độ tối đa" và
     * DP.135 "Hết tất cả các lệnh cấm". Chỉ dùng để xếp thứ tự hiển thị / đọc.
     */
    fun endsSpeedLimit(label: String): Boolean =
        label == "DP.127" || label == "DP.135"

    /**
     * Thứ tự ưu tiên khi đọc / hiển thị nhiều biển cùng lúc (số nhỏ = quan trọng hơn):
     * giới hạn tốc độ và hết hạn chế, cấm, nguy hiểm, hiệu lệnh, chỉ dẫn / biển phụ, còn lại.
     */
    fun priority(label: String): Int {
        if (speedLimitKmh(label) != null || endsSpeedLimit(label)) {
            return 0
        }

        return when (label.firstOrNull()) {
            'P' -> 1
            'W' -> 2
            'R' -> 3
            'I', 'S' -> 4
            else -> 5
        }
    }

    /**
     * Mã biển không kèm phần phụ, ví dụ "P.106a*Xe tải" -> "P.106a".
     */
    fun signCode(label: String): String =
        label.substringBefore("*")

    /**
     * Biển có tên tiếng Việt trong danh mục (đọc được cho người lái).
     */
    fun hasName(label: String): Boolean =
        lightColor(label) != null || label in signNames

    /**
     * Tên hiển thị / đọc cho người lái, theo đúng cách gọi của bộ dữ liệu.
     * Biển chưa có trong danh mục thì hiện "Biển báo", không đọc mã như "B.8a".
     */
    fun displayName(label: String): String {

        lightColor(label)?.let { return lightName(it) }

        return signNames[label] ?: "Biển báo"
    }

    fun lightName(color: TrafficLightColor): String =
        when (color) {
            TrafficLightColor.RED -> "Đèn đỏ"
            TrafficLightColor.YELLOW -> "Đèn vàng"
            TrafficLightColor.GREEN -> "Đèn xanh"
        }
}
