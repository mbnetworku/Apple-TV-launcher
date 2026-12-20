# app: the launcher

The Apple TV Home launcher itself (package `com.mb.appletvlauncher`). It is a Gradle module, built from the repository root.

| | |
|---|---|
| Language | Kotlin, no AndroidX, screens built in code |
| Flavors | `modern` (minSdk 29, targetSdk 34, Android 10+) and `legacy` (minSdk 21, targetSdk 22, Android 5 to 9). Same package, install one |
| Native code | AirPlay receiver in `src/main/cpp/` (CMake), sources in [`../third_party`](../third_party) |
| Output | `AppleTVHome.apk` (modern), `AppleTVHome-Legacy.apk` (legacy) |

## Folders

| Path | What is in it |
|---|---|
| `src/main/java/com/mb/tvlauncher/` | The launcher: home, Control Center, Settings, profiles, updates, helper service |
| `src/main/java/com/mb/airplay/` | AirPlay receiver UI and logic, plus `TvDialog`, `LKeyboard` and `ReleaseNotes` used by the whole app (also built into [`airplay-app`](../airplay-app)) |
| `src/main/cpp/` | `CMakeLists.txt` and the JNI glue for the native AirPlay code |
| `src/main/res/` | Icons, banner, strings, accessibility service description |
| `src/main/assets/wallpapers/` | The 17 wallpapers that ship inside the app |
| `src/main/AndroidManifest.xml` | Permissions and components (reasons for each permission are in the [README](../README.md#privacy-and-permissions)) |

## Build

```powershell
gradle :app:assembleModernRelease    # app/build/outputs/apk/modern/release/
gradle :app:assembleLegacyRelease    # app/build/outputs/apk/legacy/release/
```

Raise `versionCode` and `versionName` in `build.gradle.kts` together with the same two numbers in [`airplay-app/build.gradle.kts`](../airplay-app/build.gradle.kts). More in [docs/TECHNICAL.md](../docs/TECHNICAL.md).
