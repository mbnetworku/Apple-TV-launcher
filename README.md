# Apple TV Home

**An Apple TV (tvOS) style home screen for Android TV boxes, with a built-in AirPlay receiver.**
Frosted dock, Control Center, Spotlight search, tvOS-style Settings, automatic updates, 4K-ready layout. Written in Kotlin for low-memory, low-power boxes.

[**Download (Android 10+)**](https://github.com/mbnetworku/Apple-TV-launcher/releases/latest/download/AppleTVHome.apk) ·
[Download for Android 5–9](https://github.com/mbnetworku/Apple-TV-launcher/releases/latest/download/AppleTVHome-Legacy.apk) ·
[All releases](https://github.com/mbnetworku/Apple-TV-launcher/releases) ·
[Setup guide for an Android 12 box](SETUP-ANDROID-12-TV-BOX.md)

![Home screen](docs/screenshots/home.jpg)

**Contents:** [Features](#features) · [Which build?](#which-build-do-i-need) · [Install](#install) · [Developer options](#turn-on-developer-options-when-pressing-build-does-nothing) · [First-time setup](#first-time-setup-5-minutes) · [Remote control](#using-it-with-a-remote) · [AirPlay](#airplay) · [Updates & wallpapers](#updates-and-wallpapers) · [Permissions](#what-each-permission-is-for) · [Performance & 4K](#performance-and-4k) · [Troubleshooting](#troubleshooting) · [Build](#build-from-source) · [Project layout](#project-layout) · [Changelog](#changelog) · [Licence](#licence)

---

## Features

### Home screen
- **Dock + app rows.** The first row is a frosted dock; press Down for the full **All apps** grid, with the app name under the selected tile and a slow wallpaper behind it.
- **Top Shelf.** The selected app shows a big, clean glyph or logo above the dock, like tvOS (YouTube and App Store have their own artwork).
- **Rearrange everything.** Hold OK on an app (or hold it with a mouse) for **Move**, **Hide** or **Uninstall**. Hidden apps are kept in a "Hidden apps" tile. Apps can be moved to any position in any row.
- **Light and Dark appearance**, 12/24-hour clock, icon size, favourite apps shown first.
- **Wallpapers.** 17 photos built in, rotating with a slow zoom and cross-fade, or pick one, or turn the wallpaper off.

![All apps](docs/screenshots/all-apps.jpg)

### Control Center
Open it from the top-bar button (or the remote's Menu/Settings key):
- **Power Off** (really puts the TV to sleep), **network tile** (Ethernet or Wi-Fi; press it for the network page), **Sound settings**, **Bluetooth**, **Sleep Timer** (15 / 30 / 60 / 90 minutes).
- Round shortcut buttons: **TV Input**, **Date and time**, **Accessibility**, **Search**, **AirPlay**.
- **Fully customisable.** *Settings → Control Center* shows a live miniature of the panel and an on/off switch for every tile and button. Hidden items disappear and the rest re-flow, exactly like in the miniature.

![Control Center settings with live preview](docs/screenshots/control-center-settings.jpg)

### Spotlight search
The magnifier in the Control Center opens a full-screen search. It lists all your apps; type and the list filters live. Press Down to jump to the results and OK to open one.

![Spotlight search](docs/screenshots/spotlight.jpg)

### tvOS-style Settings
A big icon and description on the left, a list on the right, the selected row as a bright white card. Pages: **Network**, **Bluetooth**, **Home screen** (icon size, favourite apps, start-up input, wallpaper), **Appearance**, **Date and time** (including a display-only time zone), **Sound** (soft tick sounds on/off), **Storage and speed** (live numbers, memory boost), **System** (shortcuts to the TV's own Display, Apps, Language, Accessibility, About screens), **AirPlay**, **Software update** and **Control Center**.

![Home screen settings](docs/screenshots/settings-home.jpg)

### Built-in AirPlay receiver
iPhones, iPads and Macs see the TV as an AirPlay device with **no extra app on the TV**. Screen mirroring, and videos cast from apps that send plain files or HLS streams. An "Allow this device?" question pops up **over whatever app you are watching**. Details in [AirPlay](#airplay).

### System extras
- **Input button** and the remote's **Source** key open the TV's own input menu (HDMI, AV, VGA, antenna); the button is hidden on boxes with no inputs. Optional **start-up input**.
- **Storage** page (free space, apps, your files, system) and **Network** page (IP, gateway, mask, DNS) that refresh live.
- **Software update** inside the launcher: a pop-up with *Update now*, *Later* and *Skip this version*.
- **Developer-friendly:** no ads, no accounts, no analytics, and no background service besides the AirPlay receiver and the optional sleep helper. The only network calls are the update check and the wallpaper list on GitHub, plus AirPlay on your local network.

---

## Which build do I need?

| Build | Android | Built for | Pick it when |
|---|---|---|---|
| **Modern** (`AppleTVHome.apk`) | **10 or newer** (API 29+) | Android 14 (target API 34) | Your box runs Android 10, 11, 12, 13 or 14. This is the one most people want. |
| **Legacy** (`AppleTVHome-Legacy.apk`) | 5.0 to 9 (API 21+) | target API 22 | Older boxes, or Android 8 firmware that returns an empty Wi-Fi list for newer apps. |

Both have every feature above. The updater inside the app picks the matching build by itself.

**A difference you may notice on Android 10+:** since Android 10, an app built for Android 10 or newer is no longer allowed to join Wi-Fi networks or switch Wi-Fi on and off by itself, and on Android 13+ the same goes for the Bluetooth switch. So in the Modern build those buttons open the TV's own Wi-Fi/Bluetooth screens instead of an in-app panel. Everything else (pairing, scanning, status) stays in the launcher. The Legacy build keeps its in-app Wi-Fi panel.

---

## Install

Pick one. Whichever you choose, the TV must allow installing apps from outside the Play Store (*Settings → Security → Unknown sources*, or the one-time prompt for the app you install from).

### A. On the TV, no PC (easiest)
1. Install **Downloader** (by AFTVnews) from the Play Store.
2. Open it and enter `https://github.com/mbnetworku/Apple-TV-launcher/releases/latest/download/AppleTVHome.apk` (or `…/AppleTVHome-Legacy.apk`).
3. Press **Install**. Allow *Install unknown apps* for Downloader if asked.

### B. USB stick
Copy the APK to a USB stick, open it with any file manager on the TV, press **Install**.

### C. From a PC with adb
```powershell
# 1. TV: Settings > Device Preferences > About > press OK on "Build" 7 times,
#    then Developer options > turn on USB debugging (network debugging).
adb connect <TV_IP>:5555          # accept the prompt on the TV
adb install -r AppleTVHome.apk
```
> **Some operator boxes delete apps installed over adb** with a watchdog app. If it vanishes a few seconds after installing, copy the APK to the TV and install it with a file manager instead (method A or B).

### D. Fully guided setup of a whole box
- [SETUP-ANDROID-12-TV-BOX.md](SETUP-ANDROID-12-TV-BOX.md): step by step for an Android 12 box without root (debloat, home screen, permissions, undo).
- [SETUP-NEW-BOX.md](SETUP-NEW-BOX.md) and `tools/Setup-New-Box.ps1`: one command for a rooted older box.

**To go back:** uninstall Apple TV Home (the stock launcher returns). If you disabled the stock launcher, re-enable it in the TV's *Apps* settings.

---

## Turn on Developer options (when pressing Build does nothing)

Installing from a PC (method C) needs **Developer options → USB debugging**. Normally you unlock it like this:

1. **Settings → Device Preferences → About** (on some boxes *Settings → System → About*).
2. Highlight the row called **Build** and press **OK seven times, quickly**. A message counts down ("You are N steps away…") and ends with "You are now a developer!".
3. Go back: **Settings → Device Preferences → Developer options** → turn on **USB debugging** (also called *ADB debugging* or *Network debugging*).

**If nothing happens**, try these in order:

| Try | Why |
|---|---|
| Press OK **faster** (about two presses per second) and watch the highlight stay on the same row | A slow press resets the counter |
| Look at *every* row in **About** for **Build**, **Build number** or **Android TV OS build** | Boxes name it differently. It is the row with a long code such as `SP1A.210812.016` |
| Use a **USB mouse**: click the row seven times | Some remotes send a different key than a click |
| **Reboot** the box once, then look again under *Device Preferences* (some firmware hides *Developer options* until the next start) | The menu appears only after a restart on some boxes |
| Use the **Developer Mode** app below | It presses Build for you |

### The Developer Mode app

A small helper made for exactly this case. It shows three steps with live ticks and one big button.

![Developer Mode app](docs/screenshots/developer-mode.jpg)

1. Install it ([download](https://github.com/mbnetworku/Apple-TV-launcher/releases/download/devmode-v2.0/DeveloperMode-TV.apk), same ways as above: Downloader app, USB stick, file manager).
2. Open **Developer Mode**. The first step asks you to switch on **Developer Mode helper** once in *Settings → Accessibility*.
3. Come back and press **Turn on Developer options**. The helper opens *About*, finds **Build** and presses it seven times. The screen then offers **Open Developer options**.

The helper only reads the Settings screen to find the "Build" row; the app has no internet permission and keeps nothing. Source: [`DeveloperMode-TV/`](DeveloperMode-TV). When you are done you can uninstall it.

---

## First-time setup (5 minutes)

Open the app once from your apps list, then:

| Step | Why | How |
|---|---|---|
| **1. Make it the Home app** | So the Home button opens it | Press Home; if asked, choose **Apple TV Home → Always**. Otherwise on a PC: `adb shell cmd package set-home-activity com.mb.appletvlauncher/com.mb.tvlauncher.MainActivity` |
| **2. Turn on the sleep helper** | Power Off, Sleep Timer and closing Android's "App isn't available" box | *Settings → Accessibility → Apple TV Home Sleep → On*. It reads **only the window name**, never your screen. |
| **3. Allow the AirPlay pop-up over apps** | So "Allow this device?" shows over YouTube etc. | *Settings → Apps → Apple TV Home → Display over other apps → Allow* (or `adb shell appops set com.mb.appletvlauncher SYSTEM_ALERT_WINDOW allow`) |
| **4. Allow updates (optional)** | The installer needs your OK once | The first time you press *Update now*, allow *Install unknown apps* for Apple TV Home |
| **5. Memory boost (optional)** | Lets *Storage and speed* change the animation speed | `adb shell pm grant com.mb.appletvlauncher android.permission.WRITE_SECURE_SETTINGS` |

> Android switches the accessibility service off after some app updates. If **Power Off** stops working, repeat step 2.

---

## Using it with a remote

| Key | Where | What it does |
|---|---|---|
| **OK** | on an app | Opens it |
| **Hold OK** | on an app | Menu: **Move**, **Hide**, **Uninstall** (system apps get *App info*). While moving: arrows move it, OK places it |
| **Menu** | home | Opens the Control Center. While moving an app it opens the menu |
| **Down** | dock | Opens the **All apps** grid; **Up** returns |
| **Source / Input** | anywhere | The TV's own input list |
| **Back** | any page | One level back; from Spotlight or the Control Center it closes them |
| **Mouse** | home | Click, or press and drag an app to move it |

---

## AirPlay

1. Put the iPhone / iPad / Mac on the **same network** as the TV (cable on the TV side is best for video).
2. On the iPhone: **Control Center → Screen Mirroring** (or the AirPlay icon inside a video app) and pick the TV, shown as **AirPlay TV** by default.
3. The TV asks **"Allow this device?"** wherever you are, even inside another app. Press OK.
4. To stop, end mirroring on the iPhone.

*Settings → AirPlay* lets you change the TV's name, set a password, and choose whether new devices need approval.

**What works:** screen mirroring with sound, and videos cast from apps that send plain files or HLS streams.
**What does not:** protected (DRM) video such as Netflix or Apple TV+ refuses AirPlay on any unofficial receiver.
The receiver keeps running in the background while the launcher runs, uses the hardware video decoder, and keeps the most recent key-frame so mirroring never starts with a black picture.

---

## Updates and wallpapers

**Updates.** *Settings → Software update* checks the latest [GitHub release](https://github.com/mbnetworku/Apple-TV-launcher/releases). With **Automatic check** on, the launcher looks at most every 6 hours and shows a pop-up when something newer exists: **Update now** (downloads and opens the Android installer), **Later**, or **Skip this version** (undo it on the same page).

**New wallpapers.** *Settings → Home screen → Wallpaper → Get new wallpapers* downloads every picture listed in [`pictures/index.json`](pictures/index.json) that the TV does not have yet. To add pictures to everyone's launcher: put a 1920×1080 JPG into [`pictures/`](pictures), add its file name to `index.json`, push.

---

## What each permission is for

Apple TV Home asks only for what its features need. Nothing is collected or sent anywhere except what is listed under *Network*.

| Permission | Why |
|---|---|
| `QUERY_ALL_PACKAGES` | To show every installed app in the dock and in Spotlight |
| `INTERNET`, `ACCESS_NETWORK_STATE` | Update check, wallpaper list, AirPlay on the local network |
| `CHANGE_WIFI_MULTICAST_STATE` | So the TV can be found as an AirPlay device |
| `ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE`, location | Android requires location permission to read the Wi-Fi name and scan results (Legacy build also joins networks) |
| `BLUETOOTH`, `BLUETOOTH_CONNECT`, `BLUETOOTH_SCAN` | The Bluetooth page: list, scan, pair and forget devices |
| `SYSTEM_ALERT_WINDOW` | The AirPlay "Allow this device?" pop-up over other apps |
| `SCHEDULE_EXACT_ALARM` / `USE_EXACT_ALARM` | The Sleep Timer must fire exactly on time |
| `REQUEST_INSTALL_PACKAGES` | Installing a downloaded update |
| `REQUEST_DELETE_PACKAGES` | The *Uninstall* option |
| `READ_EXTERNAL_STORAGE` | The Storage page |
| `KILL_BACKGROUND_PROCESSES` | The memory boost on *Storage and speed* |
| `RECEIVE_BOOT_COMPLETED`, `WAKE_LOCK` | Start-up input; keeping the TV awake while mirroring |
| Accessibility service | Power Off / Sleep (lock-screen action) and closing the system's "App isn't available" box. Reads only the window name |

---

## Performance and 4K

Built and measured on a low-end box (Android 12, 2 GB RAM, 32-bit ARM, Mali GPU), where the GPU, not the CPU, is the limit:
- The slow wallpaper zoom moves a fraction of a pixel per second, so it runs in small steps instead of a 60 fps animation: 4 per second when idle (it used to redraw about 55 times a second), and 20 per second for 5 minutes after a key press so the GPU does not slow down between moves.
- The home screen has no separate full-screen dimming layer (the wallpaper dims itself), and the Top Shelf tint is one smaller layer. Each tile keeps one permanent GPU layer.
- Result on the reference box: **median frame 26 ms → 15 ms** while browsing, and **9–11 ms (about 60 fps) when moving between rows** since 1.4.3.
- The release build is not debuggable, so ART fully compiles it.

**720p, 1080p, 4K.** All sizes are derived from the real screen height (the layout is always 540 dp tall), so the same layout is used at every resolution and does not shrink when a box switches to a 4K output. Wallpapers are 1080p pictures scaled up.

---

## Troubleshooting

| Problem | What to do |
|---|---|
| **Pressing *Build* never unlocks Developer options** | See [Turn on Developer options](#turn-on-developer-options-when-pressing-build-does-nothing) and the Developer Mode app |
| **The installer's *Open* button does nothing** | Fixed in 1.3.12. Update, or open the launcher from your apps list. |
| **Power Off / Sleep Timer does nothing** | Turn the *Apple TV Home Sleep* accessibility service on again (setup step 2). Android turns it off after some updates. |
| **"App isn't available… managed by Shell" after every start** | An operator app that was switched off on purpose tries to open at boot. It is harmless: the sleep helper now closes the box by itself. |
| **The Wi-Fi page only shows "Open Wi-Fi settings"** | Normal on Android 10+ (see [Which build?](#which-build-do-i-need)). Use the Legacy build if you need the in-app panel. |
| **AirPlay pop-up does not show over other apps** | Allow *Display over other apps* (setup step 3). |
| **AirPlay shows a black picture** | Update to 1.3.6 or newer (fixed). Make sure the TV is on a cable or 5 GHz Wi-Fi. |
| **No update pop-up** | You already have the newest version, you skipped it (*Settings → Software update*), or the TV has no internet. |
| **The app vanishes after `adb install`** | Some operator boxes delete adb-installed apps. Install it from a file manager instead. |
| **Wrong build installed ("older SDK")** | Android 9 or older cannot install the Modern build: use `AppleTVHome-Legacy.apk`. |
| **Storage shows 0 for "your files"** | Android 11+ hides other apps' folders from apps; the page then shows what it is allowed to see. |

More: [AUDIT.md](AUDIT.md) (what was tested and fixed) and [SECURITY.md](SECURITY.md) (reporting a problem).

---

## Build from source

Needs **JDK 17**, **Gradle 8.7**, Android SDK **platform 34** + **build-tools 34.0.0**, **NDK 26.1.10909125** and **CMake 3.22.1** (the AirPlay receiver is native code).

```powershell
git clone https://github.com/mbnetworku/Apple-TV-launcher.git
cd Apple-TV-launcher
# create local.properties with:  sdk.dir=<path to your Android SDK>
gradle assembleModernRelease     # Android 10+      -> app/build/outputs/apk/modern/release/
gradle assembleLegacyRelease     # Android 5 to 9   -> app/build/outputs/apk/legacy/release/
```

| Flavor | minSdk | targetSdk | Notes |
|---|---|---|---|
| `modern` | 29 | 34 | In-app Wi-Fi/Bluetooth switching hands over to the system screens |
| `legacy` | 21 | 22 | Keeps old Wi-Fi scan behaviour for Android 8 TV firmware |

Release builds are signed with the debug key so a new build installs over the old one and keeps your settings. Both flavors share one package id (`com.mb.appletvlauncher`): install only one at a time. For a published release name the files `AppleTVHome.apk` (modern) and `AppleTVHome-Legacy.apk` (legacy); the in-app updater chooses by the word "legacy".

---

## Project layout

| Path | What is in it |
|---|---|
| `app/src/main/java/com/mb/tvlauncher/` | The launcher: `MainActivity` (home, Control Center, Spotlight), `SettingsActivity`, `PowerService` (sleep helper), `UpdateChecker`, `WallpaperView` / `WallpaperUpdater`, `DisplayScale`, `StatusIcon` |
| `app/src/main/java/com/mb/airplay/` | The AirPlay receiver UI and logic (`AirPlayHost`, `AirPlayCore`, pop-up, settings, video player) |
| `app/src/main/cpp/`, `rpiplay/`, `libplist/` | Native AirPlay code (RPiPlay, libplist, fdk-aac) |
| `app/src/main/assets/wallpapers/` | The 17 built-in wallpapers |
| `pictures/` | Wallpapers the app can download (+ `index.json`) |
| `VolumeBar/` | Separate tiny app: a volume control in the notification area |
| `DeveloperMode-TV/` | Separate small app that turns on Developer options for you (see [above](#the-developer-mode-app)) |
| `tools/` | `Setup-New-Box.ps1` (one-command setup for rooted boxes) |
| `docs/screenshots/` | The pictures in this README |
| [`CLAUDE.md`](CLAUDE.md) | Notes for contributors and AI coding tools: gotchas, test method, release steps |

---

## Publishing a release (beta first, then production)

1. Raise `versionCode` and `versionName`, build `assembleModernRelease` and `assembleLegacyRelease`, and name the files `AppleTVHome.apk` and `AppleTVHome-Legacy.apk`.
2. **Beta:** `gh release create vX.Y.Z AppleTVHome.apk AppleTVHome-Legacy.apk --prerelease --notes "..."`. Only TVs set to the *Beta* update channel see it.
3. Try it on a TV. When it is good, **go to production:** `gh release edit vX.Y.Z --prerelease=false --latest`. Every TV on *Production* then offers the update (automatic check every 6 hours, or *Check for updates now*).

## Changelog

<details open>
<summary><b>1.4.7</b> — app menu with icons, smaller pop-ups, in-launcher updates</summary>

- **Storage > Apps:** every app shows its real icon. OK opens a menu with *Force stop*, *Clear cache*, *Clear data*, *Disable / Enable* (system apps), hide or show on the home screen, and *Uninstall*. Android keeps these buttons on its own App info screen, so the launcher's helper (the *Apple TV Home Sleep* accessibility service) opens that screen and presses the button for you, only right after you choose it. Android has no *Disable* for downloaded apps, so the menu says so and offers Hide or Uninstall.
- **Updates install from inside the launcher:** a glass progress card while the update downloads, then Android's installer (it may ask for one confirmation; on Android 12+ later updates can go through without asking).
- Pop-up cards are smaller and use the same dark navy rows as the Settings pages.
</details>

<details>
<summary><b>1.4.5</b> — one look everywhere, Recent apps, Top bar, About, update channels</summary>

- **Settings redesigned.** One compact line per row with the value on the right and small group titles; every page uses the same rows, and AirPlay settings match.
- **Same glass look for every pop-up and message.** Lists, questions and the new messages (instead of Android's toast) use the launcher's own style. Text entry has the launcher's own glass **keyboard** (Shift = one capital, again = Caps Lock; a Show key for passwords) with "Use the Android keyboard instead" as a fallback. *Settings > Appearance > Pop-up size* makes these cards Compact, Normal or Large.
- **Recent apps** (top bar button and Control Center button): phone-style cards; OK opens an app, hold OK or press Up closes it, Down goes to *Clear all*. Needs *Usage access* switched on once.
- **Top bar** page in Settings: show or hide Input, Network (Wi-Fi or Ethernet icon), Recent apps, Clock and Control Center. The clock opens the launcher's own Date and time page.
- **Control Center:** add your own round shortcuts (an Android setting or any app) and remove them again; Recent apps is a new button.
- **Wi-Fi in the launcher again** on Android 10+: network list with status, connection details, join a new network with a password (as a network suggestion) and a Location switch. Switching Wi-Fi off and saved networks stay with Android's own screen.
- **Sound effects:** *Launcher* tick, the TV's own *system* sound, or off.
- **Wallpaper page** shows a big preview of the selected picture.
- **About this TV:** rename the TV, model, hardware, CPU, screen, Android version, security patch, build number, kernel, launcher build, storage, RAM, network and how long the TV has been on, with shortcuts to Android's own About and system update screens. **Storage > Apps and app data** lists every app with its size, data and cache; OK opens its app info.
- **Storage > Apps and app data** opens a list of every app. OK on an app: open its Android app info (Disable, Force stop, Clear data live there), stop it, hide or show it on the home screen, or uninstall it (not for system apps).
- **Update channels** (Settings > Software update): *Production* gets only normal releases, *Beta* also gets GitHub pre-releases so a new version can be tried first. A test build starts on Beta, a released build on Production.
- Home screen: Android's own Settings and Accessibility tiles are no longer repeated (they are rows in Settings > System). Holding Left or Right stops at the ends of a row instead of jumping to the top bar; the top bar buttons are separate glass buttons.
</details>

<details>
<summary><b>1.4.3</b> — smoother row-to-row movement</summary>

- Moving between rows now runs at about 60 fps on the reference box (9–11 ms per frame; going up into the first row used to take 18–25 ms).
- One full-screen layer fewer: the dimming is done by the wallpaper itself, and the shelf tint is one smaller layer instead of two full-screen ones.
- Each app tile keeps one permanent GPU layer instead of building a new one on every focus move; the shelf no longer forces a relayout on every key press.
- A TV box GPU slows down when idle, so for 5 minutes after a key press the wallpaper zoom updates 20 times a second to keep it awake, then it goes quiet again.
</details>

<details>
<summary><b>1.4.2</b> — update pop-up polish</summary>

- The update pop-up cuts long release notes at a word or sentence instead of in the middle of a word.
</details>

<details>
<summary><b>1.4.1</b> — new icon and banner, Developer Mode app, smoother rows</summary>

- **New launcher icon:** a TV with a house on its screen, on a midnight-to-violet gradient (adaptive and round-safe), and a new **TV banner** that shows the name *Apple TV Home*.
- **Developer Mode app redesigned** (tvOS look: live three-step checklist, one big button, a tip when nothing happens) and now part of this repository.
- README: new section on enabling Developer options when pressing *Build* does nothing.
- The in-app updater only takes files whose name starts with `AppleTVHome`, so other files can be attached to a release safely.
- One smooth animation for row changes; Spotlight search has a see-through background.
</details>

<details>
<summary><b>1.4.0</b> — Android 10+ build, smoother, new README</summary>

- **Modern build is now Android 10 and newer, built for Android 14 (API 34).** A separate **Legacy** build covers Android 5–9. The updater picks the right one.
- Wi-Fi and Bluetooth switching hand over to the system screens where Android no longer lets apps do it.
- Sleep Timer uses an exact alarm with the proper permission (and an inexact fallback).
- **Smoother:** wallpaper zoom in small steps (idle redraw 55 → 4 per second), one shade layer instead of two; median frame 26 → 15 ms on the reference box.
- Sleep Timer menu rows no longer cut off the second line of text.
</details>

<details>
<summary>1.3.x</summary>

- **1.3.17** Settings → Control Center redesigned: switches and a live preview.
- **1.3.15** Spotlight search. **1.3.14** tvOS-style Settings rows.
- **1.3.13** Layout scales from the real screen size (720p–4K). **1.3.12** The installer's *Open* button works. **1.3.11** Closes the "App isn't available" box.
- **1.3.10** Customisable Control Center. **1.3.9** 12 new wallpapers and *Get new wallpapers*.
- **1.3.0–1.3.7** Built-in AirPlay receiver, Software update, Power Off and Sleep Timer through the accessibility service, tvOS icons and Top Shelf, Android 12 setup guide, black-screen mirroring fix.
</details>

<details>
<summary>1.2.x and older</summary>

Older APKs are kept in [`releases/`](releases) and on the [Releases](https://github.com/mbnetworku/Apple-TV-launcher/releases) page. Highlights: Input button and Source key (1.1), Storage and Network pages (1.2.0), tick sounds, time zone display (1.2.3), wallpaper settings (1.2.5).
</details>

---

## Licence

The launcher's own code is released under the [MIT licence](LICENSE). The AirPlay receiver is built on [RPiPlay](rpiplay/LICENSE) (GPL-3.0), libplist (LGPL-2.1) and fdk-aac, so **a build that includes it is distributed under GPL-3.0**. Details and credits: [NOTICE.md](NOTICE.md). Please also read the [code of conduct](CODE_OF_CONDUCT.md) and [SECURITY.md](SECURITY.md). Why this project exists: [PURPOSE.md](PURPOSE.md).

*Apple, Apple TV, AirPlay and tvOS are trademarks of Apple Inc. This is an independent project and is not affiliated with or endorsed by Apple.*
