# Changelog

Every release of Apple TV Home and AirPlay TV, newest first. Downloads are on the [Releases](https://github.com/mbnetworku/Apple-TV-launcher/releases) page. Version numbers are the same for the launcher (Modern and Legacy) and AirPlay TV.

<details open>
<summary><b>1.5.7</b> — more apps: download our other apps, or remove them</summary>

- **More apps** (Settings → More apps): our other free apps, YouTV Plus, File Manager Plus, Music Player and AirPlay TV. Press one to download it. If you have it already, you can open, update or uninstall it there. Android always asks you first. AirPlay TV has the same list in its own settings.
- **Settings:** the cursor stays on its row. It could jump down by itself when the free storage changed.
- **Android 12:** the "App isn't available" message that some TV boxes show at start-up closes by itself again (with the Accessibility helper on).
- **G10 Bluetooth remote:** connects by itself (Settings → Bluetooth). Only on the TV box model it was made for, and only when no other remote is connected.
</details>

<details>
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
- **Glossy app icons** like the reference launcher (Settings → Appearance → App icon style). Choosing a picture wallpaper now turns the moving wallpaper off.
- **Pop-ups match the reference launcher:** the press-and-hold app menu (Open, Move tile, Hide from Home, Uninstall) is 220 wide, glass, placed beside the tile; lists and message pop-ups use the same solid card, 42-high rows and a white selected pill, with the same opening animation.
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
- **Developer Mode app redesigned** (reference look: live three-step checklist, one big button, a tip when nothing happens) and now part of this repository.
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
- **1.3.15** Spotlight search. **1.3.14** TV-style Settings rows.
- **1.3.13** Layout scales from the real screen size (720p–4K). **1.3.12** The installer's *Open* button works. **1.3.11** Closes the "App isn't available" box.
- **1.3.10** Customisable Control Center. **1.3.9** 12 new wallpapers and *Get new wallpapers*.
- **1.3.0–1.3.7** Built-in AirPlay receiver, Software update, Power Off and Sleep Timer through the accessibility service, reference icons and Top Shelf, Android 12 setup guide, black-screen mirroring fix.
</details>

<details>
<summary>1.2.x and older</summary>

Older versions are on the [Releases](https://github.com/mbnetworku/Apple-TV-launcher/releases) page. Highlights: Input button and Source key (1.1), Storage and Network pages (1.2.0), tick sounds, time zone display (1.2.3), wallpaper settings (1.2.5).
</details>
