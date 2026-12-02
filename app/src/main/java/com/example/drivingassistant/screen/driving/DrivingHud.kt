package com.example.drivingassistant.screen.driving

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.drivingassistant.detection.TrafficLightColor
import com.example.drivingassistant.model.WarningSeverity
import com.example.drivingassistant.ui.theme.BarlowSemiCondensed
import com.example.drivingassistant.ui.theme.HudBorder
import com.example.drivingassistant.ui.theme.HudScrim
import com.example.drivingassistant.ui.theme.LightGreen
import com.example.drivingassistant.ui.theme.LightRed
import com.example.drivingassistant.ui.theme.LightYellow
import com.example.drivingassistant.ui.theme.SignBlue
import com.example.drivingassistant.ui.theme.SignInk
import com.example.drivingassistant.ui.theme.SignRed
import com.example.drivingassistant.ui.theme.SignWhite
import com.example.drivingassistant.ui.theme.SignYellow
import com.example.drivingassistant.ui.theme.StatusAttention

/*
 * Các khối hiển thị (HUD) trên màn hình lái xe.
 * Tất cả nhận tham số scale để to hơn trên màn hình ô tô / tablet.
 *
 * Quy ước: màu và hình dạng mang nghĩa như biển báo ngoài đường.
 * Đỏ chỉ dùng cho DANGER, vàng chỉ dùng cho ATTENTION. Khối HUD nền tối đặc,
 * không dùng hiệu ứng phát sáng (ngoài nắng không thấy được).
 */

// Chữ số trên HUD: Barlow Semi Condensed, hẹp ngang để số to mà không che camera
private fun hudNumber(sizeSp: Float, scale: Float) = TextStyle(
    fontFamily = BarlowSemiCondensed,
    fontWeight = FontWeight.Bold,
    fontSize = (sizeSp * scale).sp,
    lineHeight = (sizeSp * scale).sp
)

/**
 * Biển giới hạn tốc độ đang có hiệu lực, vẽ đúng hình biển P.127:
 * nền trắng, viền đỏ, số màu mực.
 */
@Composable
internal fun SpeedLimitSign(
    limitKmh: Int,
    scale: Float,
    modifier: Modifier = Modifier
) {
    val diameter = (72 * scale).dp

    Box(
        modifier = modifier
            .size(diameter)
            .semantics { contentDescription = "Giới hạn tốc độ $limitKmh" },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(diameter)) {
            val ring = size.minDimension * 0.13f
            drawCircle(color = SignWhite)
            drawCircle(
                color = SignRed,
                radius = (size.minDimension - ring) / 2f,
                style = Stroke(width = ring)
            )
        }

        Text(
            text = limitKmh.toString(),
            style = hudNumber(if (limitKmh >= 100) 24f else 30f, scale),
            color = SignInk,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Đèn giao thông nằm ngang: đèn đang sáng tô màu đặc và có viền trắng,
 * các đèn còn lại mờ. Không thấy đèn thì cả 3 đều mờ.
 */
@Composable
internal fun TrafficLightIndicator(
    color: TrafficLightColor?,
    scale: Float,
    modifier: Modifier = Modifier
) {
    val lampSize = (28 * scale).dp

    Row(
        modifier = modifier
            .background(HudScrim, RoundedCornerShape(50))
            .border(1.dp, HudBorder, RoundedCornerShape(50))
            .padding(
                horizontal = (10 * scale).dp,
                vertical = (8 * scale).dp
            ),
        horizontalArrangement = Arrangement.spacedBy((8 * scale).dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf(
            TrafficLightColor.RED to LightRed,
            TrafficLightColor.YELLOW to LightYellow,
            TrafficLightColor.GREEN to LightGreen
        ).forEach { (lamp, lampColor) ->

            val isOn = lamp == color

            Box(
                modifier = Modifier
                    .size(lampSize)
                    .background(
                        if (isOn) lampColor else lampColor.copy(alpha = 0.22f),
                        CircleShape
                    )
                    .then(
                        if (isOn) {
                            Modifier.border((2.5 * scale).dp, SignWhite, CircleShape)
                        } else {
                            Modifier
                        }
                    )
            )
        }
    }
}

/**
 * Biển báo đang thấy: hình biển theo nhóm QCVN 41 (tròn, tam giác, chữ nhật)
 * kèm mã biển, bên cạnh là tên biển. Tên tự xuống dòng để luôn đọc được đầy đủ.
 */
@Composable
internal fun CurrentSignCard(
    code: String,
    name: String,
    scale: Float,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .background(HudScrim, RoundedCornerShape((12 * scale).dp))
            .padding(
                start = (8 * scale).dp,
                end = (12 * scale).dp,
                top = (6 * scale).dp,
                bottom = (6 * scale).dp
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy((10 * scale).dp)
    ) {
        SignShape(code = code, scale = scale)

        Text(
            text = name,
            color = SignWhite,
            fontSize = (15 * scale).sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = (18 * scale).sp
        )
    }
}

/**
 * Hình biển thu nhỏ theo nhóm:
 * P cấm: tròn trắng viền đỏ. W nguy hiểm: tam giác vàng viền đỏ.
 * R hiệu lệnh: tròn xanh. I, S chỉ dẫn / phụ: chữ nhật xanh. Khác: chữ nhật trắng.
 */
@Composable
private fun SignShape(
    code: String,
    scale: Float
) {
    val group = code.firstOrNull()
    val endOfRestriction = code.startsWith("DP")
    val side = (44 * scale).dp

    val textColor =
        when {
            endOfRestriction -> SignInk
            group == 'R' || group == 'I' || group == 'S' -> SignWhite
            else -> SignInk
        }

    Box(
        modifier = Modifier.size(width = side * 1.25f, height = side),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(width = side * 1.25f, height = side)) {
            val w = size.width
            val h = size.height
            val d = h

            when {
                endOfRestriction -> {
                    drawCircle(SignWhite, radius = d / 2f)
                    drawCircle(SignInk, radius = d / 2f - 1.dp.toPx(), style = Stroke(2.dp.toPx()))
                }

                group == 'P' -> {
                    val ring = d * 0.12f
                    drawCircle(SignWhite, radius = d / 2f)
                    drawCircle(SignRed, radius = (d - ring) / 2f, style = Stroke(ring))
                }

                group == 'W' -> {
                    val path = Path().apply {
                        moveTo(w / 2f, h * 0.04f)
                        lineTo(w * 0.97f, h * 0.96f)
                        lineTo(w * 0.03f, h * 0.96f)
                        close()
                    }
                    drawPath(path, SignYellow)
                    drawPath(
                        path,
                        SignRed,
                        style = Stroke(width = h * 0.09f, join = StrokeJoin.Round)
                    )
                }

                group == 'R' -> {
                    drawCircle(SignBlue, radius = d / 2f)
                }

                group == 'I' || group == 'S' -> {
                    drawRoundRect(
                        SignBlue,
                        size = Size(w, h),
                        cornerRadius = CornerRadius(4.dp.toPx())
                    )
                }

                else -> {
                    drawRoundRect(
                        SignWhite,
                        size = Size(w, h),
                        cornerRadius = CornerRadius(4.dp.toPx())
                    )
                }
            }
        }

        Text(
            text = if ('.' in code) code.substringAfter('.') else code.take(3),
            color = textColor,
            style = hudNumber(if (group == 'W') 11f else 13f, scale),
            maxLines = 1,
            modifier = if (group == 'W') Modifier.padding(top = (12 * scale).dp) else Modifier
        )
    }
}

/**
 * Nội dung dải cảnh báo va chạm / khoảng cách ở cạnh dưới màn hình.
 * value: con số chính (TTC hoặc khoảng cách), lớn nhất trên màn hình.
 */
internal data class HazardBand(
    val severity: WarningSeverity,
    val value: String,
    val title: String,
    val detail: String
)

/**
 * Dải cảnh báo chiếm cạnh dưới màn hình, hiện suốt lúc còn nguy cơ.
 * DANGER: nền đỏ chữ trắng. ATTENTION: nền vàng chữ mực.
 */
@Composable
internal fun HazardBandView(
    band: HazardBand,
    scale: Float,
    modifier: Modifier = Modifier,
    insets: WindowInsets = WindowInsets(0)
) {
    val danger = band.severity == WarningSeverity.DANGER
    val background = if (danger) SignRed else SignYellow
    val content = if (danger) SignWhite else SignInk

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(background)
            .windowInsetsPadding(insets)
            .padding(horizontal = (24 * scale).dp, vertical = (12 * scale).dp)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy((20 * scale).dp)
    ) {
        Text(
            text = band.value,
            style = hudNumber(64f, scale),
            color = content
        )

        Column(
            verticalArrangement = Arrangement.spacedBy((2 * scale).dp)
        ) {
            Text(
                text = band.title,
                color = content,
                fontSize = (22 * scale).sp,
                lineHeight = (26 * scale).sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = band.detail,
                color = content,
                fontSize = (17 * scale).sp,
                lineHeight = (21 * scale).sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

/**
 * Thông báo nhỏ (GPS yếu, lỗi model...).
 */
@Composable
internal fun HudNotice(
    text: String,
    scale: Float,
    modifier: Modifier = Modifier,
    color: Color = StatusAttention
) {
    Row(
        modifier = modifier
            .background(HudScrim, RoundedCornerShape(50))
            .border(1.dp, color, RoundedCornerShape(50))
            .padding(
                horizontal = (14 * scale).dp,
                vertical = (8 * scale).dp
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy((8 * scale).dp)
    ) {
        Icon(
            imageVector = Icons.Filled.Warning,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size((16 * scale).dp)
        )

        Text(
            text = text,
            color = SignWhite,
            fontSize = (14 * scale).sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
