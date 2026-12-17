# Apple TV Home

> **Guides:** [SETUP-ANDROID-12-TV-BOX.md](SETUP-ANDROID-12-TV-BOX.md) is the step-by-step setup for an Android 12 box (no root). [SETUP-NEW-BOX.md](SETUP-NEW-BOX.md) sets up a rooted older box with one command. [CLAUDE.md](CLAUDE.md) holds the project notes for Claude Code and other contributors. [VolumeBar/](VolumeBar) is the separate volume app for the notification area. [PURPOSE.md](PURPOSE.md) explains why this launcher exists and its benefits. See also the [license (MIT)](LICENSE), the [code of conduct](CODE_OF_CONDUCT.md) and the [security policy](SECURITY.md).

An Apple TV–style home screen for Android TV / Google TV, written in Kotlin with no extra libraries.
Built for old, low-memory TV boxes (tested on Android 5.1.1, 8.0 and 9, 1.5 to 1.9 GB RAM), so it stays light.

## Download

**Latest version: 1.2.68.** Download the APK that matches your TV:

- [Modern APK — Android 4.2+, target API 26](https://raw.githubusercontent.com/mbnetworku/Apple-TV-launcher/main/releases/Apple-TV-Home-1.2.68-Modern.apk)
- [Legacy APK — Android 4.2+, target API 22](https://raw.githubusercontent.com/mbnetworku/Apple-TV-launcher/main/releases/Apple-TV-Home-1.2.68-Legacy.apk)

Both are direct APK downloads. The Legacy build is intended for older TV firmware that needs the legacy Wi-Fi scan behavior. These are main-branch builds; tagged **[GitHub Releases](https://github.com/mbnetworku/Apple-TV-launcher/releases)** are listed below as well.

### APK downloads by version

Every APK in the repository's `releases/` folder and every APK attached to a published GitHub release is linked here.

| Version | APK downloads |
|---|---|
| **1.2.68 — latest** | [Modern](https://raw.githubusercontent.com/mbnetworku/Apple-TV-launcher/main/releases/Apple-TV-Home-1.2.68-Modern.apk) · [Legacy](https://raw.githubusercontent.com/mbnetworku/Apple-TV-launcher/main/releases/Apple-TV-Home-1.2.68-Legacy.apk) |
| 1.2.67 | [Modern](https://raw.githubusercontent.com/mbnetworku/Apple-TV-launcher/main/releases/Apple-TV-Home-1.2.67-Modern.apk) · [Legacy](https://raw.githubusercontent.com/mbnetworku/Apple-TV-launcher/main/releases/Apple-TV-Home-1.2.67-Legacy.apk) |
| 1.2.66 | [Modern](https://raw.githubusercontent.com/mbnetworku/Apple-TV-launcher/main/releases/Apple-TV-Home-1.2.66-Modern.apk) · [Legacy](https://raw.githubusercontent.com/mbnetworku/Apple-TV-launcher/main/releases/Apple-TV-Home-1.2.66-Legacy.apk) |
| 1.2.65 | [Modern](https://raw.githubusercontent.com/mbnetworku/Apple-TV-launcher/main/releases/Apple-TV-Home-1.2.65-Modern.apk) · [Legacy](https://raw.githubusercontent.com/mbnetworku/Apple-TV-launcher/main/releases/Apple-TV-Home-1.2.65-Legacy.apk) |
| 1.2.64 | [Modern](https://raw.githubusercontent.com/mbnetworku/Apple-TV-launcher/main/releases/Apple-TV-Home-1.2.64-Modern.apk) · [Legacy](https://raw.githubusercontent.com/mbnetworku/Apple-TV-launcher/main/releases/Apple-TV-Home-1.2.64-Legacy.apk) |
| 1.2.63 | [Modern](https://raw.githubusercontent.com/mbnetworku/Apple-TV-launcher/main/releases/Apple-TV-Home-1.2.63-Modern.apk) · [Legacy](https://raw.githubusercontent.com/mbnetworku/Apple-TV-launcher/main/releases/Apple-TV-Home-1.2.63-Legacy.apk) |
| 1.2.62 | [Modern](https://raw.githubusercontent.com/mbnetworku/Apple-TV-launcher/main/releases/Apple-TV-Home-1.2.62-Modern.apk) · [Legacy](https://raw.githubusercontent.com/mbnetworku/Apple-TV-launcher/main/releases/Apple-TV-Home-1.2.62-Legacy.apk) |
| 1.2.61 | [Modern](https://raw.githubusercontent.com/mbnetworku/Apple-TV-launcher/main/releases/Apple-TV-Home-1.2.61-Modern.apk) · [Legacy](https://raw.githubusercontent.com/mbnetworku/Apple-TV-launcher/main/releases/Apple-TV-Home-1.2.61-Legacy.apk) |
| 1.2.60 | [Modern](https://raw.githubusercontent.com/mbnetworku/Apple-TV-launcher/main/releases/Apple-TV-Home-1.2.60-Modern.apk) · [Legacy](https://raw.githubusercontent.com/mbnetworku/Apple-TV-launcher/main/releases/Apple-TV-Home-1.2.60-Legacy.apk) |
| 1.2.59 | [Modern](https://raw.githubusercontent.com/mbnetworku/Apple-TV-launcher/main/releases/Apple-TV-Home-1.2.59-Modern.apk) · [Legacy](https://raw.githubusercontent.com/mbnetworku/Apple-TV-launcher/main/releases/Apple-TV-Home-1.2.59-Legacy.apk) |
| 1.2.18 | [AppleTVLauncher-1.2.18.apk](https://raw.githubusercontent.com/mbnetworku/Apple-TV-launcher/main/releases/AppleTVLauncher-1.2.18.apk) |
| 1.2.6 | [AppleTVLauncher-1.2.6.apk](https://raw.githubusercontent.com/mbnetworku/Apple-TV-launcher/main/releases/AppleTVLauncher-1.2.6.apk) |
| 1.2.5 | [AppleTVLauncher-1.2.5.apk](https://github.com/mbnetworku/Apple-TV-launcher/releases/download/v1.2.5/AppleTVLauncher-1.2.5.apk) · [AppleTVHome.apk](https://github.com/mbnetworku/Apple-TV-launcher/releases/download/v1.2.5/AppleTVHome.apk) |
| 1.2.4 | [AppleTVLauncher-1.2.4.apk](https://github.com/mbnetworku/Apple-TV-launcher/releases/download/v1.2.4/AppleTVLauncher-1.2.4.apk) |
| 1.2.2 | [AppleTVLauncher-1.2.2.apk](https://github.com/mbnetworku/Apple-TV-launcher/releases/download/v1.2.2/AppleTVLauncher-1.2.2.apk) |
| 1.1.9 | [AppleTVLauncher-1.1.9.apk](https://github.com/mbnetworku/Apple-TV-launcher/releases/download/v1.1.9/AppleTVLauncher-1.1.9.apk) |
| 1.1.8 | [AppleTVLauncher-1.1.8.apk](https://github.com/mbnetworku/Apple-TV-launcher/releases/download/v1.1.8/AppleTVLauncher-1.1.8.apk) |
| 1.1 | [AppleTVLauncher-1.1.apk](https://github.com/mbnetworku/Apple-TV-launcher/releases/download/v1.1/AppleTVLauncher-1.1.apk) |
| 1.0.1 | [AppleTVLauncher-1.0.1.apk](https://github.com/mbnetworku/Apple-TV-launcher/releases/download/v1.0.1/AppleTVLauncher-1.0.1.apk) |
| 1.0 | [AppleTVHome.apk](https://github.com/mbnetworku/Apple-TV-launcher/releases/download/v1.0/AppleTVHome.apk) · [AppleTVHome-1.0.apk](https://raw.githubusercontent.com/mbnetworku/Apple-TV-launcher/main/releases/AppleTVHome-1.0.apk) |

The APKs are signed with the project's test key (not a Play Store key). Android asks you to allow "unknown sources" once. An app installed with one signing key can't be updated by an APK signed with another: uninstall first if the TV refuses an update.

## What is new in 1.3 (source builds)

The newest build is always at [releases/latest/download/AppleTVHome.apk](https://github.com/mbnetworku/Apple-TV-launcher/releases/latest/download/AppleTVHome.apk); you can also build it yourself (see Build).

- **AirPlay is built in.** iPhones and Macs see the TV as "AirPlay TV" with no extra app. The receiver keeps running while the launcher runs, shows the "Allow this device?" question over any app (needs the "display over other apps" permission) and opens the mirror screen by itself. Settings has an AirPlay row for the name, password and approval.
- **Software update** page in Settings and an update pop-up (Update now, Later, Skip this version).
- **Power Off and Sleep Timer** work through a small accessibility service ("Apple TV Home Sleep") that you switch on once.
- A redrawn Control Center (Ethernet tile, clock, no borders), App Store and YouTube lockup icons, a tvOS Settings gear, tighter app grid with names under the selected tile, hold OK on an app for Move, Hide or Uninstall.
- **17 wallpapers** (12 new nature photos), a horizontal Control Center icon, a tvOS Settings gear for the launcher Settings tile (the Android Settings tile keeps its own icon).
- **Get new wallpapers:** Settings > Home screen > Wallpaper > "Get new wallpapers" downloads any picture listed in [pictures/index.json](pictures/index.json) that the TV does not have yet. To add wallpapers, put the image in the [pictures](pictures) folder, add its file name to `index.json`, and push.
- **1.3.17:** Settings > Control Center is redesigned: an on/off switch for every tile and button, with a live miniature of the panel that updates as you toggle.
- **1.3.15:** Spotlight search. The magnifier in the Control Center opens a search screen that filters your apps as you type, with rounded app icons.
- **1.3.14:** tvOS-style Settings rows: the selected row is a bright white card with a shadow, bigger bold titles and a soft fade at the bottom of the list.
- **1.3.13:** the layout scales from the real screen size, so the launcher looks the same on 720p, 1080p and 4K TVs.
- **1.3.12:** the installer’s **Open** button now starts the launcher (it was missing a normal app entry).
- **1.3.11:** the "App isn’t available" box that Android shows for apps that were switched off on purpose is closed by the Sleep accessibility service.
- Needs Android 5.0 or newer (it was 4.2) because of the AirPlay receiver.

### Licence note
The AirPlay part is built on [RPiPlay](rpiplay/LICENSE) (GPL-3.0), libplist (LGPL-2.1) and fdk-aac, so **a build that contains it is distributed under GPL-3.0**. See [NOTICE.md](NOTICE.md).

## Set up a new TV box with one command

On a PC with adb, JDK 17, the Android SDK (platform 34, build-tools 34.0.0) and Gradle 8.7, with network ADB turned on in the box's Developer options:

```powershell
git clone --branch main --single-branch https://github.com/mbnetworku/Apple-TV-launcher.git
cd Apple-TV-launcher
powershell -ExecutionPolicy Bypass -File tools\Setup-New-Box.ps1 -TvIp <TV_IP> -Debloat -HideStatusBar
```

It checks out the launcher branch (currently version 1.2.68), connects to the box, backs up the package lists, builds and installs the launcher and Volume Bar, makes the launcher the only Home app (root needed), and writes an undo script. Run it with `-SkipBuild` to use prebuilt APKs from `dist\`. With Claude Code, say: "Set up my new TV box at <TV_IP> using SETUP-NEW-BOX.md".

Full step-by-step commands, the debloat list, undo and troubleshooting: [SETUP-NEW-BOX.md](SETUP-NEW-BOX.md).

## What it does

- Frosted dock with a row of rounded app tiles. The selected tile pops up with a small bounce and a white outline.
- Press Down for the "All apps" view: the first row rises, the other rows come up, the background dims and the app name appears under the selected tile. How far it rises depends on how many apps you have.
- Rotating wallpapers with a slow zoom and cross-fade (`app/src/main/assets/wallpapers`). With no images the launcher draws its own mountain scene.
- Settings → Wallpaper: preview and choose any of five supplied photos, turn the wallpaper off, or rotate them automatically; set the interval and slow zoom.
- Compact top bar: Bluetooth (when on), LAN (when connected), Wi-Fi network name, Input (when available), a clock that opens Date and time settings, then separate Control Center and Settings buttons in that order.
- Press and hold an app with the mouse and drag it to a new place; release without moving (or long-press OK, or press Menu) for Move, Hide, Uninstall (or App info for built-in system apps). A "Hidden apps" tile brings hidden apps back.
- Apple TV–style Settings: Wi-Fi (scan, connect with password), Bluetooth (on/off, scan, pair, forget), Speed boost (free memory, animation speed) and shortcuts to the system Sound, Display, Apps, Date, Language, Accessibility and About screens.
- **Storage** page with accurate sizes that refresh by themselves (free space, room to install apps, your files, apps and data, system, whole chip).
- **Network** page: LAN or Wi-Fi, IPv4 address, gateway, subnet mask and DNS, updated live.
- **Input** button in the top bar and the remote's Source key open the TV's own input menu (HDMI, AV, VGA, antenna). The button is hidden on devices that have no TV inputs. **Start-up input** can open one input automatically when the TV starts.
- **Icon size**, **Favorite apps**, **Clock time zone** (for devices whose own time zone is unset) and a soft **tick sound** (on or off) on arrows and OK.
- **Appearance**: choose Light or Dark in Settings. The Dark palette applies across launcher settings, gently darkens home icons and background, and is shared with the AirPlay Receiver screen.
- Pre-installed system apps that have a screen are shown too; hide any you don't want.
- On HP4105 only, selecting Wi-Fi while the radio is on but disconnected opens Android's network chooser so nearby networks can be selected. Other TV models keep the launcher Wi-Fi panel.
- Control Center opens from its top-bar button or the remote's Settings/Menu key. Its optional AirPlay shortcut appears when AirPlay Receiver is installed and opens the receiver's Settings entry; AirPlay has no separate top-bar shortcut.

## Screenshots

Captured on the HP4105 Android TV with Apple TV Home 1.2.68. The screenshots show the home screen, app grid, Control Center, settings, wallpaper picker and AirPlay settings shortcut.

| Home | All apps |
|---|---|
| ![Launcher home screen](docs/screenshots/home.png) | ![All apps screen](docs/screenshots/all-apps.png) |

| Control Center | Home screen settings |
|---|---|
| ![Control Center with AirPlay shortcut](docs/screenshots/control-center.png) | ![Home screen settings](docs/screenshots/settings-home.png) |

| Wallpaper picker | AirPlay settings shortcut |
|---|---|
| ![Wallpaper picker with automatic slideshow and five previews](docs/screenshots/wallpaper-picker.png) | ![AirPlay Receiver settings entry](docs/screenshots/airplay-settings.png) |

## Install, method 1: with USB debugging (adb)

1. On the TV open Settings → Device Preferences → About and click **Build** 7 times. This unlocks Developer options.
2. Go back to Developer options and turn on **USB debugging** (some TVs call it ADB debugging or Network debugging). If the TV has no network option, reboot it once after switching it on.
3. On your PC install the Android platform-tools (<https://developer.android.com/tools/releases/platform-tools>).
4. Find the TV's IP address (Settings → Network) and connect: `adb connect <tv-ip>:5555`. Accept the "Allow USB debugging?" prompt on the TV (tick **Always allow**).
5. Install the APK you downloaded: `adb install -r Apple-TV-Home-1.2.68-Modern.apk` (or use the Legacy filename).
6. Make it the Home app: `adb shell cmd package set-home-activity com.mb.appletvlauncher/com.mb.tvlauncher.MainActivity`
7. Optional, to let the Speed boost page change animation speed: `adb shell pm grant com.mb.appletvlauncher android.permission.WRITE_SECURE_SETTINGS`

## Install, method 2: without USB debugging

Pick whichever is easiest for you.

**A. USB stick + a file manager**
1. Copy the Modern or Legacy 1.2.68 APK you downloaded to a USB stick and plug it into the TV.
2. Install a file manager on the TV from the Play Store (for example X-plore or File Commander).
3. Open the stick in the file manager and select the APK.
4. If Android asks, allow the file manager to **Install unknown apps** (Settings → Security & restrictions → Unknown sources), then press Install.

**B. The Downloader app**
1. Install **Downloader** (by AFTVnews) from the Play Store.
2. Open it and enter the direct download URL for the build you want:
   - Modern: `https://raw.githubusercontent.com/mbnetworku/Apple-TV-launcher/main/releases/Apple-TV-Home-1.2.68-Modern.apk`
   - Legacy: `https://raw.githubusercontent.com/mbnetworku/Apple-TV-launcher/main/releases/Apple-TV-Home-1.2.68-Legacy.apk`
3. Let it download, press Install, and allow unknown apps for Downloader if asked.

**C. From your phone**
Send the APK to the TV with an app such as "Send files to TV", then open it on the TV and install it.

**Making it the default Home app without adb**
Open the app once ("Apple TV Home" appears in your apps list), then press the Home button. If the TV asks which Home app to use, choose **Apple TV Home** and **Always**. Some TVs ignore this and keep opening their own launcher. In that case use method 1 for step 6, or disable the stock launcher from the TV's Apps settings.

To go back: uninstall Apple TV Home. If you disabled the stock launcher, re-enable it (`adb shell pm enable <package>` or the TV's Apps settings).

## Build

Needs JDK 17 and the Android SDK (platform 34, build-tools 34.0.0). Create `local.properties` with your `sdk.dir`, then run `gradle assembleModernRelease` for Android 12+ or `gradle assembleLegacyRelease` for older Wi-Fi firmware.

The `legacy` APK targets SDK 22 for Android 8 TV firmware where newer targets can return an empty Wi-Fi scan list. The `modern` APK targets SDK 26, which removes Android 12's old-target warning while keeping minSdk 17.

## Wallpapers

The five wallpapers in `app/src/main/assets/wallpapers` were supplied for this project. The picker lets you select one image or enable the automatic slideshow. Replace or remove any image you do not have the right to redistribute.
