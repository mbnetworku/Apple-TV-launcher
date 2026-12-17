# Developer Mode (for Android TV)

A tiny helper that turns on Android's hidden **Developer options** when pressing **Build** seven times does not work on your TV box.

1. Open the app and follow the three steps on screen. The only thing you do by hand is switch on the *Developer Mode helper* once in **Settings → Accessibility**.
2. Press the big button. The helper opens **Settings → About**, finds the **Build** row and presses it seven times for you (exactly what you would do with the remote).
3. When **Developer options** are on, the button changes to *Open Developer options*, where you switch on **USB debugging**.

**Privacy.** The helper only looks at the Settings screen to find the "Build" row. Nothing is stored or sent anywhere, and the app has no internet permission.

Download: <https://github.com/mbnetworku/Apple-TV-launcher/releases/download/devmode-v2.0/DeveloperMode-TV.apk>

Build it yourself (JDK 17, Android SDK platform 34, Gradle 8.7): `gradle assembleRelease` in this folder. The APK is `app/build/outputs/apk/release/app-release.apk`.
