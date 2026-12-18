# Apple TV Home: notes for Claude and other contributors

Android TV launcher in Kotlin (minSdk 21 since the built-in AirPlay receiver in version 1.3.0, which brings native code and AndroidX Media3; before that no AndroidX, minSdk 17; legacy targets SDK 22 for older Wi-Fi firmware, modern targets SDK 26 to avoid Android 12 older-target warnings). Package `com.mb.appletvlauncher`, code in `com.mb.tvlauncher`. This repo also holds `VolumeBar/`, a tiny separate app that puts a volume control in the notification area.

Target device the project was built and tested on: an Android 5.1.1 TV box (Amlogic, model KII PRO, 1.8 GB RAM, 32-bit ARM, rooted, controlled with a USB mouse, no remote). Everything below assumes a box like that.

## Files
- `app/src/main/java/com/mb/tvlauncher/MainActivity.kt`: home screen. Large clock and date top left (12/24-hour switch in Settings, key `clock24` in prefs `home`), top bar (volume, Bluetooth, LAN, Wi-Fi name, clock that opens Date and time settings, gear), dock row and grid of app tiles, "All apps" mode on Down, saved order and hidden apps in SharedPreferences `home`.
- `SettingsActivity.kt`: Apple TV-style settings (Wi-Fi, Bluetooth, Speed boost, status bar, clock 12/24, shortcuts to system screens). Accepts an intent extra `page` = `wifi` or `bt` to open that page directly.
- `WallpaperView.kt`: cross-fades the images in `assets/wallpapers` every 40 s; falls back to `SceneView.kt` (drawn mountains) when the folder has no images.
- `RoundFrame.kt`: clips a tile to rounded corners. `StatusIcon.kt`: drawn Wi-Fi, LAN, Bluetooth, gear and volume icons.
- `VolumeBar/`: separate app `com.mb.volumebar`. A foreground service shows an ongoing notification with a level bar, a minus and a plus button. No overlay, nothing drawn on the screen. Starts at boot (`BootReceiver`) and from its own launcher tile.

## What the launcher does (UI behaviour)
- Big clock and date on the left; the clock fades out in "All apps" mode so it never covers tiles.
- Top bar: volume button (click opens a bar; click or drag the bar, mouse wheel, or Left/Right keys change it, OK closes), Bluetooth, LAN or Wi-Fi name (opens the network page), the time (opens Date and time settings), and the gear (opens Settings).
- Moving apps: press and hold an app with the mouse, drag it, release on another tile to put it there (release after the last tile = move to the end). Release without moving = Move / Hide / Uninstall menu. Remote: long-press OK starts an arrow-key move, OK places it, the Menu key opens the menu.
- Wallpapers: `assets/wallpapers/*.jpg`, 1920x1080, rotate every 40 s.

## Install everything on a box from scratch (works with Claude Code)
Needs: JDK 17, Android SDK platform 34 + build-tools 34.0.0, platform-tools (`adb`), Gradle 8.7, and the TV on the same network with network ADB on (port 5555). Do not put the TV's IP address in the repo; use `<TV_IP>` below.
1. Connect: `adb connect <TV_IP>:5555`, accept the prompt on the TV. Check `adb shell getprop ro.build.version.release` and `ro.product.cpu.abilist`.
2. Back up first: `adb shell pm list packages -f` and `adb shell su -c 'pm list packages -d'` into a folder outside the repo, plus a script that re-enables whatever gets disabled.
3. Build: `gradle assembleModernDebug` in this folder and `gradle assembleDebug` in `VolumeBar/`. Launcher output: `app/build/outputs/apk/modern/debug/app-modern-debug.apk`. Confirm `local.properties` has a valid `sdk.dir` for your Android SDK.
4. Install: `adb install -r app/build/outputs/apk/modern/debug/app-modern-debug.apk` and `adb install -r VolumeBar/app/build/outputs/apk/debug/app-debug.apk`. Raise `versionCode` and `versionName` before a release. An APK built with a newer minSdk fails with `INSTALL_FAILED_OLDER_SDK`.
5. Make it the default Home. Android 5 has no `cmd package set-home-activity`. Disable the other launchers with root, one at a time, and check after each: `adb shell "su -c 'pm disable <stock.launcher.package>'"`, then press Home and check `dumpsys window | grep mCurrentFocus` shows `com.mb.appletvlauncher`. On the KII PRO the stock ones were `com.vs.vslauncher` (the real Home) and `com.android.launcher`. Plain `adb shell pm disable-user` is refused on this firmware (SecurityException); `su -c 'pm disable ...'` works. Never disable the stock launcher before this launcher is installed.
6. Hide the system status bar everywhere (optional): `adb shell settings put global policy_control immersive.status=*`. Undo: `settings put global policy_control null`.
7. Volume Bar: start it once with `adb shell am start -n com.mb.volumebar/.LaunchActivity`. It needs no extra permission (targetSdk 22).
8. Revert to the stock Home: `su -c 'pm enable <stock launcher>'` for each disabled one, then `su -c 'pm disable com.mb.appletvlauncher'`. To go forward again, enable this launcher and disable the others.

## Debloat done on the reference box (all reversible)
- Uninstalled: Telegram, ExpressVPN, Speed VPN, VPN Unlimited, Psiphon, Aptoide, Opera, UC Browser, Netflix.
- Disabled with root (`pm disable`): demo wallpapers and screensaver (`com.android.phasebeam`, `com.android.wallpaper.holospiral`, `com.android.musicvis`, `com.android.dreams.phototable`, `com.android.wallpaper.livepicker`), `com.android.soundrecorder`, `com.android.exchange`, `com.google.android.feedback`, two factory-test apps (`com.videostrong.*`), the stock video player `com.droidlogic.videoplayer`, and the stock launchers above.
- Never disable: Amlogic TV and remote services (`com.droidlogic.*` core), Play Store and Play Services, `com.android.settings`, `com.android.systemui`, the keyboard, anything named factory or fac menu should not even be opened.

## Rules and gotchas
- Never commit personal data: no Wi-Fi names, IP addresses, MAC addresses, e-mail addresses or local file paths (`local.properties` is ignored).
- Any parent of a tile that has padding needs `clipToPadding = false` and `clipChildren = false`, or the enlarged selected tile gets flat corners.
- Use the `legacy` flavor (target SDK 22) on Android 8 TV firmware with target-dependent empty Wi-Fi scan lists. Use `modern` (target SDK 26) on Android 12 and later to remove the old-target warning. Both flavors support minSdk 17 and share a package ID; install one flavor at a time.
- Do not use `bringToFront()` on a tile inside its row while dragging: it re-orders the row and the tile jumps away from the pointer. Raise it with `translationZ` (tile and its row) instead.
- Android 5 has no `cmd`, and `settings list` is missing. `adb shell input tap x y` hits the exact pixel (screen is 1920x1080, density 240), but it cannot do hold-then-drag, so a real mouse drag cannot be tested over ADB.
- `adb shell input keyevent KEYCODE_VOLUME_*` does not change the volume on this box; change it with the launcher's volume button, the Volume Bar notification, or `AudioManager`.
- Some prefs live on the device only: `hide_bar` (hides the whole top bar; it was `true` once and made the bar look missing), `clock24`, `order`, `hidden`. Read them with `adb shell run-as com.mb.appletvlauncher cat shared_prefs/home.xml` (debug build).
- The "Speed boost" animation setting needs `adb shell pm grant com.mb.appletvlauncher android.permission.WRITE_SECURE_SETTINGS`.
- Be careful with scripted key presses in Settings: a stray OK can toggle Wi-Fi or Bluetooth or open a system screen. Take a screenshot (`adb shell screencap -p`) after each step.
- Never disable the only Home app on a device without first checking that this launcher is installed and set as default.
- Push to GitHub only when the owner asks.

## Build
`gradle assembleDebug` with JDK 17, Gradle 8.7, Android SDK platform 34 and build-tools 34.0.0. APK output: `app/build/outputs/apk/debug/app-debug.apk`. Published APKs: `releases/AppleTVLauncher-<version>.apk`, and every GitHub release since 1.2.5 also carries `AppleTVHome.apk` so `releases/latest/download/AppleTVHome.apk` always gives the newest version (Android 5.0+). `releases/AppleTVHome-1.0.apk` is the old 1.0 that needs Android 8.0.

## README and releases
- The README offers only the latest download (`releases/latest/download/AppleTVHome.apk`); do not add per-version download links.
- On every release add an entry at the top of the README "Release history": version, date, what is new, and each bug as issue and fix. Move the "latest" mark to it and keep the last entry open (`<details open>`).
- Downloader codes: `4762958` = latest Modern APK (aftv.news/4762958 -> `releases/latest/download/AppleTVHome.apk`), `1004013` = latest Legacy APK (aftv.news/1004013 -> `.../AppleTVHome-Legacy.apk`); both are in the README "Get it in 3 steps" section; `5197647` (aftv.news/5197647) opens the GitHub page `blob/main/DeveloperMode-TV`, not the APK (make a new code for `releases/download/devmode-v2.0/DeveloperMode-TV.apk` if a direct download is wanted).

## Version history
- 1.0.1: base launcher, minSdk 21.
- 1.0.2: large clock and date, 12/24-hour setting, clock opens Date and time settings, new wallpapers.
- 1.0.3: volume button and slider in the top bar; large clock hidden in All apps.
- 1.0.4: hold and drag apps with the mouse; new wallpaper.
- 1.0.5 / 1.0.6: volume button removed, then put back next to Bluetooth.
- VolumeBar 1.0 / 1.1: notification-only volume control; 1.1 has the blue speaker icon.
- 1.0.7 to 1.1.8: Input button in the top bar and the remote's Source key open the TV's own input menu (`com.toptech.tv.action.INPUT_ACTIVITY`); the launcher listens for the TV menu's Source-key broadcast (`SourceKeyReceiver`) because the TV menu only reacts when the stock launcher is Home. Settings: Storage page with real numbers, Icon size, Favorite apps, Start-up input (`BootReceiver`). All system apps with a screen show in the grid. Release build (not debuggable) for smoother frames. In-launcher player (`InputActivity`) and pop-up list (`InputPickerActivity`) remain as a fallback for TVs without the vendor menu.
- 1.1.9: the Input button is shown only on a TV that has inputs; Settings rows are smaller (shorter, smaller text).
- 1.2.0 to 1.2.2: Storage page refreshes itself live; Network page (LAN or Wi-Fi, IPv4 address, gateway, subnet mask, DNS); soft tick sound on arrows and OK with an on/off switch (Settings > Sound effects, `Tick.kt`, sounds generated in code); fixes: animation interpolator crash on API 21, "Connected to 0x" Wi-Fi text, heavy file scan on the Storage page, setup screens in the app grid.
- 1.2.3 to 1.2.4: extra system apps no longer repeat a name already in the grid or show raw package names; Settings > Clock time zone shows another time zone in the launcher (display only, the device setting is untouched) for boxes whose own time zone is unset.
- 1.2.69 to 1.3.7: Power tile and Sleep Timer through the accessibility service `PowerService`; System Display and Apps rows open directly; Top Shelf shows bare glyphs, a YouTube lockup, an App Store icon and a tvOS Settings gear; row scroll follows focus; hold OK on an app opens Move, Hide, Uninstall; Control Center with Ethernet tile, clock, no borders, sharper text; Software update (`UpdateChecker`) with a pop-up; built-in AirPlay receiver (`com.mb.airplay`, `AirPlayHost`) with a pop-up approval over any app; frames received before the decoder is ready are kept (fixes the black mirror picture); minSdk 21.
- 1.3.8 to 1.3.17: Software update and wallpaper download (`UpdateChecker`, `WallpaperUpdater`), customizable Control Center (`cc_hidden`), installer Open button (LAUNCHER intent filter), `DisplayScale` (layout from real screen height, 540 dp tall), closes the Android "App isn’t available" box through `PowerService`, Spotlight search (`showSpotlight`), tvOS white selected Settings rows, Control Center settings page with switches and a live preview (`CcPreview`, `SwitchPill`).
- 1.4.0: `modern` flavor is minSdk 29 / targetSdk 34 (Android 10+); `legacy` stays minSdk 21 / targetSdk 22 (Android 5-9). With target 29+ the app cannot switch Wi-Fi, join networks (and with target 33+ switch Bluetooth) itself: `SettingsActivity.wifiLocked` / `btSwitchLocked` hand over to the system screens. Sleep Timer uses `setAlarmClock` (needs SCHEDULE_EXACT_ALARM, USE_EXACT_ALARM declared) with an inexact fallback. Receivers registered with RECEIVER_EXPORTED on API 33+. Smoothness: wallpaper zoom stepped 4x per second (`WallpaperView.zoomStep`), one shade layer (`MainActivity.shade`). Release assets: `AppleTVHome.apk` (modern) and `AppleTVHome-Legacy.apk` (legacy); `UpdateChecker` picks by the word "legacy". Accessibility service is switched off by an app update: turn it on again (`settings put secure enabled_accessibility_services com.mb.appletvlauncher/com.mb.tvlauncher.PowerService`).
- 1.4.1: new icon (TV with a house, `ic_launcher_*.xml` vectors) and PNG TV banner `drawable-xhdpi/banner.png`; `DeveloperMode-TV/` (separate app, package `com.devmode.tv`) is released on its own tag `devmode-v2.0` with `--latest=false` so the launcher release stays "latest"; `UpdateChecker` only accepts assets starting with `AppleTVHome`.
- 1.4.5: Settings rows are one compact line (`SettingsActivity.row()` splits "Name: value" and moves long text to the left panel). All pop-ups use `com.mb.airplay.TvDialog` (glass panel, `items()`, `checks()`, `withInput()` with the launcher keyboard `LKeyboard`; size from pref `dialog_size`), messages use `LToast` (never `Toast`). Recent apps (`MainActivity.showRecents`, needs PACKAGE_USAGE_STATS granted by the user), Top bar page (`top_hidden`), custom Control Center shortcuts (`cc_custom`), About page, Android 10+ Wi-Fi page (`showWifiModern`, network suggestions), sound mode pref `tick_mode`, Storage > Apps list with per-app actions (`showAppSizes`, `manageApp`), update channels (`UpdateChecker.channel`: Production = GitHub `releases/latest`, Beta = newest of `releases` incl. pre-releases; test builds default to Beta). Release flow: publish a GitHub pre-release for beta, then `gh release edit vX.Y.Z --prerelease=false --latest` for production. Test installs on the Android 12 box go through the file manager only (never `adb install`).
- 1.4.7: `PowerService` can read Android's App info screen for a few seconds after `PowerService.start(job)` (force_stop, clear_cache, clear_data, disable, enable) and presses the matching button (`canRetrieveWindowContent=true`; the service description says so). `SettingsActivity.manageApp` is the app menu. Updates install in the launcher (`UpdateChecker.startInstall`: download with a `TvDialog` progress bar, then `PackageInstaller` session, result in `InstallResultReceiver`; falls back to the old DownloadManager install).
- 1.2.5: merges the Wallpaper settings (off, one picture or rotate, interval, motion) with 1.2.4; the Wallpaper row sits after Clock time zone in Settings.

## Wallpapers (1.3.9+)
- 17 pictures ship in `app/src/main/assets/wallpapers`. The same extra 12 live in `pictures/` with `pictures/index.json`; `WallpaperUpdater` downloads listed files that the TV lacks into the app folder `files/wallpapers`, and `WallpaperView` reads both places.

## Built-in AirPlay receiver (1.3.0+)
- Code in `com.mb.airplay` (kept in that package because the native JNI names depend on it), native part in `app/src/main/cpp`, sources of RPiPlay in `rpiplay/` and `libplist/` at the repo root. The same code also builds a separate AirPlay-only app: module `airplay-app` (applicationId `com.mb.airplayreceiver`, label "AirPlay TV", release asset `AirPlayTV.apk`). It adds the AirPlay folder as a source dir and uses the same CMake file; it only has its own manifest, `AirPlayApp` (starts the receiver), `AirPlayService` (foreground service) and `BootReceiver`, plus copies of `DisplayScale` and `LToast`. `gradle :airplay-app:assembleRelease`. Changes to `com.mb.airplay` affect both apps, so build both. Do not install both on one TV (the hardware address differs per app, but two receivers on one TV is confusing).
- `AirPlayHost` starts the receiver with the launcher and opens the mirror screen when a phone connects. Licence: RPiPlay is GPL-3.0, so releases of this app follow GPL-3.0.
