# airplay-app: AirPlay TV

A small separate app that does only AirPlay: mirror an iPhone, iPad or Mac, cast videos and cast YouTube. It does not change your home screen. Package `com.mb.airplayreceiver`, label **AirPlay TV**, release file `AirPlayTV.apk` (Android 5 or newer, about 7 MB).

Install it on a TV with Downloader code `9658857`, or use [AirPlayTV.apk](https://github.com/mbnetworku/Apple-TV-launcher/releases/latest/download/AirPlayTV.apk). Do not install it on a TV that already runs Apple TV Home: the launcher contains AirPlay, and both would announce the same name.

## How it is built

It has almost no code of its own. `build.gradle.kts` adds the launcher's `com.mb.airplay` folder as a source folder and reuses the launcher's CMake file, so a change to AirPlay in [`app`](../app) changes both apps.

| Path | What is in it |
|---|---|
| `src/main/AndroidManifest.xml` | Its own, smaller permission list |
| `src/main/java/com/mb/airplaytv/` | `AirPlayApp`, `AirPlayService` (foreground service), `BootReceiver` |
| `src/main/java/com/mb/tvlauncher/` | Small copies of `DisplayScale` and `LToast` |
| `src/main/res/` | Icon, banner and strings |

```powershell
gradle :airplay-app:assembleRelease    # airplay-app/build/outputs/apk/release/
```

Keep `versionCode` and `versionName` equal to the launcher's, because the app compares its version with the release tag. See [docs/TECHNICAL.md](../docs/TECHNICAL.md#airplay-stack).
