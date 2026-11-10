package com.example.drivingassistant.screen.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.drivingassistant.network.VehicleCountsDto
import com.example.drivingassistant.network.orderedCounts
import com.example.drivingassistant.ui.components.SectionCard
import com.example.drivingassistant.ui.components.StatTile

/** Ghi chú khi hành trình không có số liệu đếm xe (vehicleCounts == null). */
const val VEHICLES_NOT_COUNTED_NOTE =
    "Không đếm phương tiện trong hành trình này (chưa có model phát hiện xe)"

/**
 * Thẻ "Phương tiện": mỗi lớp 1 ô theo thứ tự hiển thị, cuối cùng là tổng.
 * counts == null: hành trình không đếm, khác với đếm được 0 xe.
 */
@Composable
fun VehicleCountsCard(
    counts: VehicleCountsDto?,
    modifier: Modifier = Modifier
) {
    SectionCard(
        modifier = modifier,
        title = "Phương tiện"
    ) {
        if (counts == null) {
            Text(
                text = VEHICLES_NOT_COUNTED_NOTE,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            VehicleCountTiles(counts)
        }
    }
}

/** Các ô số xe theo lớp + tổng, xếp 3 ô một hàng. */
@Composable
fun VehicleCountTiles(counts: VehicleCountsDto) {
    val tiles =
        counts.orderedCounts().map { (vehicle, count) -> vehicle.displayName to count } +
            ("Tổng" to counts.total)

    tiles.chunked(3).forEach { rowTiles ->
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            rowTiles.forEach { (label, value) ->
                StatTile(
                    label = label,
                    value = value.toString(),
                    modifier = Modifier.weight(1f)
                )
            }
            // Hàng cuối thiếu ô: giữ độ rộng bằng các hàng trên
            repeat(3 - rowTiles.size) {
                Box(modifier = Modifier.weight(1f))
            }
        }
    }
}

/**
 * 1 dòng thống kê: tên + thanh tỉ lệ + số lượng.
 */
@Composable
fun WarningTypeRow(
    name: String,
    count: Int,
    fraction: Float
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )

            Text(
                text = count.toString(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}
