package com.example.drivingassistant.preview

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.drivingassistant.ui.theme.DrivingAssistantTheme

/*
 * Dùng chung cho các @Preview ở cuối mỗi file màn hình: mở file trong Android Studio rồi bấm
 * Split là thấy màn hình đó, không cần điện thoại hay backend.
 * Preview gọi hàm *Content (không có ViewModel) với dữ liệu mẫu ở PreviewData.
 * App không gọi tới package này nên R8 bỏ nó khỏi bản release.
 */

private const val PORTRAIT = "spec:width=411dp,height=891dp"
private const val LANDSCAPE = "spec:width=891dp,height=411dp"

/** Cả màn hình, điện thoại dọc, giao diện sáng và tối. */
@Preview(name = "Sáng", device = PORTRAIT)
@Preview(name = "Tối", device = PORTRAIT, uiMode = Configuration.UI_MODE_NIGHT_YES)
internal annotation class PortraitPreviews

/** Cả màn hình, điện thoại ngang. */
@Preview(name = "Ngang", device = LANDSCAPE)
internal annotation class LandscapePreview

/** Một khối giao diện, sáng và tối. */
@Preview(name = "Sáng", widthDp = 411)
@Preview(name = "Tối", widthDp = 411, uiMode = Configuration.UI_MODE_NIGHT_YES)
internal annotation class PartPreviews

/** Khung cho preview cả màn hình: theme + nền giống DrivingAssistantApp. */
@Composable
internal fun PreviewApp(content: @Composable () -> Unit) =
    PreviewSurface(Modifier.fillMaxSize(), content)

/** Khung cho preview từng khối, xếp dọc. */
@Composable
internal fun PreviewPart(content: @Composable ColumnScope.() -> Unit) =
    PreviewSurface(Modifier) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }

@Composable
private fun PreviewSurface(
    modifier: Modifier,
    content: @Composable () -> Unit
) {
    DrivingAssistantTheme {
        Surface(
            modifier = modifier,
            color = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground,
            content = content
        )
    }
}
