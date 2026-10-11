package com.example.drivingassistant.widget

import androidx.camera.core.CameraSelector
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner

@Composable
fun CameraPreview(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val cameraController = remember {
        LifecycleCameraController(context).apply {

            cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

            setEnabledUseCases(
                CameraController.IMAGE_CAPTURE
            )
        }
    }

    DisposableEffect(lifecycleOwner) {

        cameraController.bindToLifecycle(lifecycleOwner)

        onDispose {
            cameraController.unbind()
        }
    }

    AndroidView(
        modifier = modifier.fillMaxSize(),
        factory = { context ->
            PreviewView(context).apply {

                scaleType = PreviewView.ScaleType.FILL_CENTER

                controller = cameraController
            }
        }
    )
}