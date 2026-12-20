# Set up an Android 12 TV box with Apple TV Home (step by step)

This guide is for a box like the one used to build version 1.3: an Android 12 TV box (example: `JAWWY-TV-2.0`, 2 GB RAM, 32-bit ARM, **not rooted**, from a TV operator). It lists every step in order, what to check after each one, and what to do when something goes wrong. Replace `<TV_IP>` with your box's address. No personal data belongs in this file.

The older guide [SETUP-NEW-BOX.md](SETUP-NEW-BOX.md) is for a rooted Android 5 box with a one-command script. Use this one when the box has no root.

## What you end up with
- Apple TV Home as the Home screen, with Control Center, Settings, updates and light/dark themes.
- **AirPlay built in** (version 1.3.0 and newer): iPhones and Macs see your TV as "AirPlay TV" without any extra app.
- A working Power Off / Sleep button and Sleep Timer.
- Optional: fewer unused system apps (all reversible).

## Step 0. What you need
| On the PC | On the TV box |
|---|---|
| Windows, macOS or Linux | Android 5.0 or newer (Android 12 for this guide) |
| `adb` (Android platform-tools) | Same network as the PC (cable is best) |
| Only to build yourself: JDK 17, Android SDK platform 34 and build-tools 34.0.0, NDK 26.1, CMake 3.22.1, Gradle 8.7 | A file manager app (for example File Manager+ from the Play Store) |

No PC? Install the APK from the repository's Releases page with the Downloader app, then skip to Step 6.

## Step 1. Turn on debugging on the box
1. Settings > Device Preferences > About: press OK on **Build** seven times.
2. Settings > Device Preferences > Developer options: turn on **USB debugging** (some boxes call it ADB or Network debugging).
3. Find the box's address: Settings > Network (the router's device list also shows it). Write it down. **It can change after a restart.**
4. Network ADB has no password. Anyone on your network can control the box while it is on. You switch it off again in Step 11.

## Step 2. Connect from the PC
```powershell
adb connect <TV_IP>:5555
adb devices                                   # the box must say "device", not "unauthorized"
adb shell getprop ro.build.version.release    # Android version
adb shell getprop ro.product.cpu.abilist      # armeabi-v7a means 32-bit
```
Accept the "Allow USB debugging?" prompt on the TV and tick **Always allow**. If it says `device offline`, wake the TV and run `adb disconnect` then `adb connect` again.

## Step 3. Back up the list of apps (so you can always undo)
```powershell
mkdir box-backup
adb shell pm list packages -f > box-backup\packages.txt
adb shell pm list packages -d > box-backup\disabled-before.txt
adb shell pm list packages -3 > box-backup\user-apps.txt
```
Keep this folder outside the repository.

## Step 4. Know the operator watchdog (important on operator boxes)
Boxes from a TV operator can ship a watchdog app (on the first box: `com.irdeto.appwatch`). It can **remove apps that were installed with plain `adb install`**. Two rules follow:
- **Install apps through a file manager and the system installer** (Step 5), not with `adb install`. Apps installed that way stay.
- If you switched the watchdog off (suspended it), Android shows "App isn't available. This is managed by Shell" when something tries to open it. That is expected. Do not open it and do not turn it back on; hide its tile instead (hold OK on the tile, choose Hide).

## Step 5. Install the launcher
1. Get the APK: download it from the repository's Releases page, or build it yourself (see "Build" in the README: `gradle assembleModernRelease`).
2. Copy it to the box's Download folder. Use a Windows-style path on Windows:
   ```powershell
   adb push Apple-TV-Home.apk /sdcard/Download/AppleTVHome.apk
   ```
3. On the TV open the file manager, go to **Download**, select the APK, press **Update** or **Install**. Read the dialog before pressing OK: the highlighted button is the one OK will press.
4. Allow "Install unknown apps" for the file manager if Android asks.
5. Check: `adb shell dumpsys package com.mb.appletvlauncher | findstr versionName`

Use the **modern** build on Android 8 and newer, the **legacy** build only if Wi-Fi scanning returns an empty list on an Android 8 TV firmware.

## Step 6. Make it the Home screen
Try in this order, and check after each one by pressing the Home button:
1. `adb shell cmd package set-home-activity com.mb.appletvlauncher/com.mb.tvlauncher.MainActivity`
2. Press Home on the remote. If Android asks which Home app to use, choose **Apple TV Home** and **Always**.
3. Last resort (reversible): disable the stock launcher, one at a time, only after Apple TV Home is installed:
   ```powershell
   adb shell pm list packages launcher
   adb shell pm disable-user --user 0 <stock.launcher.package>
   ```
   Undo with `adb shell pm enable <stock.launcher.package>`.

Never disable the only Home app before the new one is installed and checked.

## Step 7. Allow what the launcher needs (one time)
| Feature | Where to allow it | Command (optional shortcut) |
|---|---|---|
| **Power Off / Sleep Timer** (puts the TV to sleep) | Settings > Accessibility > "Apple TV Home Sleep" > On | `adb shell settings put secure enabled_accessibility_services com.mb.appletvlauncher/com.mb.tvlauncher.PowerService` (this replaces any other enabled service; read the old value first with `settings get secure enabled_accessibility_services` and keep it in the list) |
| **AirPlay question over any app** ("Allow this device?") | Launcher Settings > AirPlay > "Pop-up over other apps" > allow Apple TV Home | `adb shell appops set com.mb.appletvlauncher SYSTEM_ALERT_WINDOW allow` |
| **Software update** (download and install a new version) | The first time, Android asks to allow "Install unknown apps" for Apple TV Home | none |
| **Speed boost animations** (optional) | none in the UI | `adb shell pm grant com.mb.appletvlauncher android.permission.WRITE_SECURE_SETTINGS` |

Turn these on only if you want the feature. Each one can be switched off again in the same place.

## Step 8. AirPlay (built in)
1. There is **no separate AirPlay app**. Do not install `com.mb.airplayreceiver` (the old standalone receiver); it would fight the built-in one for the same name.
2. On the TV: Settings > AirPlay. Set the name (default "AirPlay TV"), an optional password, and whether the TV asks before a device connects.
3. On the iPhone or Mac (same network): Control Center > Screen Mirroring > "AirPlay TV".
4. The first time, the TV shows "Allow screen mirroring?" with Allow, Always allow and Deny. With Step 7 done this appears over any app.
5. For YouTube links the AirPlay screen shows a web address to open on the phone.

**Test list:** home screen is showing and you connect (picture must appear, not black); an app is open and you connect (the question must pop up); mirror, then press Back on the TV (back to home); cast a video from Safari or Photos.

If the picture is black when you connect from the home screen, update to 1.3.6 or newer.

## Step 9. Tidy up the box (optional, reversible)
Use `pm disable-user`, never `pm uninstall` for system apps, so everything can be undone:
```powershell
adb shell pm disable-user --user 0 <package>      # turn off
adb shell pm enable <package>                      # turn back on
```
Good candidates are demo wallpapers, screensavers, sound recorder, feedback and the like. **Never** disable: the TV and remote services of the chip maker (`com.droidlogic.*` core on Amlogic boxes), Play Store, Play Services, Settings, SystemUI and the keyboard. Never open an app called "factory" or "fac menu". Check the list you made in Step 3 before and after.

## Step 10. Keep it up to date
- Settings > **Software update** shows the installed version, checks GitHub for a newer release, and has an automatic check (every 6 hours at most). A pop-up offers **Update now**, **Later** or **Skip this version**.
- Raise `versionCode` and `versionName` before every release you build yourself, or the box refuses the update.
- An update must be signed with the same key as the installed app, or Android refuses it. If you change keys, uninstall first.

## Step 11. Lock it down when you are done
1. Turn **Network (ADB) debugging** off in Developer options (and USB debugging if you no longer need it).
2. Restart the box.
3. Check from the PC that the port is closed: `Test-NetConnection <TV_IP> -Port 5555` must fail.

## Troubleshooting
| Problem | Cause and fix |
|---|---|
| `adb: device not found` / no ping | The box is asleep, off, or got a new address. Wake it, read the new address in Settings > Network, `adb connect` again. |
| "App isn't available ... managed by Shell" | You opened an app that was suspended on purpose (usually the operator watchdog). Press OK. Hide its tile. |
| An app you installed with `adb install` disappeared | The operator watchdog removed it. Install through the file manager (Step 5). |
| `INSTALL_FAILED_VERSION_DOWNGRADE` | The APK is older than the installed one. Raise `versionCode`. |
| `INSTALL_FAILED_UPDATE_INCOMPATIBLE` | Different signing key. Uninstall the old build first. |
| iPhone does not list "AirPlay TV" | The launcher is not running, the iPhone is on another network or guest Wi-Fi, or an old standalone AirPlay app is installed. Check Step 8. |
| Black picture while mirroring | Update to launcher 1.3.6 or newer. |
| Power Off does nothing | Turn on "Apple TV Home Sleep" in Accessibility (Step 7). |
| Top bar missing | Settings > Status bar must not be "Hidden". |
| A key press opened the wrong thing during ADB testing | Scripted OK presses act on whatever is highlighted. Look at a screenshot (`adb exec-out screencap -p > shot.png`) before pressing OK, especially in installers and purchase screens. |

## Undo everything
1. Apps you disabled: `adb shell pm enable <package>` (the list from Step 3 shows the original state).
2. Back to the stock Home: `adb shell pm enable <stock launcher>`, then uninstall Apple TV Home or choose the stock launcher as Home.
3. Accessibility service: Settings > Accessibility > "Apple TV Home Sleep" > Off. Overlay: `adb shell appops set com.mb.appletvlauncher SYSTEM_ALERT_WINDOW deny`.
