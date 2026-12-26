# Apple TV Home: technical guide

For developers and technical users. If you only want to use the launcher, the [README](../README.md) is all you need, and the full guide for users is [USER-GUIDE.md](USER-GUIDE.md).

**Contents:** [Overview](#overview) · [Project layout](#project-layout) · [Repository map](#repository-map) · [Architecture](#architecture) · [Data and preferences](#data-and-preferences) · [Network and privacy](#network-and-privacy) · [Permissions](#permissions) · [AirPlay stack](#airplay-stack) · [Update system](#update-system) · [Build](#build-from-source) · [Release flow](#publishing-a-release) · [Testing on a TV](#testing-on-a-tv) · [Performance](#performance-and-4k) · [Gotchas](#gotchas) · [Contributing](#contributing)

---

## Overview

| | |
|---|---|
| Language | **Kotlin**, no AndroidX in the launcher (light on 1 to 2 GB boxes). Views are built in code, there are no XML layouts for screens |
| Native code | RPiPlay, libplist and fdk-aac through JNI (C/C++, CMake). Sources in `third_party/rpiplay/` and `third_party/libplist/` |
| Package | `com.mb.appletvlauncher` (code in `com.mb.tvlauncher`, AirPlay in `com.mb.airplay`) |
| Flavors | `modern`: minSdk 29, targetSdk 34 (Android 10+). `legacy`: minSdk 21, targetSdk 22 (Android 5 to 9). Same package, install only one |
| Second app | `airplay-app`: AirPlay only, `com.mb.airplayreceiver`, label "AirPlay TV", release asset `AirPlayTV.apk` |
| Small apps | `VolumeBar/` (`com.mb.volumebar`, notification volume control), `DeveloperMode-TV/` (`com.devmode.tv`, released on its own tag) |
| Servers | None. Updates come from GitHub Releases, wallpapers from `pictures/index.json` |
| Licence | Launcher code MIT. Builds that include the AirPlay receiver follow GPL-3.0 (RPiPlay) |

## Project layout

| Path | What is in it |
|---|---|
| `app/src/main/java/com/mb/tvlauncher/` | `MainActivity` (home, Control Center, Recents, Spotlight, top bar, update bell), `SettingsActivity` (all settings pages), `PowerService` (accessibility helper), `UpdateChecker`, `InstallResultReceiver`, `Profiles`, `ProfileUi`, `Avatars`, `BellView`, `Resolution`, `Tick`, `WallpaperView`, `WallpaperUpdater`, `StandBy`, `DisplayScale`, `LToast`, `StatusIcon` |
| `app/src/main/java/com/mb/airplay/` | AirPlay UI and logic (`AirPlayCore`, `AirPlayHost`, `DialServer`, `YouTubeBridge`, `VideoSession`, `AirPlayUpdater`), plus `TvDialog`, `LKeyboard`, `ReleaseNotes` shared by the whole app |
| `app/src/main/cpp/`, `third_party/rpiplay/`, `third_party/libplist/` | Native AirPlay code and its CMake file |
| `airplay-app/` | Manifest, `AirPlayApp`, `AirPlayService`, `BootReceiver`. Adds the `com.mb.airplay` folder as a source dir and reuses the same CMake file |
| `app/src/main/assets/wallpapers/`, `pictures/` | Built-in wallpapers (17) and the downloadable ones (`pictures/index.json`) |
| `VolumeBar/`, `DeveloperMode-TV/` | Two small separate apps |
| `tools/`, `docs/` | Set-up script; guides, audit and screenshots |
| [`CLAUDE.md`](../CLAUDE.md) | Notes and gotchas for contributors and AI coding tools |

## Repository map

```
.
├── app/                  Launcher (Gradle module, flavors modern and legacy)
├── airplay-app/          AirPlay TV, the AirPlay-only app (Gradle module)
├── VolumeBar/            Small separate app: volume in the notification area
├── DeveloperMode-TV/     Small separate app: turns on Developer options
├── third_party/          Native AirPlay sources: rpiplay (GPL-3.0), libplist (LGPL-2.1)
├── pictures/             Downloadable wallpapers + index.json (the launcher reads this path, do not rename)
├── tools/                Set-up script for a rooted box
├── docs/                 Guides, this file, CHANGELOG, NOTICE (licences), audit, screenshots
├── .github/              Issue forms, CONTRIBUTING, SECURITY, CODE_OF_CONDUCT (GitHub shows them as tabs)
└── README.md, LICENSE, CLAUDE.md
```

## Architecture

- **One look everywhere.** Pop-ups are `TvDialog` (glass card, `items()`, `checks()`, `withInput()` with `LKeyboard`, `withNotes()` for the What's new panel, `withContent(view)`, `withProgress()`, `button(label, primary, side)`). Messages are `LToast`, never `Toast`. Settings rows are `SettingsActivity.row(label, value, badge, onClick)`.
- **Focus lock.** `TvDialog.show()` sets `descendantFocusability = FOCUS_BLOCK_DESCENDANTS` on the owner activity's decor view (depth counted), so keys cannot reach the screen behind a pop-up. It is restored when the dialog is dismissed. A `Dialog` subclass that swallowed D-pad keys was tried and broke keyboard navigation.
- **Screen scaling.** `DisplayScale` derives sizes from the real screen height, so the layout is always 540 dp tall at 720p, 1080p and 4K.
- **Control Center.** Grid of tiles (`CcSpec`, `buildTile`, `renderGrid`, 6 columns, sizes round / pill / big). Layout in pref `cc_layout`, Edit Tiles mode, glass made from a box-blurred snapshot of the home screen because many boxes cannot blur behind windows.
- **Profiles.** `Profiles.kt` keeps the list, the active id and the onboarded flag in the prefs file `profiles`. Profile 0 uses the original `home` file, others use `home_p<id>`. `Profiles.wrap()` is a `ContextWrapper` applied in `MainActivity` and `SettingsActivity.attachBaseContext` (after `DisplayScale.wrap`) that redirects `getSharedPreferences("home")` to the active profile. Services and receivers still read profile 0. Switching calls `recreate()`. Avatars are drawn in code (`Avatars.kt`) or a user photo stored as `files/avatars/p<id>-<ts>.png`.
- **Google account link.** `AccountManager.newChooseAccountIntent` for `com.google` (Android's own picker, no permission needed) and `Settings.ACTION_ADD_ACCOUNT`. Only the account name is stored. The app never handles a password. The result returns through `onActivityResult` to `ProfileUi.onResult`.
- **Helper (`PowerService`).** Accessibility service used for Power Off, Sleep Timer, closing the "App isn't available" box, and pressing one button on Android's App info screen (`PowerService.start(job)`: force_stop, clear_cache, clear_data, disable, enable) or Install in the package installer (`PowerService.expectInstall()`, five minutes, `com.android.packageinstaller` and `com.google.android.packageinstaller`, never "Install anyway"). `PowerService.ensureOn()` runs from `MainActivity.onCreate` and re-enables the service after an update when `WRITE_SECURE_SETTINGS` is granted and the pref `helper_wanted` is set.
- **Sound.** `Tick` plays generated sounds. `Tick.applySystem()` writes `Settings.System sound_effects_enabled` (1 only for the "TV system sound" mode) and needs `Settings.System.canWrite` (`WRITE_SETTINGS`, `ACTION_MANAGE_WRITE_SETTINGS`). `appops set <package> WRITE_SETTINGS allow` grants it from a computer.
- **Resolution.** `Resolution.kt` lists `Display.supportedModes`, picks the biggest and sets the window's `preferredDisplayModeId` (per window only). Prefs `res_auto`, `res_mode`.
- **Animations and StandBy.** Prefs `anim_scene`, `anim_speed`, `anim_cc`, `anim_popup`, `standby_bg`. `LiveScene` draws at 96x54 and stretches. `StandBy.kt` has the view, the activity and a dream service.

## Data and preferences

| Prefs file | Content |
|---|---|
| `home` (and `home_p<id>`) | Layout, order, hidden apps, wallpaper, clock, Control Center, animations, sound mode `tick_mode`, `icon_gloss`, `top_hidden`, `cc_hidden`, `cc_custom`, update channel and pending update `pend_tag`, `pend_ver`, `pend_apk`, `pend_notes`, `pend_pre` |
| `profiles` | Profile list (JSON), active id, onboarded flag |
| `airplay` | AirPlay name, password, approval, on/off, picture mode, YouTube lookup |

Everything lives in the app's private storage. Nothing is uploaded.

## Network and privacy

The only web addresses in the code:

| Address | Used for |
|---|---|
| `https://api.github.com/repos/mbnetworku/Apple-TV-launcher/releases` (`/latest` and `?per_page=10`) | Update check. User agent `AppleTVHome-updater` or `AirPlayTV-updater`. No version, device or account is sent |
| GitHub release asset URLs | Downloading the new APK |
| `https://github.com/mbnetworku/<project>/releases/latest` (and `/download/<file>`) | "More apps": newest version of the other apps (read from the redirect) and their download |
| `https://raw.githubusercontent.com/mbnetworku/Apple-TV-launcher/main/pictures/` | "Get new wallpapers" |
| `https://www.youtube.com/results?search_query=` | `YouTubeBridge.findVideo`: when a phone sends only YouTube audio over AirPlay, the title and channel are searched so the TV can open the video. Off with *Settings → AirPlay → YouTube from iPhone* |
| `https://www.youtube.com/watch` and `/tv` | Intents that open a video in the TV's own YouTube app (no request from this app) |

No analytics, no crash reporting. AirPlay traffic stays on the local network.

## Permissions

Full lists: [`app/src/main/AndroidManifest.xml`](../app/src/main/AndroidManifest.xml) and [`airplay-app/src/main/AndroidManifest.xml`](../airplay-app/src/main/AndroidManifest.xml). Plain-language reasons are in the README.

| Group | Android permissions |
|---|---|
| Apps | `QUERY_ALL_PACKAGES` |
| Internet and AirPlay | `INTERNET`, `ACCESS_NETWORK_STATE`, `CHANGE_WIFI_MULTICAST_STATE` |
| Wi-Fi and location | `ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE`, `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION` |
| Bluetooth | `BLUETOOTH`, `BLUETOOTH_ADMIN`, `BLUETOOTH_CONNECT`, `BLUETOOTH_SCAN` (`neverForLocation`) |
| Over other apps | `SYSTEM_ALERT_WINDOW` |
| Alarms | `SCHEDULE_EXACT_ALARM` (to API 32), `USE_EXACT_ALARM` |
| Install / remove | `REQUEST_INSTALL_PACKAGES`, `REQUEST_DELETE_PACKAGES` |
| Recent apps and sizes | `PACKAGE_USAGE_STATS` (user grants in Usage access) |
| Memory and storage | `KILL_BACKGROUND_PROCESSES`, `READ_EXTERNAL_STORAGE` |
| Start-up | `RECEIVE_BOOT_COMPLETED`, `WAKE_LOCK` |
| System settings | `WRITE_SETTINGS` (sound effects), optional `WRITE_SECURE_SETTINGS` (helper stays on, grant with `pm grant`) |
| Helper | accessibility service `PowerService` (`canRetrieveWindowContent`, used only for a few seconds after `start(job)` or `expectInstall()`) |

The AirPlay TV app declares only: `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, `CHANGE_WIFI_MULTICAST_STATE`, `SYSTEM_ALERT_WINDOW`, `WAKE_LOCK`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `RECEIVE_BOOT_COMPLETED`, `POST_NOTIFICATIONS`, `REQUEST_INSTALL_PACKAGES`, `REQUEST_DELETE_PACKAGES`.

## AirPlay stack

- **Receiver:** RPiPlay C code through JNI, decoded with `MediaCodec`. `AirPlayHost` starts it with the launcher and opens the mirror screen when a phone connects. `raop.c` routes `/pair-setup`, `/pair-verify` and `/fp-setup` in the plain-HTTP path too.
- **Announcing:** `AirPlayCore` holds a multicast lock and a Wi-Fi lock, re-checks every 20 s and restarts when the network comes back (`onAvailable`). The advertised features come from `Prefs.video` (`0x5A7FFFE2` without video, `0x5A7FFFF7` with video; false is the default "YouTube mode").
- **YouTube cast:** `DialServer` (DIAL over SSDP on UDP 1900 plus a small HTTP server) makes the TV a cast target. It opens `com.google.android.youtube.tv` with `https://www.youtube.com/tv?<body>` and answers state `running` for an hour after a launch so the phone can control it. `YouTubeBridge` reads the title from AirPlay audio metadata or the phone's DACP `playstatusupdate`.
- **Limits:** YouTube's own AirPlay button sends only sound (video needs AirPlay 2). DRM video (Netflix, Apple TV+) is refused by any unofficial receiver.
- **Standalone app:** shares the `com.mb.airplay` sources. Changes there affect both apps, so build both. Keep `airplay-app` `versionCode` and `versionName` equal to the launcher's, because the app compares its version with the release tag. Do not run both on one TV: they announce the same name.

## Update system

- `UpdateChecker.check()` reads GitHub. **Production** uses `releases/latest` (pre-releases are ignored there). **Beta** reads the 10 newest releases and takes the highest version. A debuggable build starts on Beta, a release build on Production.
- Only assets whose name starts with `AppleTVHome` are accepted (a name containing `legacy` is for the legacy flavor). AirPlay TV's `AirPlayUpdater` takes `AirPlayTV*.apk`.
- A waiting update is stored in `pend_*` prefs. `MainActivity.refreshNotifications()` shows the `BellView` button (hidden when nothing is pending) and `SettingsActivity.row(..., badge = true)` draws the red dot.
- The pop-up (`UpdateChecker.showPrompt`) is a glass card with the app icon, "Version X is available" and the What's new panel from `ReleaseNotes.points` (bullets `- Title: text`, first six). Buttons: Update now, Later, Skip.
- `UpdateChecker.startInstall` downloads with a progress dialog and installs through a `PackageInstaller` session (result in `InstallResultReceiver`). It falls back to `DownloadManager`. It calls `PowerService.expectInstall()` so the helper can press Install.

## Build from source

Needs **JDK 17**, **Gradle 8.7**, Android SDK **platform 34** and **build-tools 34.0.0**, **NDK 26.1.10909125**, **CMake 3.22.1**.

```powershell
git clone https://github.com/mbnetworku/Apple-TV-launcher.git
cd Apple-TV-launcher
# create local.properties with:  sdk.dir=<path to your Android SDK>
gradle assembleModernRelease           # Android 10+    -> app/build/outputs/apk/modern/release/
gradle assembleLegacyRelease           # Android 5 to 9 -> app/build/outputs/apk/legacy/release/
gradle :airplay-app:assembleRelease    # AirPlay TV     -> airplay-app/build/outputs/apk/release/
```

Release builds are signed with the debug key so a new build installs over the old one and keeps your settings. Check that the build really ran (look at the APK times, or `aapt dump badging`) before you publish.

## Publishing a release

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts` **and the same two numbers in `airplay-app/build.gradle.kts`**. Build all three APKs and name them **`AppleTVHome.apk`** (modern), **`AppleTVHome-Legacy.apk`** (legacy) and **`AirPlayTV.apk`**.
2. Write the notes as `- Title: what changed` bullets (the update pop-up shows the first six).
3. **Beta first:** `gh release create vX.Y.Z AppleTVHome.apk AppleTVHome-Legacy.apk AirPlayTV.apk --prerelease --notes-file notes.md`. Only devices on the Beta channel see it.
4. Try it (Settings → Software update → Beta → Check now).
5. **Production:** `gh release edit vX.Y.Z --prerelease=false --latest`. The Downloader codes follow `releases/latest`.
6. Add an entry at the top of [`CHANGELOG.md`](CHANGELOG.md) and copy the newest entry into the "Changelog" section of [`USER-GUIDE.md`](USER-GUIDE.md). Keep `CLAUDE.md` current.

Downloader codes: `4762958` Modern, `1004013` Legacy, `9658857` AirPlay TV (aftv.news short links to `releases/latest/download/<file>`). `DeveloperMode-TV` is released on its own tag `devmode-v2.0` with `--latest=false`.

## Testing on a TV

- Connect with `adb connect <TV_IP>:5555` and accept the question on the TV. Use `<TV_IP>` in anything you commit. Never publish real addresses, Wi-Fi names, MAC addresses or e-mail addresses.
- Some operator boxes run a watchdog (for example `com.irdeto.appwatch`) that **deletes apps installed with `adb install`**. Install through a file manager on those boxes (`adb push` the APK to the Download folder, open it in the file manager).
- A downgrade is refused (`INSTALL_FAILED_VERSION_DOWNGRADE`) unless the installed app is debuggable.
- An app update switches the accessibility helper off. Switch it on again or grant `WRITE_SECURE_SETTINGS`.
- A Play Protect question during an install is the user's to answer.
- `adb shell input keyevent` sequences are fragile (lists scroll differently per TV). Take a screenshot after each step (`adb shell screencap -p`).

## Performance and 4K

Measured on a low-end box (Android 12, 2 GB RAM, 32-bit ARM, Mali GPU), where the GPU, not the CPU, is the limit:

- The slow wallpaper zoom runs in small steps (4 per second idle, 20 per second for 5 minutes after a key press so the GPU clock stays up).
- No separate full-screen dimming layer (the wallpaper dims itself). Each tile keeps one permanent GPU layer.
- Result: **median frame 26 ms to 15 ms** browsing, **9 to 11 ms (about 60 fps)** between rows since 1.4.3.
- **720p, 1080p, 4K:** sizes derive from the real screen height, so the same layout is used at every resolution.

## Gotchas

- Any parent of a tile that has padding needs `clipToPadding = false` and `clipChildren = false`, or the enlarged selected tile gets flat corners (also used for the button corners in pop-ups).
- Do not use `bringToFront()` on a tile inside its row while dragging. It re-orders the row. Raise it with `translationZ` instead.
- With target SDK 29+ the app cannot switch Wi-Fi or join networks, and with 33+ not switch Bluetooth, by itself. `SettingsActivity.wifiLocked` and `btSwitchLocked` hand over to the system screens.
- Receivers are registered with `RECEIVER_EXPORTED` on API 33+. The Sleep Timer uses `setAlarmClock` with an inexact fallback.
- `strings.xml`: escape apostrophes (`\'`) or the resource merge fails.
- Kotlin: a trailing lambda must be the last parameter (`row(..., badge, onClick)`).

## Contributing

See [`CONTRIBUTING.md`](../.github/CONTRIBUTING.md). Pull requests are welcome. Read [`CLAUDE.md`](../CLAUDE.md) first (never commit personal data, test installs through a file manager on boxes with an operator watchdog), [CODE_OF_CONDUCT.md](../.github/CODE_OF_CONDUCT.md) and [SECURITY.md](../.github/SECURITY.md). Bugs and ideas go in [GitHub Issues](https://github.com/mbnetworku/Apple-TV-launcher/issues/new/choose).
