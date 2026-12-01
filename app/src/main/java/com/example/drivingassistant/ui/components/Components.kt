package com.example.drivingassistant.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.drivingassistant.preview.PartPreviews
import com.example.drivingassistant.preview.PortraitPreviews
import com.example.drivingassistant.preview.PreviewApp
import com.example.drivingassistant.preview.PreviewPart

/**
 * Màn hình rộng (điện thoại xoay ngang, tablet, màn hình ô tô)
 * thì chia 2 cột, màn hình hẹp thì xếp 1 cột.
 */
fun isWideLayout(maxWidth: Dp, maxHeight: Dp): Boolean =
    maxWidth >= 600.dp && maxWidth > maxHeight

/** Bo góc chung của thẻ và nút. */
val CardShape = RoundedCornerShape(16.dp)

/**
 * Tiêu đề màn hình + nút quay lại.
 */
@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Quay lại"
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(
                    start = if (onBack == null) 16.dp else 4.dp,
                    top = 4.dp,
                    end = 8.dp,
                    bottom = 4.dp
                )
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        actions()
    }
}

/**
 * Thẻ nội dung có tiêu đề nhỏ.
 */
@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(MaterialTheme.colorScheme.surface)
            .padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (title != null) {
            // Thẻ có lề trong nhỏ (danh sách lựa chọn) vẫn canh tiêu đề thẳng hàng 16dp
            val titleInset = (16.dp - contentPadding).coerceAtLeast(0.dp)

            SectionTitle(
                text = title,
                modifier = Modifier.padding(start = titleInset, top = titleInset)
            )
        }

        content()
    }
}

/**
 * Tiêu đề nhóm nội dung.
 */
@Composable
fun SectionTitle(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        modifier = modifier
    )
}

/** 1 ô số liệu của [StatRow]; accent = null thì số màu chữ thường. */
data class Stat(
    val label: String,
    val value: String,
    val unit: String? = null,
    val accent: Color? = null
)

/**
 * Hàng ô số liệu bằng nhau. Cỡ chữ lớn thì mỗi ô 1 dòng để số không bị cắt.
 */
@Composable
fun StatRow(vararg stats: Stat) {
    if (LocalDensity.current.fontScale >= LARGE_FONT_SCALE) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            stats.forEach { StatTile(it, Modifier.fillMaxWidth()) }
        }
    } else {
        Row(
            modifier = Modifier.height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            stats.forEach {
                StatTile(
                    stat = it,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        }
    }
}

private const val LARGE_FONT_SCALE = 1.5f

/**
 * Ô số liệu: tên nhỏ ở trên, giá trị to ở dưới.
 */
@Composable
private fun StatTile(
    stat: Stat,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(CardShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = stat.label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Text(
            text = if (stat.unit != null && stat.value != "--") {
                "${stat.value} ${stat.unit}"
            } else {
                stat.value
            },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = stat.accent ?: MaterialTheme.colorScheme.onSurface
        )
    }
}

/**
 * Dòng hành trình: icon + 2 dòng chữ + mũi tên.
 */
@Composable
fun TripRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: String? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(24.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium
            )

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (badge != null) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Nút phụ: chỉ có viền, đứng cạnh nút chính (Button).
 * Viền mặc định của OutlinedButton là màu đường kẻ, quá mờ để nhận ra là nút.
 */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = MaterialTheme.colorScheme.primary
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = CardShape,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.run { if (enabled) outline else outlineVariant }
        ),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = color),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Text(text = text, textAlign = TextAlign.Center)
    }
}

/**
 * Dòng trạng thái: màu chỉ nằm ở icon, chữ giữ màu thường để đủ tương phản
 * và người không phân biệt được màu vẫn đọc được.
 */
@Composable
fun StatusLine(
    text: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyMedium
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            // Cao bằng 1 dòng chữ để thẳng hàng với dòng đầu ở mọi cỡ chữ
            modifier = Modifier
                .width(16.dp)
                .height(with(LocalDensity.current) { style.lineHeight.toDp() })
        )

        Text(
            text = text,
            style = style,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/**
 * Trạng thái đang tải / lỗi / trống ở giữa màn hình.
 */
@Composable
fun CenterMessage(
    message: String?,
    modifier: Modifier = Modifier,
    loading: Boolean = false,
    icon: ImageVector? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (loading) {
            CircularProgressIndicator()
        }

        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(48.dp)
            )
        }

        if (message != null) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }

        if (actionLabel != null && onAction != null) {
            SecondaryButton(text = actionLabel, onClick = onAction)
        }
    }
}

// ----- Xem trước trong Android Studio (bấm Split) -----

@PartPreviews
@Composable
private fun ComponentsPreview() = PreviewPart {
    ScreenHeader(title = "Tiêu đề màn hình", subtitle = "Dòng phụ", onBack = {})

    val stats = arrayOf(Stat("Quãng đường", "18,4", "km"), Stat("Thời lượng", "45 phút"))

    // Khối phải dùng biến ở đây để R8 bỏ được khỏi bản release, xem HomePreview
    SectionCard(title = "Thẻ nội dung") {
        StatRow(*stats)
    }

    SectionTitle(text = "Tiêu đề mục")

    SecondaryButton(text = "Nút phụ", onClick = {})

    TripRow(
        title = "Hôm qua, 17:40",
        subtitle = "18,4 km · 45 phút",
        icon = Icons.Filled.DateRange,
        onClick = {}
    )
}

@PortraitPreviews
@Composable
private fun CenterMessagePreview() = PreviewApp {
    CenterMessage(
        message = "Chưa có hành trình nào.",
        icon = Icons.Filled.DateRange,
        actionLabel = "Thử lại",
        onAction = {}
    )
}
