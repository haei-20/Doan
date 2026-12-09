package com.example.drivingassistant.data.remote

import com.example.drivingassistant.BuildConfig
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object RetrofitClient {

    // Đặt trong local.properties: api.baseUrl=... (xem app/build.gradle.kts)
    private val BASE_URL = BuildConfig.API_BASE_URL

    private val okHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(
                10,
                TimeUnit.SECONDS
            )
            .readTimeout(
                10,
                TimeUnit.SECONDS
            )
            .writeTimeout(
                10,
                TimeUnit.SECONDS
            )
            .retryOnConnectionFailure(true)
            // ngrok bản miễn phí có thể chèn trang cảnh báo thay cho phản hồi API;
            // header này bảo ngrok bỏ qua trang đó (server khác thì không ảnh hưởng)
            .addInterceptor { chain ->
                chain.proceed(
                    chain.request()
                        .newBuilder()
                        .header("ngrok-skip-browser-warning", "true")
                        .build()
                )
            }
            .addInterceptor(AuthInterceptor)
            .build()

    val api: ApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(
                GsonConverterFactory.create()
            )
            .build()
            .create(ApiService::class.java)
    }
}
