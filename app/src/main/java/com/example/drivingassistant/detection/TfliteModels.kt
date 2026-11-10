package com.example.drivingassistant.detection

import android.content.Context
import java.io.FileInputStream
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel

/**
 * Nạp file model .tflite trong assets bằng mmap (không chép vào bộ nhớ heap).
 * Ném FileNotFoundException nếu asset không tồn tại.
 */
fun loadTfliteModel(context: Context, assetName: String): MappedByteBuffer {

    context.assets.openFd(assetName).use { fileDescriptor ->

        FileInputStream(fileDescriptor.fileDescriptor).use { inputStream ->

            return inputStream.channel.map(
                FileChannel.MapMode.READ_ONLY,
                fileDescriptor.startOffset,
                fileDescriptor.declaredLength
            )
        }
    }
}
