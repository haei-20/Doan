package com.example.drivingassistant.data.remote

import com.example.drivingassistant.data.local.AuthSession
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Gắn "Authorization: Bearer <token>" vào mọi request khi đã đăng nhập.
 * Backend trả 401 (token hết hạn / đã đăng xuất ở nơi khác) thì xoá phiên,
 * app tự quay về màn Đăng nhập.
 */
object AuthInterceptor : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val token = AuthSession.token

        val request =
            if (token != null) {
                chain.request()
                    .newBuilder()
                    .header("Authorization", "Bearer $token")
                    .build()
            } else {
                chain.request()
            }

        val response = chain.proceed(request)

        // Sai mật khẩu ở màn đăng nhập cũng là 401, không phải hết phiên
        val isLoginCall = request.url.encodedPath.startsWith("/auth/login")

        if (response.code == 401 && token != null && !isLoginCall) {
            AuthSession.clear()
        }

        return response
    }
}
