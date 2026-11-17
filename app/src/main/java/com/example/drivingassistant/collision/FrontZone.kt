package com.example.drivingassistant.collision

import kotlin.math.abs

/**
 * Vùng làn trước mặt: hình thang giữa khung hình, hẹp dần lên phía đường chân trời.
 * App không có lane detection nên vùng này cố định, giả định điện thoại gắn giữa
 * kính lái, camera nhìn thẳng về trước. Toạ độ chuẩn hoá 0..1 theo khung hình.
 *
 * Một đối tượng ở trong vùng khi đáy hộp (điểm chạm mặt đường) nằm dưới
 * [horizonY] và tâm ngang của hộp nằm trong bề rộng hình thang ở độ cao đó.
 *
 * Các thông số là giá trị khởi đầu, chưa hiệu chỉnh; overlay vẽ vùng này
 * để người dùng chỉnh góc gắn điện thoại cho khớp làn xe.
 */
class FrontZone(
    val horizonY: Float = 0.40f,
    val nearHalfWidth: Float = 0.30f,
    val farHalfWidth: Float = 0.06f
) {

    init {
        require(horizonY in 0f..<1f) { "horizonY phải trong [0, 1)" }
        require(farHalfWidth in 0f..nearHalfWidth) { "farHalfWidth phải trong [0, nearHalfWidth]" }
    }

    /** Cùng bề rộng, đường chân trời [y] (đã hiệu chỉnh, [CameraGeometry.horizonY]). */
    fun withHorizon(y: Float): FrontZone = FrontZone(y, nearHalfWidth, farHalfWidth)

    /** Nửa bề rộng vùng ở độ cao y (y >= horizonY). */
    fun halfWidthAt(y: Float): Float {
        val t = ((y - horizonY) / (1f - horizonY)).coerceIn(0f, 1f)
        return farHalfWidth + (nearHalfWidth - farHalfWidth) * t
    }

    fun contains(box: NormBox): Boolean {
        val bottom = box.bottom.coerceAtMost(1f)

        if (bottom < horizonY) {
            return false
        }

        return abs(box.centerX - CENTER_X) <= halfWidthAt(bottom)
    }

    /** 4 đỉnh hình thang (x, y) theo chiều kim đồng hồ từ trên trái, để vẽ overlay. */
    fun corners(): List<Pair<Float, Float>> =
        listOf(
            CENTER_X - farHalfWidth to horizonY,
            CENTER_X + farHalfWidth to horizonY,
            CENTER_X + nearHalfWidth to 1f,
            CENTER_X - nearHalfWidth to 1f
        )

    private companion object {
        const val CENTER_X = 0.5f
    }
}
