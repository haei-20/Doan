package com.example.drivingassistant.screen.driving

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.drivingassistant.collision.CollisionSceneState
import com.example.drivingassistant.collision.TtcStatus
import com.example.drivingassistant.detection.TrafficLightColor
import com.example.drivingassistant.model.WarningSeverity
import com.example.drivingassistant.ui.theme.LightGreen
import com.example.drivingassistant.ui.theme.LightRed
import com.example.drivingassistant.ui.theme.LightYellow
import com.example.drivingassistant.ui.theme.StatusAttention
import com.example.drivingassistant.ui.theme.StatusDanger
import java.util.Locale

/*
 * Các khối hiển thị (HUD) trên màn hình lái xe.
 * Tất cả nhận tham số scale để to hơn trên màn hình ô tô / tablet.
 */

// Nền mờ chung cho các khối HUD nằm trên camera
internal val HudBackground = Color(0xCC0B0F14)
internal val HudBorder = Color(0x33FFFFFF)

@Composable
internal fun SpeedPanel(
    speedKmh: Int,
    isOverSpeed: Boolean,
    scale: Float,
    modifier: Modifier = Modifier
) {
    val speedColor by animateColorAsState(
        targetValue = if (isOverSpeed) StatusDanger else Color.White,
        label = "speedColor"
    )

    Column(
        modifier = modifier
            .widthIn(min = (112 * scale).dp)
            .background(HudBackground, RoundedCornerShape((22 * scale).dp))
            .border(
                width = if (isOverSpeed) 2.dp else 1.dp,
                color = if (isOverSpeed) StatusDanger else HudBorder,
                shape = RoundedCornerShape((22 * scale).dp)
            )
            .padding(
                horizontal = (16 * scale).dp,
                vertical = (10 * scale).dp
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = speedKmh.toString(),
            color = speedColor,
            fontSize = (52 * scale).sp,
            fontWeight = FontWeight.Black,
            lineHeight = (54 * scale).sp
        )

        Text(
            text = "km/h",
            color = Color.White.copy(alpha = 0.7f),
            fontSize = (13 * scale).sp,
            fontWeight = FontWeight.Medium
        )
    }
}

/**
 * Cột đèn giao thông nằm ngang: đèn nào đang sáng thì phát sáng,
 * các đèn còn lại mờ. Không thấy đèn thì cả 3 đều mờ.
 */
@Composable
internal fun TrafficLightIndicator(
    color: TrafficLightColor?,
    scale: Float,
    modifier: Modifier = Modifier
) {
    val lampSize = (26 * scale).dp

    Row(
        modifier = modifier
            .background(HudBackground, RoundedCornerShape(50))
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
                    .then(
                        if (isOn) {
                            Modifier.shadow(
                                elevation = 10.dp,
                                shape = CircleShape,
                                ambientColor = lampColor,
                                spotColor = lampColor
                            )
                        } else {
                            Modifier
                        }
                    )
                    .background(
                        if (isOn) lampColor else lampColor.copy(alpha = 0.18f),
                        CircleShape
                    )
            )
        }
    }
}

private val VietnameseLocale = Locale.forLanguageTag("vi")

/**
 * Xe phía trước: khoảng cách, TTC (khi đang lại gần) và số xe đã đếm trong hành trình.
 * Viền và chữ khoảng cách đổi màu theo mức nguy cơ: đỏ (va chạm nguy hiểm),
 * hổ phách (va chạm mức chú ý hoặc thiếu khoảng cách an toàn), trắng (bình thường).
 */
@Composable
internal fun LeadVehiclePanel(
    scene: CollisionSceneState,
    scale: Float,
    modifier: Modifier = Modifier
) {
    val lead = scene.leadVehicle
    val distance = lead?.motion?.distanceMeters

    val accent =
        when {
            scene.collisionRisk?.severity == WarningSeverity.DANGER -> StatusDanger
            scene.collisionRisk != null || scene.distanceRisk != null -> StatusAttention
            else -> Color.White
        }

    val leadText =
        if (distance != null) {
            String.format(VietnameseLocale, "Xe trước %.0f m", distance)
        } else {
            "Chưa thấy xe phía trước"
        }

    val ttcSeconds =
        lead?.motion
            ?.takeIf { it.ttcStatus == TtcStatus.VALID }
            ?.ttcSeconds

    Column(
        modifier = modifier
            .widthIn(max = (200 * scale).dp)
            .background(HudBackground, RoundedCornerShape((16 * scale).dp))
            .border(
                width = if (accent == Color.White) 1.dp else 2.dp,
                color = if (accent == Color.White) HudBorder else accent,
                shape = RoundedCornerShape((16 * scale).dp)
            )
            .padding(
                horizontal = (12 * scale).dp,
                vertical = (8 * scale).dp
            ),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy((2 * scale).dp)
    ) {
        Text(
            text = leadText,
            color = accent,
            fontSize = (18 * scale).sp,
            fontWeight = FontWeight.Bold
        )

        if (ttcSeconds != null) {
            Text(
                text = String.format(VietnameseLocale, "TTC %.1f s", ttcSeconds),
                color = accent,
                fontSize = (15 * scale).sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (scene.focal?.calibrated == false) {
            Text(
                text = "chưa hiệu chỉnh",
                color = Color.White.copy(alpha = 0.6f),
                fontSize = (11 * scale).sp
            )
        }

        Text(
            text = "Đã đếm: ${scene.vehicleCounts.values.sum()} xe",
            color = Color.White.copy(alpha = 0.8f),
            fontSize = (13 * scale).sp,
            fontWeight = FontWeight.Medium
        )
    }
}

// Nền thẻ biển báo trong hơn các khối HUD khác vì thẻ to và có thể hiện nhiều thẻ
private val SignCardBackground = Color(0x990B0F14)

/**
 * Biển báo đang thấy: huy hiệu mã biển (màu theo nhóm biển) + tên biển.
 * Tên biển tự xuống dòng để luôn đọc được đầy đủ, không bị cắt "...".
 */
@Composable
internal fun CurrentSignCard(
    code: String,
    name: String,
    scale: Float,
    modifier: Modifier = Modifier
) {
    val badgeColor = signGroupColor(code)

    Row(
        modifier = modifier
            .background(SignCardBackground, RoundedCornerShape((16 * scale).dp))
            .border(1.dp, HudBorder, RoundedCornerShape((16 * scale).dp))
            .padding(
                horizontal = (10 * scale).dp,
                vertical = (8 * scale).dp
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy((10 * scale).dp)
    ) {
        Box(
            modifier = Modifier
                .height((36 * scale).dp)
                .widthIn(min = (58 * scale).dp)
                .background(badgeColor, RoundedCornerShape((10 * scale).dp))
                .padding(horizontal = (6 * scale).dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = code,
                color = Color.White,
                fontSize = (13 * scale).sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }

        Text(
            text = name,
            color = Color.White,
            fontSize = (14 * scale).sp,
            fontWeight = FontWeight.Bold,
            lineHeight = (17 * scale).sp
        )
    }
}

/**
 * Banner cảnh báo lớn ở phía trên giữa màn hình.
 */
@Composable
internal fun AlertBanner(
    message: String,
    severity: WarningSeverity,
    scale: Float,
    modifier: Modifier = Modifier
) {
    val color =
        if (severity == WarningSeverity.DANGER) StatusDanger else StatusAttention

    val contentColor =
        if (severity == WarningSeverity.DANGER) Color.White else Color.Black

    Row(
        modifier = modifier
            .shadow(12.dp, RoundedCornerShape((18 * scale).dp))
            .background(color, RoundedCornerShape((18 * scale).dp))
            .padding(
                horizontal = (18 * scale).dp,
                vertical = (12 * scale).dp
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy((10 * scale).dp)
    ) {
        Icon(
            imageVector = Icons.Filled.Warning,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size((28 * scale).dp)
        )

        Text(
            text = message,
            color = contentColor,
            fontSize = (18 * scale).sp,
            fontWeight = FontWeight.Bold,
            lineHeight = (22 * scale).sp
        )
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
            .background(HudBackground, RoundedCornerShape(50))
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
            color = Color.White,
            fontSize = (13 * scale).sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

/**
 * Màu theo nhóm biển báo QCVN 41:
 * P cấm (đỏ), W nguy hiểm (vàng cam), R hiệu lệnh (xanh dương),
 * I / S chỉ dẫn, biển phụ (xanh dương đậm).
 */
private fun signGroupColor(code: String): Color =
    when (code.firstOrNull()) {
        'P' -> Color(0xFFD7262E)
        'W' -> Color(0xFFE08A00)
        'R' -> Color(0xFF1565C0)
        'I', 'S' -> Color(0xFF0D47A1)
        else -> Color(0xFF455A64)
    }
