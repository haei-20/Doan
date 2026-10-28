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

    private val signNames = mapOf(
        "P.102" to "Cấm đi ngược chiều",
        "P.103a" to "Cấm xe ô tô",
        "P.104" to "Cấm xe máy",
        "P.106a" to "Cấm xe ô tô tải",
        "P.107" to "Cấm ô tô khách và ô tô tải",
        "P.111" to "Cấm xe hai và ba bánh",
        "P.117" to "Hạn chế chiều cao",
        "P.123a" to "Cấm rẽ trái",
        "P.123b" to "Cấm rẽ phải",
        "P.124a" to "Cấm quay đầu xe",
        "P.124b1" to "Cấm ô tô quay đầu xe",
        "P.124c" to "Cấm rẽ trái và quay đầu xe",
        "P.124d" to "Cấm rẽ phải và quay đầu xe",
        "P.129" to "Kiểm tra",
        "P.130" to "Cấm dừng xe và đỗ xe",
        "P.131a" to "Cấm đỗ xe",
        "P.137" to "Cấm rẽ trái và rẽ phải",
        "P.139" to "Cấm đi thẳng và rẽ phải",
        "B.8a" to "Cấm xe sơ-mi rơ-moóc",
        "R.301e" to "Các xe chỉ được rẽ trái",
        "R.302a" to "Hướng phải đi vòng chướng ngại vật",
        "R.303" to "Nơi giao nhau chạy theo vòng xuyến",
        "R.415a" to "Biển gộp làn đường theo phương tiện",
        "I.407a" to "Đường một chiều",
        "I.409" to "Chỗ quay xe",
        "I.434a" to "Bến xe buýt",
        "W.201a" to "Chỗ ngoặt nguy hiểm vòng bên trái",
        "W.201b" to "Chỗ ngoặt nguy hiểm vòng bên phải",
        "W.202b" to "Nhiều chỗ ngoặt nguy hiểm liên tiếp",
        "W.203b" to "Đường bị hẹp bên trái",
        "W.203c" to "Đường bị hẹp bên phải",
        "W.205a" to "Giao nhau với đường đồng cấp",
        "W.205b" to "Đường giao nhau (ngã ba bên trái)",
        "W.205c" to "Đường giao nhau (ngã ba bên phải)",
        "W.207" to "Giao nhau với đường không ưu tiên",
        "W.210" to "Giao nhau với đường sắt có rào chắn",
        "W.221b" to "Đường lồi lõm",
        "W.224" to "Đường người đi bộ cắt ngang",
        "W.225" to "Trẻ em",
        "W.233" to "Nguy hiểm khác",
        "W.239b" to "Chiều cao tĩnh không thực tế",
        "W.245a" to "Đi chậm",
        "W.246a" to "Chú ý chướng ngại vật",
        "W.246c" to "Chú ý chướng ngại vật",
        "S.505a" to "Biển phụ loại xe",
        "Camera" to "Camera giám sát"
    )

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
     * Thứ tự ưu tiên khi đọc / hiển thị nhiều biển cùng lúc (số nhỏ = quan trọng hơn):
     * giới hạn tốc độ, cấm, nguy hiểm, hiệu lệnh, chỉ dẫn / biển phụ, còn lại.
     */
    fun priority(label: String): Int {
        if (speedLimitKmh(label) != null) {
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
        speedLimitKmh(label) != null ||
                lightColor(label) != null ||
                signCode(label) in signNames

    /**
     * Tên hiển thị / đọc cho người lái.
     * Biển chưa có trong danh mục thì hiện "Biển báo", không đọc mã như "B.8a".
     */
    fun displayName(label: String): String {

        speedLimitKmh(label)?.let {
            return "Tốc độ tối đa $it km/h"
        }

        lightColor(label)?.let {
            return when (it) {
                TrafficLightColor.RED -> "Đèn đỏ"
                TrafficLightColor.YELLOW -> "Đèn vàng"
                TrafficLightColor.GREEN -> "Đèn xanh"
            }
        }

        val code = signCode(label)
        val extra = label.substringAfter("*", "").trim()

        val name = signNames[code] ?: return "Biển báo"

        return if (extra.isNotEmpty()) "$name ($extra)" else name
    }
}
