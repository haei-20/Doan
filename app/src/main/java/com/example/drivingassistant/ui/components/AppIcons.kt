package com.example.drivingassistant.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.materialIcon
import androidx.compose.material.icons.materialPath
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Hai icon Material chỉ có trong gói material-icons-extended. App chỉ dùng gói
 * material-icons-core nên khai báo lại ở đây, cùng đường vẽ với bản gốc
 * (Material Icons, Apache 2.0), thay vì kéo cả gói extended vào.
 */

/** Hình vuông "dừng", dùng cho nút Kết thúc hành trình. */
val Icons.Filled.Stop: ImageVector
    get() = stopIcon ?: materialIcon(name = "Filled.Stop") {
        materialPath {
            moveTo(6.0f, 6.0f)
            horizontalLineToRelative(12.0f)
            verticalLineToRelative(12.0f)
            horizontalLineTo(6.0f)
            close()
        }
    }.also { stopIcon = it }

/** Mũi tên đi thẳng, dùng cho biểu tượng app. */
val Icons.Filled.ArrowUpward: ImageVector
    get() = arrowUpwardIcon ?: materialIcon(name = "Filled.ArrowUpward") {
        materialPath {
            moveTo(4.0f, 12.0f)
            lineToRelative(1.41f, 1.41f)
            lineTo(11.0f, 7.83f)
            verticalLineTo(20.0f)
            horizontalLineToRelative(2.0f)
            verticalLineTo(7.83f)
            lineToRelative(5.58f, 5.59f)
            lineTo(20.0f, 12.0f)
            lineToRelative(-8.0f, -8.0f)
            lineToRelative(-8.0f, 8.0f)
            close()
        }
    }.also { arrowUpwardIcon = it }

private var stopIcon: ImageVector? = null
private var arrowUpwardIcon: ImageVector? = null
