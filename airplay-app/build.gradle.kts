// "AirPlay TV": the AirPlay receiver on its own, for people who do not want the Apple TV Home launcher.
// It uses exactly the same AirPlay code (package com.mb.airplay) and the same native library as the launcher; nothing is copied.
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.mb.airplayreceiver"
    compileSdk = 34
    ndkVersion = "26.1.10909125"
    defaultConfig {
        applicationId = "com.mb.airplayreceiver"
        minSdk = 21
        targetSdk = 34
        ndk { abiFilters += listOf("armeabi-v7a", "arm64-v8a") }
        externalNativeBuild { cmake { cppFlags += "-std=c++14"; arguments += "-DANDROID_STL=c++_shared" } }
        // Same numbers as the launcher release it is published with (AirPlayTV.apk is attached to the same GitHub release),
        // so the app can compare its version with the release tag. Keep these equal to app/build.gradle.kts.
        versionCode = 188
        versionName = "1.5.7"
    }
    // The AirPlay screens and receiver live in the launcher's source folder; this app builds the very same files.
    sourceSets { getByName("main") { java.srcDir("../app/src/main/java/com/mb/airplay"); res.srcDir("../app/src/main/res-apps") } }
    externalNativeBuild { cmake { path = file("../app/src/main/cpp/CMakeLists.txt"); version = "3.22.1" } }
    buildFeatures { prefab = true }
    buildTypes { release { isMinifyEnabled = false; signingConfig = signingConfigs.getByName("debug") } }
    lint { checkReleaseBuilds = false; disable += "ExpiredTargetSdkVersion" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation("com.android.ndk.thirdparty:openssl:1.1.1q-beta-1")
    implementation("androidx.media3:media3-exoplayer:1.2.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.2.1")
}
