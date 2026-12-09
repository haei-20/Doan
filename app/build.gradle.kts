import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)

    // Dùng cho Room
    id("com.google.devtools.ksp") version "2.3.10"
}

// Địa chỉ backend đọc từ local.properties (không commit), ví dụ:
//   api.baseUrl=https://ten-mien.ngrok-free.app/
//   api.baseUrl=http://192.168.0.107:8000/
// Không khai báo thì dùng 10.0.2.2 (máy tính chạy emulator)
val apiBaseUrl: String =
    Properties()
        .apply {
            rootProject.file("local.properties")
                .takeIf { it.exists() }
                ?.inputStream()
                ?.use { load(it) }
        }
        .getProperty("api.baseUrl", "http://10.0.2.2:8000/")
        .trim()
        .let { if (it.endsWith("/")) it else "$it/" }

// Khoá ký bản release đọc từ keystore.properties ở thư mục gốc (không commit):
//   storeFile=D:/keys/driving-assistant.jks
//   storePassword=...
//   keyAlias=driving-assistant
//   keyPassword=...
// Không có file này thì bản release ký tạm bằng khoá debug (cài lên máy được, không upload lên Play được)
val releaseKeystore: Properties? =
    rootProject.file("keystore.properties")
        .takeIf { it.exists() }
        ?.let { file -> Properties().apply { file.inputStream().use { load(it) } } }

android {
    namespace = "com.example.drivingassistant"

    compileSdk {
        version = release(37)
    }

    defaultConfig {
        // Google Play không nhận package com.example.*; namespace (package của mã) giữ nguyên
        applicationId = "vn.edu.ptit.drivingassistant"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner =
            "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "API_BASE_URL", "\"$apiBaseUrl\"")

        // Chỉ cho phép HTTP không mã hoá khi backend cấu hình là http://
        // (IP trong mạng LAN, emulator); dùng https (ngrok...) thì chặn
        manifestPlaceholders["usesCleartextTraffic"] =
            apiBaseUrl.startsWith("http://").toString()
    }

    signingConfigs {
        releaseKeystore?.let { keystore ->
            create("release") {
                storeFile = file(keystore.getProperty("storeFile"))
                storePassword = keystore.getProperty("storePassword")
                keyAlias = keystore.getProperty("keyAlias")
                keyPassword = keystore.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            // R8 thu gọn và làm rối mã; quy tắc giữ lớp Gson ở src/main/keepRules/rules.keep
            optimization {
                enable = true
            }

            // Chưa có keystore.properties thì tạm ký bằng khoá debug để cài thẳng lên máy
            // (chạy thử / đo FPS bản release). Bản này KHÔNG dùng để đưa lên Play.
            signingConfig =
                if (releaseKeystore != null) {
                    signingConfigs.getByName("release")
                } else {
                    signingConfigs.getByName("debug")
                }
        }
    }

    compileOptions {
        sourceCompatibility =
            JavaVersion.VERSION_11

        targetCompatibility =
            JavaVersion.VERSION_11
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // Không nén file model để LiteRT map thẳng từ assets
    androidResources {
        noCompress += "tflite"
    }

    // Unit test chạy trên JVM: lớp Android (RectF...) trả giá trị mặc định thay vì ném lỗi
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {

    implementation(
        platform(libs.androidx.compose.bom)
    )

    implementation(
        libs.androidx.activity.compose
    )

    implementation(
        libs.androidx.compose.material3
    )

    implementation(
        libs.androidx.compose.ui
    )

    implementation(
        libs.androidx.compose.ui.graphics
    )

    implementation(
        libs.androidx.compose.ui.tooling.preview
    )

    // Bộ icon Material (nút quay lại, GPS, camera, cảnh báo...)
    implementation(
        "androidx.compose.material:material-icons-core:1.7.8"
    )

    implementation(
        libs.androidx.core.ktx
    )

    implementation(
        libs.androidx.lifecycle.runtime.ktx
    )

    // MVVM: viewModel() và collectAsStateWithLifecycle()
    implementation(
        libs.androidx.lifecycle.viewmodel.compose
    )

    implementation(
        libs.androidx.lifecycle.runtime.compose
    )


    // Navigation
    implementation(
        "androidx.navigation:navigation-compose:2.10.2"
    )


    // CameraX
    val cameraxVersion = "1.6.2"

    implementation(
        "androidx.camera:camera-core:$cameraxVersion"
    )

    implementation(
        "androidx.camera:camera-camera2:$cameraxVersion"
    )

    implementation(
        "androidx.camera:camera-lifecycle:$cameraxVersion"
    )

    implementation(
        "androidx.camera:camera-view:$cameraxVersion"
    )


    // GPS
    implementation(
        "com.google.android.gms:play-services-location:21.4.0"
    )


    // Retrofit / Backend
    implementation(
        "com.squareup.retrofit2:retrofit:3.0.0"
    )

    implementation(
        "com.squareup.retrofit2:converter-gson:3.0.0"
    )

    implementation(
        "com.squareup.okhttp3:okhttp:5.5.0"
    )


    // -------------------------------------------------
    // Room - lưu warning tạm trên điện thoại khi mất mạng
    // -------------------------------------------------

    val roomVersion = "2.8.5"

    implementation(
        "androidx.room:room-runtime:$roomVersion"
    )

    implementation(
        "androidx.room:room-ktx:$roomVersion"
    )

    ksp(
        "androidx.room:room-compiler:$roomVersion"
    )


    // -------------------------------------------------
    // WorkManager - tự đồng bộ khi mạng trở lại
    // -------------------------------------------------

    implementation(
        "androidx.work:work-runtime-ktx:2.12.0"
    )


    // -------------------------------------------------
    // LiteRT (TensorFlow Lite) - chạy model YOLO
    // nhận diện biển báo + đèn giao thông trên điện thoại
    // -------------------------------------------------

    implementation(
        "com.google.ai.edge.litert:litert:1.4.0"
    )


    // Test
    testImplementation(
        libs.junit
    )

    testImplementation(
        libs.kotlinx.coroutines.test
    )

    androidTestImplementation(
        platform(libs.androidx.compose.bom)
    )

    androidTestImplementation(
        libs.androidx.compose.ui.test.junit4
    )

    androidTestImplementation(
        libs.androidx.espresso.core
    )

    androidTestImplementation(
        libs.androidx.junit
    )

    debugImplementation(
        libs.androidx.compose.ui.test.manifest
    )

    debugImplementation(
        libs.androidx.compose.ui.tooling
    )
}