plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.mb.tvlauncher"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.mb.appletvlauncher"
        minSdk = 17
        // Use modern Android behavior by default; the legacy flavor below keeps old TV Wi-Fi scans working.
        targetSdk = 26
        versionCode = 81
        versionName = "1.2.60"
    }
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
            // SDK 26 removes Android 12's old-target warning while keeping minSdk 17 support.
            targetSdk = 26
            versionNameSuffix = "-modern"
        }
    }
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
