# VolumeBar

A tiny separate app (`com.mb.volumebar`, version 1.1) that puts a volume control into the notification area: a level bar with a minus and a plus button. Nothing is drawn over other apps, and it has no internet access. It starts with the TV and from its own launcher tile.

| Path | What is in it |
|---|---|
| `app/src/main/java/com/mb/volumebar/` | `VolumeService` (foreground service and notification), `BootReceiver`, `LaunchActivity` |
| `app/src/main/res/` | Notification layout, icons, banner |

This folder is its own Gradle project (it has its own `settings.gradle.kts`):

```powershell
cd VolumeBar
gradle assembleDebug    # app/build/outputs/apk/debug/app-debug.apk
```

Start it once after installing: `adb shell am start -n com.mb.volumebar/.LaunchActivity`. It is installed by [`tools/Setup-New-Box.ps1`](../tools/Setup-New-Box.ps1) together with the launcher.
