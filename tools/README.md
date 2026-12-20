# tools

| File | What it does |
|---|---|
| [`Setup-New-Box.ps1`](Setup-New-Box.ps1) | PowerShell script that sets up a **rooted Android 5+** TV box in one command: connects with adb, backs up the package lists and writes an undo script, builds and installs the launcher and VolumeBar, and makes the launcher the only Home app (it checks the result and undoes it if it fails). Options: `-Debloat`, `-HideStatusBar`, `-SkipBuild` |

```powershell
powershell -ExecutionPolicy Bypass -File tools\Setup-New-Box.ps1 -TvIp <TV_IP>
```

Step by step explanation: [docs/SETUP-NEW-BOX.md](../docs/SETUP-NEW-BOX.md). Boxes without root (for example Android 12 operator boxes) use [docs/SETUP-ANDROID-12-TV-BOX.md](../docs/SETUP-ANDROID-12-TV-BOX.md) instead.
