<div align="center">

<img src="docs/screenshots/home.jpg" width="100%" alt="Apple TV Home on a TV box">

# Apple TV Home

### The calm, Apple TV-style home screen for your Android TV box

A frosted dock, slow moving wallpapers, a Control Center, search, **profiles for the whole family**, **AirPlay from your iPhone** and updates that install themselves.
**No ads. No account. No tracking.**

[![Latest release](https://img.shields.io/github/v/release/mbnetworku/Apple-TV-launcher?label=latest&color=0A84FF)](https://github.com/mbnetworku/Apple-TV-launcher/releases/latest)
![Android 5 and newer](https://img.shields.io/badge/Android-5%20%E2%86%92%2014-3DDC84)
![Licence](https://img.shields.io/badge/licence-MIT%20%2B%20GPL--3.0%20(AirPlay)-lightgrey)

**[Get it](#get-it-in-3-steps)** · **[What you get](#what-you-get)** · **[Set up](#first-time-checklist)** · **[Remote](#using-it-with-the-remote)** · **[Profiles](#profiles-one-tv-many-people)** · **[AirPlay](#airplay-show-your-iphone-on-the-tv)** · **[Settings](#a-tour-of-settings)** · **[Updates](#updates)** · **[Privacy](#privacy-and-permissions)** · **[Help and bug reports](#troubleshooting)** · **[Developers](#for-developers)**

</div>

---

## Get it in 3 steps

No computer needed. Everything happens on the TV with the free **Downloader** app.

<div align="center">

| 1️⃣ Install **Downloader** | 2️⃣ Open it and type your code | 3️⃣ Press **Install** |
|:---:|:---:|:---:|
| Free in the [**Play Store**](https://play.google.com/store/apps/details?id=com.esaba.downloader) (by AFTVnews) | Pick the code for your box below | Then press Home and choose **Apple TV Home → Always** |

</div>

<table align="center">
<tr>
<td align="center" width="300"><b>Android 10 or newer</b><br><sub>Modern app, for most boxes</sub><br><h1><code>4762958</code></h1><a href="https://aftv.news/4762958">aftv.news/4762958</a></td>
<td align="center" width="300"><b>Android 5 to 9</b><br><sub>Legacy app, for older boxes</sub><br><h1><code>1004013</code></h1><a href="https://aftv.news/1004013">aftv.news/1004013</a></td>
</tr>
<tr>
<td align="center" colspan="2"><b>📡 Only want AirPlay? No launcher, Android 5 or newer</b><br><sub>the separate <b>AirPlay TV</b> app</sub><br><h1><code>9658857</code></h1><a href="https://aftv.news/9658857">aftv.news/9658857</a></td>
</tr>
</table>

*Not sure which Android you have?* Try the first code. If the installer says "older SDK", use the second. Or look in the TV's *Settings → About*.

> Prefer links? Direct downloads: [**Modern**](https://github.com/mbnetworku/Apple-TV-launcher/releases/latest/download/AppleTVHome.apk) · [**Legacy**](https://github.com/mbnetworku/Apple-TV-launcher/releases/latest/download/AppleTVHome-Legacy.apk) · [**AirPlay TV**](https://github.com/mbnetworku/Apple-TV-launcher/releases/latest/download/AirPlayTV.apk) · [All releases](https://github.com/mbnetworku/Apple-TV-launcher/releases)

| File | For | Choose it when |
|---|---|---|
| **`AppleTVHome.apk`** (Modern) | Android 10 to 14 | Most people want this one |
| **`AppleTVHome-Legacy.apk`** | Android 5 to 9 | An older box |
| **`AirPlayTV.apk`** | Android 5 or newer | You only want AirPlay and keep your own home screen |

Both launcher files have the same features, and the in-app updater always picks the right one. Then spend five minutes on the [first-time checklist](#first-time-checklist).

<details>
<summary><b>Other ways to install</b> (USB stick, computer, whole-box set-up, going back)</summary>

**No Play Store on your box?** Copy the file to a USB stick, open it with any file manager on the TV and press **Install**. The TV asks once to allow installs from outside the Play Store.

**From a computer (adb).**
```powershell
adb connect <TV_IP>:5555
adb install -r AppleTVHome.apk
```
Some operator boxes automatically delete apps installed this way. If it disappears seconds later, install it with Downloader or a file manager instead.

**Guided set-up of a whole box.** [SETUP-ANDROID-12-TV-BOX.md](SETUP-ANDROID-12-TV-BOX.md) walks through an Android 12 box (without root). [SETUP-NEW-BOX.md](SETUP-NEW-BOX.md) is the one-command version for a rooted older box.

**Want your old home screen back?** Uninstall Apple TV Home. If you switched the old launcher off, switch it on again in the TV's *Apps* settings.

</details>

---

## What you get

<table>
<tr>
<td width="50%" valign="top">

### 🏠 A calm home screen
A frosted dock with your favourite apps, every app on **Down**, a big logo for the selected app, light or dark look and 17 wallpapers that move slowly.

### 🎛️ Control Center
Glass tiles over a blurred home screen: Power Off, network, sound, Bluetooth, Sleep Timer, TV input, search, AirPlay, Recent apps, StandBy and **Profile**. **Edit Tiles** makes each one a round button, a wide pill or a big square and lets you move it.

### 👪 Profiles
Each person gets their own home screen, app order, hidden apps, wallpaper and settings, with a picture, a colour and an optional link to a Google account that is already on the TV.

### 🔔 Update bell
A small bell appears at the top only when a new version is waiting, and a red dot marks **Software update** in Settings. Nothing new, nothing shown.

</td>
<td width="50%" valign="top">

### 📺 AirPlay built in
Mirror an iPhone, iPad or Mac, cast videos, and **cast YouTube from the YouTube app**. Nothing else to install. Also available as a [separate app](#only-want-airplay-get-airplay-tv).

### 🎞️ Animations and StandBy
Aurora, Sunset waves, Nebula and Ocean glow wallpapers, a **StandBy** clock screen (also the screensaver) and soft opening animations.

### 🔍 Search and recent apps
Type a few letters and apps filter instantly. Recent apps are phone-style cards: **OK** opens, **hold OK** closes, **Down** clears all.

### 🔄 Updates that install themselves
A pop-up shows **what is new**, then **Update now** downloads and, with the helper on, presses Android's **Install** for you.

### 🧹 Apps and storage
Every app with its size. Force stop, clear cache or data, hide, uninstall or disable, all from the launcher.

</td>
</tr>
</table>

<p align="center">
  <img src="docs/screenshots/all-apps.jpg" width="48%" alt="All apps">
  <img src="docs/screenshots/spotlight.jpg" width="48%" alt="Search">
</p>
<p align="center">
  <img src="docs/screenshots/control-center-settings.jpg" width="48%" alt="Control Center settings">
  <img src="docs/screenshots/settings-home.jpg" width="48%" alt="Settings">
</p>

**Also in the box:** glossy or flat app icons · **Screen resolution** page that finds the best mode your screen offers · sound effects from the launcher, from the TV or off · show or hide every top-bar button · rename the TV · pop-up size · Production and Beta update channels.

> **Good to know (Android 10 and newer):** Android no longer lets an app switch Wi-Fi off or reconnect saved networks by itself. Apple TV Home still lists networks, shows the connection and lets you join a new one with a password. Switching Wi-Fi off and saved networks open the TV's own screen.

---

## First-time checklist

Open Apple TV Home once, then tick these off:

- [ ] **Make it your Home app.** Press Home and choose **Apple TV Home → Always**.
- [ ] **Turn on the helper.** *Settings → Accessibility → Apple TV Home Sleep → On.* It makes **Power Off** and **Sleep Timer** work, closes Android's "App isn't available" box, presses **Install** when you update, and presses Android's buttons when *you* choose *Force stop / Clear data / Disable*. (See [Privacy](#privacy-and-permissions).)
- [ ] **Allow AirPlay pop-ups over apps.** *Settings → Apps → Apple TV Home → Display over other apps → Allow*, so "Allow this device?" shows even while you watch YouTube.
- [ ] **Allow Recent apps.** The first time, it asks you to switch on *Usage access*.
- [ ] **Allow location** (only if you want the Wi-Fi list). Android hides Wi-Fi names from apps without it.
- [ ] **Choose a profile.** On the first start the launcher offers to set up profiles. Skip it if you are the only user.

> Android turns the helper off after an app update. If **Power Off** stops working, switch it on again. A computer user can stop this for good (see [Troubleshooting](#troubleshooting)).

---

## Using it with the remote

| Press | On | What happens |
|---|---|---|
| **OK** | an app | Opens it |
| **Hold OK** | an app | Menu: **Move**, **Hide**, **Uninstall** |
| **Down** | the dock | Shows **All apps**. **Up** goes back |
| **Menu** | home | Opens the **Control Center** |
| **Source / Input** | anywhere | The TV's input list (HDMI and more) |
| **Back** | anywhere | One step back, or closes a pop-up |
| **Top-right buttons** | home | Update bell (only when needed) · Profile · Input · Network · Recent apps · Clock · Control Center · Settings |

While a pop-up is open the home screen behind it is locked, so the arrow keys only move inside the pop-up. A USB mouse works too: click, or press and drag an app to move it.

---

## Profiles: one TV, many people

Turn it on in **Settings → Profiles** (the launcher also offers it on the first start).

1. **Add person:** type a name, pick a picture, pick a colour.
2. **Pick a picture** from drawn icons (boy, girl, man, woman, family, car, paw, star, heart, rocket, game, music, crown, camera), the first letter of the name, or **your own photo** from the TV's storage.
3. **Link a Google account (optional):** choose one that is already signed in on the TV (Android's own account picker), or add one on the TV's own Google screen. **Apple TV Home never asks for or sees a password.** It only remembers the account's name.
4. **Switch** from the avatar at the top of the home screen or the **Profile** tile in the Control Center. Rename, change picture, colour or account, or delete a person in **Settings → Profiles**.

Each profile keeps its own app order, hidden apps, wallpaper, clock, Control Center layout and look. AirPlay, the helper and background services use the first profile's settings. Hide the avatar button in **Settings → Top bar**.

---

## AirPlay: show your iPhone on the TV

1. Put the phone and the TV on the **same Wi-Fi or network**.
2. On the iPhone open **Control Center → Screen Mirroring** and pick **AirPlay TV**.
3. The TV asks **"Allow this device?"**. Press OK.

Change the TV's name, add a password or switch the approval question off in **Settings → AirPlay**. The first switch there turns **AirPlay on or off**. When it is off, the TV is hidden from iPhones and Macs.

### ▶ YouTube from your iPhone

In the **YouTube** app on the iPhone tap the **cast icon** (a screen with Wi-Fi waves, *not* the AirPlay icon) and pick **AirPlay TV**. The TV opens its **own YouTube app** with that video, like a Chromecast, so ads and controls work normally, and you can pause, play and seek from the phone.

- It uses YouTube's own cast system (DIAL), so it needs the TV's YouTube app (`com.google.android.youtube.tv`) and both devices on the same network.
- YouTube's own **AirPlay button** cannot send a video to this TV (it needs AirPlay 2 video). Use the cast icon, or mirror the whole screen from Control Center.
- **Settings → AirPlay → YouTube from iPhone** switches the helper that watches for YouTube on AirPlay. With it **off**, Photos and Safari can still send a video to the TV as a link, but YouTube cannot.

### 📡 Only want AirPlay? Get "AirPlay TV"

A **separate small app** with the same AirPlay features and nothing else: **[AirPlayTV.apk](https://github.com/mbnetworku/Apple-TV-launcher/releases/latest/download/AirPlayTV.apk)** (about 7 MB, Android 5 or newer). In **Downloader** type **`9658857`**.

- Same AirPlay: mirroring, cast videos, name, password, approval, on/off, *Fit / Fill the TV*, Play/Pause from the TV remote, and drop-out when the phone locks.
- Runs quietly in the background (a small "AirPlay is on" notice), starts with the TV and **does not change your home screen**.
- Open **AirPlay TV** once and allow *Display over other apps* so "Allow this device?" can show.
- **Updates:** *Settings → Software update* inside the app checks GitHub (Production or Beta), shows what is new and installs the new version.
- **Use only one of them on a TV.** The launcher already contains AirPlay.

**Full-screen videos.** Mirroring shows your phone's screen. Turn the phone sideways, or press **OK** on the TV remote while mirroring, to switch between **Fit** (the whole phone screen) and **Fill** (the picture fills the TV).

**Pause from the TV.** The remote's **Play/Pause**, Next and Previous keys go to the phone's player. It works with apps that answer that channel (for example Music); some apps, YouTube among them, ignore it.

**Locked phone.** If you lock the phone while mirroring, the TV notices after about 10 seconds, closes the mirror screen and is ready again.

✅ Works: screen mirroring with sound, and videos from apps that send plain files or HLS.
❌ Does not work: Netflix, Apple TV+ and other copy-protected video. They refuse AirPlay on any unofficial receiver.

---

## A tour of Settings

| Page | What you can do |
|---|---|
| **Profiles** | Add, switch, rename, change picture or colour, link a Google account, delete |
| **Network** | See the connection, list nearby Wi-Fi, join a network, IP address, gateway and DNS |
| **Bluetooth** | Pair, forget and see devices |
| **AirPlay** | On/off, name, password, approval, always-allowed devices, mirror picture, YouTube from iPhone, software update |
| **Home screen** | Icon size, favourite apps, start-up input, wallpaper (moving ones on top, your pictures below) |
| **Appearance** | Light or dark, app icon style (glossy or flat), pop-up size |
| **Animations** | Moving wallpaper, animation speed, panel and pop-up animations, StandBy background and screensaver |
| **Control Center** | Switch tiles on or off, add your own shortcuts, live preview |
| **Top bar** | Show or hide each button, including Profile |
| **Sound** | Sound effects drop-down: **Launcher tick**, **TV system sound** or **Off** |
| **Date and time** | 12 or 24 hours, time zone display, link to the TV's own date screen |
| **Storage and speed** | Free space, every app with its size, memory boost |
| **System** | **Screen resolution**, and shortcuts to the TV's Display, Apps, Language, Accessibility and About screens |
| **About this TV** | Rename the TV, model, hardware, Android version, build, storage, RAM, uptime |
| **Software update** | Check now, Production or Beta channel, automatic check. Shows **Update available** with a red dot when one is waiting |

**Sound effects.** *Launcher tick* uses the launcher's own soft sound and turns Android's click sounds off. *TV system sound* turns Android's click sounds on. *Off* is silent. Android asks you once to allow this change ("One more step"); a computer user can grant it with `adb shell appops set com.mb.appletvlauncher WRITE_SETTINGS allow`.

**Screen resolution.** Shows what the screen is showing now, finds the biggest mode it supports, lists all modes and can pick the best one automatically. It applies to the launcher's own windows. The system-wide mode stays in the TV's own Display settings.

### The app menu (Settings → Storage and speed → Storage → Apps and app data)
Press **OK** on any app:

| Action | What it does |
|---|---|
| **Open app info** | Android's own page for the app |
| **Force stop · Clear cache · Clear data** | Done for you: the helper presses the button on Android's page, then returns here |
| **Disable / Enable** | For **system apps** (Android does not offer Disable for apps you downloaded) |
| **Hide / Show on home screen** | The launcher's own way to tidy up, works for every app |
| **Uninstall** | Android asks you to confirm (not for system apps) |

---

## Updates

The launcher checks GitHub about every 6 hours (switch it off in *Settings → Software update*). When a new version is out:

1. A **bell with a red dot** appears at the top, and *Settings → Software update* reads **Update available**.
2. The pop-up is a glass card with the app icon, **"Version X is available"** and a **What's new** list. Choose **Update now**, **Later** or **Skip**.
3. **Update now** downloads with a progress bar and opens Android's installer. With the helper on, the launcher presses **Install** for you (only for five minutes after you chose *Update now*, and never "Install anyway").

| Channel | You get | For |
|---|---|---|
| **Production** | Only releases finished and published for everyone | Everyone |
| **Beta** | Also test releases, before everyone else | People who like to try new things first |

Change it in **Settings → Software update → Update channel**. **New wallpapers:** *Settings → Home screen → Wallpaper → Get new wallpapers* downloads new pictures listed in [`pictures/index.json`](pictures/index.json).

---

## Privacy and permissions

**Short answer: Apple TV Home has no ads, no account, no analytics and no servers of its own. It does not send your apps, profiles, photos, settings or anything about you to anyone.** It makes only the few internet requests listed below, and every one is to a public site.

### 🌐 What goes over the internet (everything, nothing hidden)

| When | Where to | What is sent | What comes back |
|---|---|---|---|
| Checking for an update (about every 6 hours, or when you press *Check now*). Can be switched off | `api.github.com` (GitHub) | A plain request for the list of releases of this project, with the label `AppleTVHome-updater` (`AirPlayTV-updater` in the AirPlay TV app). **No version number, device name, profile or account** | The release list and notes |
| Pressing *Update now* | `github.com` release download | A plain download request for the APK | The new app file |
| *Get new wallpapers* (only when you press it) | `raw.githubusercontent.com` (GitHub) | A request for the picture list and for each missing picture | The pictures |
| A phone sends only sound from YouTube over AirPlay (the title lookup) | `www.youtube.com` | **Only the title and channel name of what the phone is playing**, as an ordinary YouTube search, so the TV can open the same video in its own YouTube app. Nothing else | The search page. Switch it off in *Settings → AirPlay → YouTube from iPhone*. Casting with YouTube's cast icon does not use this lookup |
| AirPlay mirroring and casting | **Your own Wi-Fi or network only.** Never the internet | The picture and sound from your phone to the TV | None |

Like any website visit, GitHub and YouTube can see your TV's public IP address when it asks. That is all they get from this app. **Nothing else leaves the TV:** there is no sign-in, no crash reporting and no usage statistics.

### 📦 What stays on the TV
- **Profiles:** names, colours, pictures and each person's settings are saved in the app's private storage. A photo you choose is copied into the app's own folder and never uploaded.
- **Google account link:** only the account's **name** (the e-mail text Android shows in its picker) is remembered, to show it in the profile. The launcher **never asks for, sees or stores a password**. Sign-in happens in Android's own screens.
- **Recent apps and app sizes:** read on the TV and kept only while the screen is open.
- **Helper (accessibility):** it looks at one Android screen only when *you* start an action (Force stop, Clear cache, Clear data, Disable, Enable, or after *Update now*) and presses one button. It reads nothing else and keeps nothing.
- **Wi-Fi names and location:** Android requires the location permission to list nearby networks. The app uses it only to show that list on the TV. It does not read, store or send your position.

### Every permission, and why

#### ✅ Granted automatically (no question asked)
| Permission | Why the launcher needs it |
|---|---|
| See installed apps (`QUERY_ALL_PACKAGES`) | To show them on the home screen, in search and in Storage |
| Internet and network state (`INTERNET`, `ACCESS_NETWORK_STATE`) | Update check, wallpapers, AirPlay, showing the connection |
| Wi-Fi state and multicast (`ACCESS_WIFI_STATE`, `CHANGE_WIFI_MULTICAST_STATE`) | So the TV appears in the iPhone's AirPlay list and keeps that on |
| Change Wi-Fi (`CHANGE_WIFI_STATE`) | Join a network (Android 9 and older can also switch Wi-Fi) |
| Bluetooth (`BLUETOOTH`, `BLUETOOTH_ADMIN`, `BLUETOOTH_CONNECT`, `BLUETOOTH_SCAN`) | List, pair and forget Bluetooth devices. Scan is marked *never for location* |
| Alarms (`SCHEDULE_EXACT_ALARM`, `USE_EXACT_ALARM`) | The Sleep Timer switches the TV off on time |
| Start with the TV, stay awake (`RECEIVE_BOOT_COMPLETED`, `WAKE_LOCK`) | Start-up input, AirPlay ready after a restart, screen stays on while mirroring |
| Read storage (`READ_EXTERNAL_STORAGE`) | Free space, file sizes and your own wallpaper or profile photo |
| Stop background apps (`KILL_BACKGROUND_PROCESSES`) | The memory boost |
| Install and remove apps (`REQUEST_INSTALL_PACKAGES`, `REQUEST_DELETE_PACKAGES`) | Install updates and uninstall apps *you* choose. Android always asks you to confirm |

#### 🙋 Android asks you the first time
| Permission | Why |
|---|---|
| Location (`ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`) | Only to show nearby Wi-Fi names (Android rule). Never tracked |
| Bluetooth (Android 12+ "Nearby devices") | To show and pair devices |
| Notifications (AirPlay TV app only, Android 13+) | The small "AirPlay is on" notice |

#### 🔐 You switch these on yourself
| Where | Permission | Why |
|---|---|---|
| *Settings → Apps → Apple TV Home → Display over other apps* | `SYSTEM_ALERT_WINDOW` | The "Allow this device?" AirPlay question while you watch something else |
| *Usage access* (asked when you open Recent apps) | `PACKAGE_USAGE_STATS` | Recent apps and the size of each app. The list never leaves the TV |
| *Settings → Accessibility → Apple TV Home Sleep* | accessibility service `PowerService` | **The helper:** Power Off and Sleep, closing Android's "App isn't available" box, pressing the one button for Force stop / Clear cache / Clear data / Disable / Enable, and pressing **Install** for five minutes after you choose *Update now* (never "Install anyway") |
| Asked once when you pick a sound effect | `WRITE_SETTINGS` ("Modify system settings") | So *Launcher tick* and *Off* can switch Android's own click sound off. It changes that one setting only |
| Optional, from a computer: `adb shell pm grant com.mb.appletvlauncher android.permission.WRITE_SECURE_SETTINGS` | `WRITE_SECURE_SETTINGS` | Lets the launcher switch the helper back on by itself after an update. Skip it and you switch the helper on by hand |

The **AirPlay TV** app asks for a smaller set: internet and network state, Wi-Fi state and multicast, display over other apps, wake lock, foreground service, start at boot, notifications and install packages (for its own updates). It has no Bluetooth, location, storage, usage or accessibility access.

<details>
<summary><b>Technical names</b> (for developers)</summary>

The full lists are in [`app/src/main/AndroidManifest.xml`](app/src/main/AndroidManifest.xml) and [`airplay-app/src/main/AndroidManifest.xml`](airplay-app/src/main/AndroidManifest.xml). The only web addresses in the code are `api.github.com/repos/mbnetworku/Apple-TV-launcher/releases`, `raw.githubusercontent.com/mbnetworku/Apple-TV-launcher/main/pictures/` and `www.youtube.com` (`/results` for the title lookup, `/watch` and `/tv` to open a video in the TV's YouTube app). The helper reads window content only for a few seconds after `PowerService.start(job)` or `PowerService.expectInstall()`.

</details>

---

## Troubleshooting

| Problem | Try this |
|---|---|
| **Power Off or Sleep Timer does nothing** | Switch the *Apple TV Home Sleep* helper on again (Settings → Accessibility). Android turns it off after updates. To keep it on for good, run once from a computer: `adb shell pm grant com.mb.appletvlauncher android.permission.WRITE_SECURE_SETTINGS` |
| **The click sound is still there** | Open *Settings → Sound*, choose *Launcher tick* or *Off* and allow the one extra step Android asks for. |
| **Wi-Fi list is empty** | Allow location for Apple TV Home and make sure Location is **on** (*Settings → Network → Turn on Location*). |
| **AirPlay pop-up does not show over other apps** | Allow *Display over other apps* (checklist above). |
| **AirPlay shows a black picture** | Use the newest version and a cable or 5 GHz Wi-Fi. |
| **"Recent apps" asks for permission** | Switch on *Usage access* for Apple TV Home in the screen it opens. |
| **No update pop-up** | You already have the newest version, you skipped it, the channel is *Production* while the update is *Beta*, or the TV has no internet. |
| **The app disappears after `adb install`** | Your box deletes adb installs. Install from a file manager. |
| **"Older SDK" when installing** | Android 9 or older needs `AppleTVHome-Legacy.apk`. |
| **I cannot unlock Developer options** | See [below](#turn-on-developer-options-when-pressing-build-does-nothing). |

### 🐞 Found a bug or have an idea?

Tell us on GitHub, it is free and needs a GitHub account:

**[Report a bug](https://github.com/mbnetworku/Apple-TV-launcher/issues/new?template=bug_report.yml)** · **[Suggest an idea](https://github.com/mbnetworku/Apple-TV-launcher/issues/new?template=feature_request.yml)** · [See open issues](https://github.com/mbnetworku/Apple-TV-launcher/issues)

The form asks which app, its version, your TV box and what happened. Please leave out passwords, Wi-Fi names, IP addresses and e-mail addresses. A security problem goes through the private route in [SECURITY.md](SECURITY.md) instead.

More: [AUDIT.md](AUDIT.md) (what was tested and fixed).

### Turn on Developer options (when pressing Build does nothing)

Needed only for the computer method (adb). Normally: **Settings → Device Preferences → About**, highlight **Build** and press **OK seven times, quickly**, then turn on **USB debugging** under *Developer options*.

If nothing happens: press faster; look for **Build number** or **Android TV OS build**; try a USB mouse; reboot once; or use the **Developer Mode app**, a small helper that presses Build for you:

![Developer Mode app](docs/screenshots/developer-mode.jpg)

**On the TV:** open Downloader and type **`5197647`** (opens the Developer Mode page on GitHub, where its release is linked), or [download the app directly](https://github.com/mbnetworku/Apple-TV-launcher/releases/download/devmode-v2.0/DeveloperMode-TV.apk). Source: [`DeveloperMode-TV/`](DeveloperMode-TV). It has no internet permission and keeps nothing. Uninstall it when you are done.

### Still stuck? Let an AI agent do it (Claude Code or ChatGPT Codex)

If pressing **Build** and the Developer Mode app both fail, a coding agent running on your computer can switch Developer options on for you over the network, **as long as the box already accepts adb over the network** (many operator boxes do, on port 5555). You do not need to know the commands: give the agent this prompt.

> **Prompt to paste into Claude Code or Codex**
>
> *My Android TV box is at `<TV_IP>` (same network as this computer). Use adb to connect to `<TV_IP>:5555`, then turn on Developer options and USB/network debugging with these commands, checking the result of each one:*
> ```
> adb connect <TV_IP>:5555
> adb shell settings put global development_settings_enabled 1
> adb shell settings put global adb_enabled 1
> adb shell settings get global development_settings_enabled
> ```
> *Then tell me what happened and ask me before you change anything else on the TV. Read `CLAUDE.md` and `SETUP-ANDROID-12-TV-BOX.md` in this repository first. Never install the launcher with `adb install` on this box; copy the APK to the TV and install it with a file manager.*

Good to know:
- The agent needs a terminal on your PC and **adb** ([platform-tools](https://developer.android.com/tools/releases/platform-tools)). Accept the *Allow USB/network debugging?* question on the TV when it appears.
- If `adb connect` is refused, the box has adb switched off, and then Developer options must be turned on by hand (Build row or the Developer Mode app). An agent cannot do it for you from outside.
- Keep the agent on a short leash: it should ask before it changes, disables or uninstalls anything on your TV. Some boxes have a watchdog that deletes apps installed with adb, which is why the prompt says to use a file manager.

---

# For developers

Everything above is written for people who just want to use it. Below is the technical part.

## How it is built

- **Kotlin**, no AndroidX (keeps it light for 1–2 GB boxes), views built in code, plus a **native AirPlay receiver** (RPiPlay, libplist, fdk-aac) through JNI.
- **Two flavors** from one code base: `modern` (minSdk 29, targetSdk 34) and `legacy` (minSdk 21, targetSdk 22). Both share the package `com.mb.appletvlauncher`, so install only one.
- **One look everywhere:** pop-ups are `TvDialog` (glass card, lists, ticks, text entry with the built-in `LKeyboard`), messages are `LToast`, rows are `SettingsActivity.row()`.
- **No servers:** updates come from GitHub Releases, wallpapers from `pictures/index.json`.

## Project layout

| Path | What is in it |
|---|---|
| `app/src/main/java/com/mb/tvlauncher/` | Launcher: `MainActivity` (home, Control Center, Recents, search), `SettingsActivity` (all settings pages), `PowerService` (helper), `UpdateChecker`, `InstallResultReceiver`, `WallpaperView`, `LToast`, `StatusIcon`, `DisplayScale` |
| `app/src/main/java/com/mb/airplay/` | AirPlay receiver UI and logic, plus `TvDialog` and `LKeyboard` shared by the whole app |
| `app/src/main/cpp/`, `rpiplay/`, `libplist/` | Native AirPlay code |
| `app/src/main/assets/wallpapers/`, `pictures/` | Built-in wallpapers and downloadable ones |
| `VolumeBar/`, `DeveloperMode-TV/` | Two small separate apps |
| `tools/`, `docs/` | Set-up script, screenshots |
| [`CLAUDE.md`](CLAUDE.md) | Gotchas, test method and release steps for contributors and AI coding tools |

## Build from source

Needs **JDK 17**, **Gradle 8.7**, Android SDK **platform 34** and **build-tools 34.0.0**, **NDK 26.1.10909125**, **CMake 3.22.1**.

```powershell
git clone https://github.com/mbnetworku/Apple-TV-launcher.git
cd Apple-TV-launcher
# create local.properties with:  sdk.dir=<path to your Android SDK>
gradle assembleModernRelease     # Android 10+    -> app/build/outputs/apk/modern/release/
gradle assembleLegacyRelease     # Android 5 to 9 -> app/build/outputs/apk/legacy/release/
```

Release builds are signed with the debug key so a new build installs over the old one and keeps your settings.

## Publishing a release (beta first, then production)

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts` **and the same two numbers in `airplay-app/build.gradle.kts`**. Build both flavors plus `gradle :airplay-app:assembleRelease`, and name the files **`AppleTVHome.apk`** (modern), **`AppleTVHome-Legacy.apk`** (legacy) and **`AirPlayTV.apk`** (AirPlay-only app). The launcher's updater picks by the word "legacy"; AirPlay TV's updater looks for `AirPlayTV*.apk` on the same release.
2. **Beta:** `gh release create vX.Y.Z AppleTVHome.apk AppleTVHome-Legacy.apk --prerelease --notes "..."`. Only devices on the *Beta* channel see it. Write the notes as a list of `- points`: the update pop-up shows the first six as "What's new".
3. Try it on a TV (Settings → Software update → Beta → Check now).
4. **Production:** `gh release edit vX.Y.Z --prerelease=false --latest`. Devices on *Production* now offer it.

How the channels work: *Production* reads `releases/latest` (GitHub ignores pre-releases there). *Beta* reads the 10 newest releases and takes the highest version. A test (debuggable) build starts on Beta, a release build on Production.

## Performance and 4K

Measured on a low-end box (Android 12, 2 GB RAM, 32-bit ARM, Mali GPU), where the GPU, not the CPU, is the limit:

- The slow wallpaper zoom runs in small steps (4 per second idle, 20 per second for 5 minutes after a key press so the GPU clock stays up).
- No separate full-screen dimming layer (the wallpaper dims itself); each tile keeps one permanent GPU layer.
- Result: **median frame 26 ms → 15 ms** browsing, **9–11 ms (about 60 fps)** between rows since 1.4.3.
- **720p, 1080p, 4K:** sizes derive from the real screen height (the layout is always 540 dp tall), so the same layout is used at every resolution.

## Contributing

Pull requests are welcome. Please read [`CLAUDE.md`](CLAUDE.md) first (gotchas such as never committing personal data, and the rule to test installs through a file manager on boxes whose operator app deletes adb installs), [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md) and [SECURITY.md](SECURITY.md).

---

## Changelog

<details open>
<summary><b>1.5.4</b> — profiles, Google account link, updates install by themselves</summary>

- **Update notifications:** a bell appears at the top of the home screen (and a red dot on Settings → Software update) when a new version is waiting. It disappears when there is nothing new. Press OK on the bell to read the update and install it.
- **Sound effects drop-down** (Settings → Sound): choose Launcher tick, TV system sound, or Off in one list. Launcher and Off also switch off Android's own click sounds; Android asks you once to allow "modify system settings" for that.
- **Profiles** (Settings → Profiles, and a first-run set-up): each person gets their own home screen, app order, hidden apps, wallpaper and settings. Switch from the new **Profile** tile in the Control Center. The original set-up is profile 1 and nothing is lost.
- **Google account per profile:** link a Google account that is already on the TV (Android's own account picker) or add one on the TV's own Google sign-in screen. The launcher never asks for or stores a Google password.
- After **Update now**, the launcher's helper presses **Install** on Android's installer for you (only for a few minutes after you choose Update now, and never "Install anyway"). The helper must be switched on once in Accessibility settings. To keep it on after each update, run once: `adb shell pm grant com.mb.appletvlauncher android.permission.WRITE_SECURE_SETTINGS`.
</details>

<details>
<summary><b>1.5.3</b> — AirPlay screen cleaned up</summary>

- The AirPlay screen no longer shows the old "For YouTube, open http://... on your phone" line (the TV appears in the YouTube cast list by itself).
</details>

<details>
<summary><b>1.5.2</b> — a proper "What's new" card in the update pop-up</summary>

- **Settings → System → Screen resolution**: shows what the screen is showing now, finds the biggest mode it supports by itself, lists all modes, and can ask for the best one automatically (for the launcher; the whole TV is changed in the TV's own Display settings).
- The update pop-up is now a card: app icon, "Version X is available", and a **What's new** panel with a blue tick for each change (bold title and grey text when a point is written as `Title: text`), then Update now / Later / Skip. Same card in AirPlay TV.
</details>

<details>
<summary><b>1.5.1</b> — the update pop-up shows what is new</summary>

- When an update is available, the pop-up now lists **what is new** (a short list taken from the GitHub release notes), in the launcher and in AirPlay TV. Write the release notes as a list of `- points`; the first six are shown.
</details>

<details>
<summary><b>1.5.0</b> — glass Control Center with Edit Tiles, animations, StandBy, glossy icons, new pop-ups, simpler AirPlay screen, YouTube cast</summary>

- **Control Center redesigned:** full-screen blur behind it, glass pill tiles with a white edge, solid white when selected. **Edit Tiles** (OK changes a tile's size, hold OK moves it, hold OK on *Done* resets). The Bluetooth tile lists your paired devices.
- **Animations** (Settings → Animations): four moving wallpapers (also shown first on the Wallpaper page), animation speed, panel and pop-up animations on or off, **StandBy** clock screen with a StandBy button in Control Center and an optional Android screensaver.
- **Glossy app icons** like the tvOS launcher (Settings → Appearance → App icon style). Choosing a picture wallpaper now turns the moving wallpaper off.
- **Pop-ups match the tvOS launcher:** the press-and-hold app menu (Open, Move tile, Hide from Home, Uninstall) is 220 wide, glass, placed beside the tile; lists and message pop-ups use the same solid card, 42-high rows and a white selected pill, with the same opening animation.
- **AirPlay screen simplified:** three big steps over a blurred copy of the home screen (also in AirPlay TV).
- **YouTube from iPhone:** the TV shows up in the YouTube app's cast list and opens its own YouTube app with the video; the phone controls it. Also answers the iPhone's newer pairing steps and shows the AirPlay screen instead of black when a phone sends only sound.
- **TV no longer disappears from the iPhone:** the receiver keeps the Wi-Fi chip awake, keeps the multicast permission, and announces again when the network comes back.
- AirPlay TV: switching AirPlay off in the app stops its background service.
</details>

<details>
<summary><b>1.4.9</b> — AirPlay: on/off, lock-screen fix, Fill the TV, Play/Pause, separate app, updates</summary>

- **AirPlay on/off** switch (Settings → AirPlay).
- **Phone locked, TV stuck:** the TV now notices when the phone goes quiet (about 10 seconds), closes the mirror screen and is ready to reconnect.
- **Fill the TV:** press OK while mirroring (or Settings → AirPlay → Mirror picture) to fill the screen for full-screen videos.
- **Play/Pause from the TV remote** is sent to the phone's player through AirPlay's remote channel (works with apps that answer it, for example Music).
- **New separate app: AirPlay TV** (`AirPlayTV.apk`), AirPlay only, runs in the background and starts with the TV.
- **AirPlay software update:** Settings → AirPlay → Software update (the launcher opens its own update page; AirPlay TV has its own updater with Production/Beta).
</details>

<details>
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
