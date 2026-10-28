plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)

    // Dùng cho Room
    id("com.google.devtools.ksp") version "2.3.10"
}

android {
    namespace = "com.example.drivingassistant"

    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.drivingassistant"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner =
            "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = false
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
    }

    // Không nén file model để LiteRT map thẳng từ assets
    androidResources {
        noCompress += "tflite"
        noCompress += "onnx"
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


    // -------------------------------------------------
    // ONNX Runtime - chạy model YOLO11-dist
    // nhận diện xe, người + ước lượng khoảng cách
    // -------------------------------------------------

    implementation(
        "com.microsoft.onnxruntime:onnxruntime-android:1.31.1"
    )


    // Test
    testImplementation(
        libs.junit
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