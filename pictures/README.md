# pictures: downloadable wallpapers

Extra wallpapers that are not inside the app. **Settings → Home screen → Wallpaper → Get new wallpapers** downloads every file listed in [`index.json`](index.json) that the TV does not have yet.

> **Do not rename or move this folder or `index.json`.** Launchers already installed on TVs read exactly `main/pictures/index.json` on this repository.

## Add a wallpaper
1. Put a 1920x1080 JPEG here, named like `18-name.jpg`.
2. Add `{ "file": "18-name.jpg" }` to the `pictures` list in `index.json`.
3. Commit. TVs get it the next time someone presses *Get new wallpapers*.

The 17 wallpapers shipped inside the app are in `app/src/main/assets/wallpapers/`.
