package com.example.drivingassistant.utils

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * Khoá màn hình ngang khi composable này đang hiển thị; rời màn thì trả lại hướng cũ.
 *
 * Màn lái xe và màn hiệu chỉnh phải cùng hướng: điện thoại nằm ngang trên giá như khi
 * lái. Hiệu chỉnh vị trí camera ([com.example.drivingassistant.collision.CameraGeometry])
 * lưu kèm hướng khung hình và không dùng được ở hướng khác.
 */
@Composable
fun LockLandscapeOrientation() {

    val context = LocalContext.current

    val activity = remember(context) { context.findActivity() }

    DisposableEffect(activity) {
        val previousOrientation = activity?.requestedOrientation

        activity?.requestedOrientation =
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

        onDispose {
            if (previousOrientation != null) {
                activity.requestedOrientation = previousOrientation
            }
        }
    }
}

tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
