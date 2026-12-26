plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.mb.tvlauncher"
    compileSdk = 34
    ndkVersion = "26.1.10909125"
    defaultConfig {
        applicationId = "com.mb.appletvlauncher"
        // 21 because the built-in AirPlay receiver (native code + video player) needs Android 5.0 or newer.
        minSdk = 21
        // Use modern Android behavior by default; the legacy flavor below keeps old TV Wi-Fi scans working.
        targetSdk = 26
        // The 32-bit ARM TV box is the main target; arm64 is added so it also runs on newer boxes.
        ndk { abiFilters += listOf("armeabi-v7a", "arm64-v8a") }
        externalNativeBuild { cmake { cppFlags += "-std=c++14"; arguments += "-DANDROID_STL=c++_shared" } }
        versionCode = 188
        versionName = "1.5.7"
    }
    // Pictures for Settings > More apps, used by the launcher and by AirPlay TV.
    sourceSets { getByName("main") { res.srcDir("src/main/res-apps") } }
    // Some Android 8 TV firmware returns empty Wi-Fi scans when an app targets SDK 23 or newer.
    flavorDimensions += "compatibility"
    productFlavors {
        create("legacy") {
            dimension = "compatibility"
            targetSdk = 22
            versionNameSuffix = "-legacy"
        }
        create("modern") {
            dimension = "compatibility"
            // Modern build: Android 10 (API 29) and newer, built for the newest Android API available here (14).
            minSdk = 29
            targetSdk = 34
            versionNameSuffix = "-modern"
        }
    }
    // Native part of the built-in AirPlay receiver (protocol, pairing, audio decoder).
    externalNativeBuild { cmake { path = file("src/main/cpp/CMakeLists.txt"); version = "3.22.1" } }
    buildFeatures { prefab = true }
    // Release = not debuggable, so ART fully compiles it (much smoother on slow TV CPUs).
    // Signed with the same debug key as before, so it installs over the current build and keeps its settings.
    buildTypes { release { isMinifyEnabled = false; signingConfig = signingConfigs.getByName("debug") } }
    // Keep sideload builds working while the legacy flavor intentionally uses an old target SDK.
    lint {
        checkReleaseBuilds = false
        disable += "ExpiredTargetSdkVersion"
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    // Google prebuilt OpenSSL 1.1.1 for the NDK (needed for AirPlay pairing and decryption).
    implementation("com.android.ndk.thirdparty:openssl:1.1.1q-beta-1")
    // Player for videos cast from an iPhone (plain files and HLS streams).
    implementation("androidx.media3:media3-exoplayer:1.2.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.2.1")
}
