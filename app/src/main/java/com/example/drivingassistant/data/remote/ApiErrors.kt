package com.example.drivingassistant.data.remote

import com.google.gson.JsonParser
import retrofit2.HttpException
import java.io.IOException

/**
 * Đổi lỗi gọi API thành câu thông báo cho người dùng.
 * Backend trả {"detail": "..."} bằng tiếng Việt thì hiện nguyên câu đó.
 */
fun Throwable.toUserMessage(
    fallback: String = "Đã có lỗi xảy ra, vui lòng thử lại."
): String {
    return when (this) {
        is IOException ->
            "Không kết nối được máy chủ. Vui lòng kiểm tra mạng và thử lại."

        is HttpException -> {
            val detail =
                try {
                    response()
                        ?.errorBody()
                        ?.string()
                        ?.let { JsonParser.parseString(it).asJsonObject.get("detail") }
                        ?.takeIf { it.isJsonPrimitive }
                        ?.asString
                } catch (e: Exception) {
                    null
                }

            when {
                detail != null -> detail
                code() == 422 -> "Thông tin nhập chưa hợp lệ."
                code() >= 500 -> "Máy chủ đang gặp lỗi, vui lòng thử lại sau."
                else -> fallback
            }
        }

        else -> fallback
    }
}
