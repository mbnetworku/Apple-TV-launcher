# Launcher audit

What was tested on real TVs, what was found and what was fixed. This file has three parts:

1. **[Test log for 1.5.4](#test-log-for-154)**: the latest checks, with what was *not* checked.
2. **Audit results** (further down): the full audit of 1.2.68 and the fixes that followed.
3. **A blank checklist** (Steps 1 to 6): a template you can copy to check any version yourself. Result: ✅ works / 🐞 bug / 💡 upgrade idea. The cells are empty on purpose.

## Test log for 1.5.4

Checked on two TVs: an Android 12 operator box (Modern build) and an Android 8 box (Legacy build).

| Area | Result |
|---|---|
| Update pop-up card (light and dark), three buttons side by side | ✅ |
| In-app update, download and installer, on the Android 8 box | ✅ |
| Helper presses **Install** by itself (installer opened, install sent about one second later) | ✅ |
| Profiles: first-run set-up, picture grid, switcher, top-bar avatar, Control Center tile | ✅ both builds |
| Google account chooser lists the TV's accounts (nothing was picked or stored) | ✅ both builds |
| Sound effects drop-down; Android's click sound setting reads back as off after choosing Launcher tick or Off | ✅ both builds (not confirmed by ear) |
| Screen resolution page | ✅ Modern build |
| Update bell with red dot and the red dot on Settings → Software update (with a simulated waiting update) | ✅ Legacy build |
| Focus lock: arrow keys no longer move the screen behind a pop-up | ✅ (the first attempt broke the keyboard and was replaced) |
| "My photo" picture picker on a TV | ⬜ not checked |
| Profile rename and delete | ⬜ not checked |
| Bell after a genuine newer release (only a simulated update was tested) | ⬜ not checked |
| Helper switching itself back on after an update (`WRITE_SECURE_SETTINGS`) | ⬜ not checked (granted on the Modern box only after the test) |
| AirPlay TV app's new update card | ⬜ not checked |

## Step 1. Home screen
| Item | Result | Notes |
|---|---|---|
| Clock pill and gear (top right) | | |
| Dock row: moving left / right | | |
| Row below the dock: moving up / down | | |
| Big icon and name above the dock (Top Shelf) | | |
| OK opens an app, Home returns | | |
| Hold OK, then arrows: move an app | | |
| Menu key: Move / Hide / Uninstall / App info | | |
| Hidden apps: bring one back | | |
| Wallpaper shows and rotates | | |
| Mouse support | | |
| Look: no clipped or overlapping items | | |

## Step 2. Control Center
| Item | Result | Notes |
|---|---|---|
| Opens and closes (Back) | | |
| Power tile (do not press, check look only) | | |
| Wi-Fi tile and its on/off toggle | | |
| Bluetooth tile | | |
| Volume tile and panel | | |
| Network tile | | |
| Settings button | | |
| Date and time button | | |
| AirPlay settings shortcut | | |
| Input button (only if the box has inputs) | | |

## Step 3. Settings: main list and Network
| Item | Result | Notes |
|---|---|---|
| Main list: Network, Bluetooth, Home screen, Date and time, Sound, Storage and speed, System, AirPlay Receiver, Appearance | | |
| Network: Wi-Fi On/Off | | |
| Network: Turn on Location | | |
| Network: Scan for networks and the list | | |
| Network: connect to a network (password dialog) | | |
| Network: Connection details | | |
| Network: Other options | | |
| Bluetooth: On/Off, Allow access, Scan, paired devices | | |

## Step 4. Settings: Home screen, Wallpaper, Appearance
| Item | Result | Notes |
|---|---|---|
| Icon size picker | | |
| Favorite apps | | |
| Start-up input | | |
| Wallpaper: choose, Change every, Motion, Automatic slideshow | | |
| Appearance: Light mode | | |
| Appearance: Dark mode | | |
| Light and dark look on every screen | | |

## Step 5. Settings: Date and time, Sound, Storage and speed, System
| Item | Result | Notes |
|---|---|---|
| Clock 12 / 24 hour | | |
| Time zone | | |
| Set date and time | | |
| Sound effects, Audio output and volume | | |
| Storage page (all rows) | | |
| Speed boost: Free up memory now | | |
| Animations | | |
| System: Display, Apps, Language, Accessibility, About, All settings | | |
| AirPlay Receiver row | | |

## Step 6. Whole-launcher checks
| Item | Result | Notes |
|---|---|---|
| Back works the same way on every screen | | |
| Home key from every screen | | |
| Restart the TV: launcher comes back | | |
| Source / Input key | | |
| Speed on this 2 GB box (slow spots) | | |
| Crash log is clean after the whole run | | |

## Upgrade ideas
(empty: we add them as we go)

## Changes made
(empty: one line per change, with the version)

---
## Audit results (launcher 1.2.68 tested on the TV, fixes in 1.2.69)

Tested row by row with the remote keys: Home (both rows, Menu key, Move), top pill, Control Center (all tiles and buttons), Settings main list and all nine pages (Network, Bluetooth, Home screen, Appearance, Date and time, Sound, Storage and speed, System, AirPlay Receiver), the Light/Dark, Clock 12/24 and Sound effects toggles (each put back), the Icon size, Time zone, Start-up input and Wallpaper pickers, Speed boost, and every System row. Back and Home keys behave on every page. No crash from the launcher.

| # | Finding | Status |
|---|---|---|
| B1 | Top Shelf empty for apps without full-bleed icons (e.g. Accessibility) | Fixed 1.2.69 (plain icon shown) |
| B3 | System > Display and Apps opened a "Complete action using" chooser with duplicate entries | Fixed 1.2.69 (opens the screen directly) |
| B4 | "Do Not Disturb" tile only opened Display and sound | Fixed 1.2.69 (renamed "Sound settings") |
| B5 | Power Off tile did nothing (no shutdown screen on this firmware, app may not shut down) | Fixed 1.2.69: puts the TV to sleep through the "Apple TV Home Sleep" accessibility service. Needs the service switched on once. |
| B6 | Sleep Timer used an action that does nothing on this box | Fixed 1.2.69: now uses the same sleep service |
| B2 | Back from some system screens lands on an older system page first | Open, not reproduced after the fix of B3, to recheck |
| - | Animations row opens Developer options (needs WRITE_SECURE_SETTINGS to set directly) | By design; optional `pm grant` |
| - | Appearance, System and AirPlay rows share the generic gear icon | Polish idea |

## Upgrade ideas
- Power menu on the tile: Sleep, Restart (needs root or the service), Cancel.
- Per-page icons for Appearance, System and AirPlay rows.
- Sleep Timer warns when the sleep service is off.
- Optional `pm grant WRITE_SECURE_SETTINGS` to set animations and to switch the sleep service on without opening Accessibility.

## 1.2.70 / 1.2.71
- Holding OK on a remote now opens Move / Hide / Uninstall (before it went straight into move mode with no uninstall). While moving, the Menu key puts the app down and opens the same options.
- App names under tiles: dark shadow and a soft dark pill, placed on the bottom of the tile (the old spot was below the tile, off the screen on the lower rows). Not yet confirmed visually on the TV: the screenshots showed apps launching from stray key presses.
- 1.2.72 to 1.2.74: the lower rows were cut off at the bottom of the screen after pressing Home (the launcher kept "all apps" mode but the scroll was reset). The scroll now always follows the focused tile and keeps its name on screen. The name was hidden under the lifted tile; it now sits below the tile on a dark pill, as wide as the name needs. Checked on the TV for rows 2 and 3.
- 1.2.77 to 1.2.79 (matched to reference videos): app rows scroll so the selected row sits mid-screen with the glass top row still above; names left-aligned small text under the tile; wider row gaps; Control Center: clock header, pops in from the top-right, first tile says Ethernet when on cable and opens Network & Internet, TV Input button no longer a gamepad icon.
- 1.2.83: Settings > Software update (check now, automatic check On/Off, skipped version). Home screen shows an update pop-up (Update now / Later / Skip this version) at most every 6 hours when a newer release exists on GitHub; Update now downloads the APK and opens the system installer (the launcher needs "Install unknown apps" allowed once). Tested on the TV with a 1.2.1 test build against the v1.2.5 release; the actual install step was blocked by the unknown-apps setting, as expected.
- 1.3.0 / 1.3.1: AirPlay receiver merged into the launcher (one app, package com.mb.airplay + native code under app/src/main/cpp, rpiplay/ and libplist/ at the repo root). AirPlayHost keeps it running while the launcher lives and opens the mirror screen when a phone connects. The separate AirPlay Receiver app is gone (uninstalled from the TV). No "Windows sharing". Low-latency decoder and audio settings. minSdk is now 21. Licence note: the receiver is built on RPiPlay (GPL-3.0), libplist (LGPL) and fdk-aac, so a release of this combined app has to follow GPL-3.0.

## 1.5.0
Checked on the Android 12 TV box with screenshots (nothing here was only assumed unless it says not checked).
- ✅ Control Center: glass look and blur, Wi-Fi tile and its pop-up, Edit Tiles (OK resized a tile), StandBy tile and screen.
- ✅ Settings → Animations (all rows open), animated wallpaper Aurora and Nebula (moves, survives opening Settings and coming back), picture wallpaper replaces it.
- ✅ Glossy icons, the app menu (measured 440 px wide on a 1920 px screen), list and message pop-ups, AirPlay screen over the blurred home screen.
- ✅ AirPlay screen mirroring at 50 to 60 frames per second with no dropped frames; DIAL: the iPhone found the TV, started YouTube on it and the TV's YouTube app played the right video; phone control confirmed by the user after the "running" state fix.
- ⚠️ Not checked: moving a tile in Edit Tiles, the Bluetooth device list, the other three animated scenes, StandBy as the Android screensaver, AirPlay TV (standalone) with an iPhone after this version, light theme of the new pop-ups.
- 🐞 Known: YouTube's own AirPlay button cannot play video on this receiver (AirPlay 2 video). Use its cast icon.
