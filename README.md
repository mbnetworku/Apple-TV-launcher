<div align="center">

<img src="docs/screenshots/home.jpg" width="100%" alt="Apple TV Home on a TV box">

# Apple TV Home

**Make your Android TV box look and feel like an Apple TV.**
No ads. No account. No tracking.

[![Latest release](https://img.shields.io/github/v/release/mbnetworku/Apple-TV-launcher?label=latest&color=0A84FF)](https://github.com/mbnetworku/Apple-TV-launcher/releases/latest)
![Android 5 and newer](https://img.shields.io/badge/Android-5%20%E2%86%92%2014-3DDC84)
![Licence](https://img.shields.io/badge/licence-MIT%20%2B%20GPL--3.0%20(AirPlay)-lightgrey)

### [📖 Read the full user guide](docs/USER-GUIDE.md)  ·  [🆕 Changelog](docs/CHANGELOG.md)  ·  [🐞 Report a bug](https://github.com/mbnetworku/Apple-TV-launcher/issues/new?template=bug_report.yml)

</div>

---

## What is it?

Most TV boxes come with a busy home screen full of ads. **Apple TV Home replaces it** with a calm one: your apps in a frosted dock, a slow moving wallpaper, and everything you need one button away. It also turns your TV into an **AirPlay screen**, so you can show your iPhone, iPad or Mac on it.

You don't need a computer or any technical knowledge. If you can install an app, you can install this.

## Get it (3 steps, on the TV)

1. Install the free **Downloader** app from the [Play Store](https://play.google.com/store/apps/details?id=com.esaba.downloader).
2. Open it and type the code for your box.
3. Press **Install**, then press Home and choose **Apple TV Home → Always**.

<div align="center">

| Your box | Code | Link |
|---|:---:|---|
| **Android 10 or newer** (most boxes) | **`4762958`** | [aftv.news/4762958](https://aftv.news/4762958) |
| **Android 5 to 9** (older boxes) | **`1004013`** | [aftv.news/1004013](https://aftv.news/1004013) |
| **Only AirPlay**, keep your own home screen | **`9658857`** | [aftv.news/9658857](https://aftv.news/9658857) |

</div>

Not sure which Android you have? Try the first code. If the installer says "older SDK", use the second.
Prefer links? [Modern](https://github.com/mbnetworku/Apple-TV-launcher/releases/latest/download/AppleTVHome.apk) · [Legacy](https://github.com/mbnetworku/Apple-TV-launcher/releases/latest/download/AppleTVHome-Legacy.apk) · [AirPlay TV](https://github.com/mbnetworku/Apple-TV-launcher/releases/latest/download/AirPlayTV.apk) · [all releases](https://github.com/mbnetworku/Apple-TV-launcher/releases)

## What you get

- 🏠 **A calm home screen:** frosted dock, all apps on **Down**, 17 moving wallpapers, light or dark.
- 🎛️ **Control Center:** Power Off, Wi-Fi, sound, Bluetooth, Sleep Timer, search, AirPlay and more. Make each tile round, wide or big.
- 👪 **Profiles:** each person gets their own home screen, picture and colour. Optional link to a Google account already on the TV (the launcher never sees a password).
- 📺 **AirPlay built in:** mirror an iPhone, iPad or Mac, cast videos, and cast YouTube.
- 🔔 **Updates that install themselves:** a bell shows when a new version is ready, with a "What's new" list.
- 🔍 **Search, recent apps, StandBy clock, storage and app manager**, and more.

<p align="center">
  <img src="docs/screenshots/all-apps.jpg" width="48%" alt="All apps">
  <img src="docs/screenshots/control-center-settings.jpg" width="48%" alt="Control Center">
</p>

## After installing (2 minutes)

- Turn on the helper: **Settings → Accessibility → Apple TV Home Sleep → On**. It makes Power Off and the Sleep Timer work, and presses **Install** for you when you update.
- For AirPlay pop-ups over other apps: **Settings → Apps → Apple TV Home → Display over other apps → Allow**.

The [full guide](docs/USER-GUIDE.md#first-time-checklist) has the complete checklist.

## Show your iPhone on the TV

1. Put the phone and the TV on the same Wi-Fi.
2. On the iPhone open **Control Center → Screen Mirroring** and pick **AirPlay TV**.
3. Press **OK** on the TV when it asks "Allow this device?".

To cast YouTube, tap the **cast icon** inside the YouTube app. Netflix and other copy-protected video can't be mirrored by any unofficial receiver.

## Your privacy

No ads, no account, no analytics, no servers of our own. The app only talks to GitHub (to look for updates and wallpapers) and, if you use the YouTube lookup, to YouTube for a title. AirPlay stays on your own network. Every request and every permission is listed with its reason in the [privacy section](docs/USER-GUIDE.md#privacy-and-permissions).

## Need help?

- Something not working? See [Troubleshooting](docs/USER-GUIDE.md#troubleshooting).
- Found a bug or have an idea? **[Report a bug](https://github.com/mbnetworku/Apple-TV-launcher/issues/new?template=bug_report.yml)** · **[Suggest an idea](https://github.com/mbnetworku/Apple-TV-launcher/issues/new?template=feature_request.yml)**. Please leave out passwords, Wi-Fi names and IP addresses.

## More

| | |
|---|---|
| 📖 [Full user guide](docs/USER-GUIDE.md) | Every feature, every setting, remote shortcuts, profiles, AirPlay, updates, permissions |
| 🆕 [Changelog](docs/CHANGELOG.md) | What is new in each version |
| 🛠️ [Technical guide](docs/TECHNICAL.md) | Architecture, building from source, releases (for developers) |
| 🤝 [Contributing](.github/CONTRIBUTING.md) · [Security](.github/SECURITY.md) · [Code of conduct](.github/CODE_OF_CONDUCT.md) | |

## Licence

The launcher's own code is [MIT](LICENSE). The AirPlay receiver is built on RPiPlay (GPL-3.0), libplist and fdk-aac, so a build that includes it follows **GPL-3.0**. Details in [docs/NOTICE.md](docs/NOTICE.md).

*Apple, Apple TV, AirPlay and tvOS are trademarks of Apple Inc. This is an independent project and is not affiliated with or endorsed by Apple.*
