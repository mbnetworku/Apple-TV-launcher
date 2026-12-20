# third_party: code from other projects

Native sources that the AirPlay receiver is built from. Nothing here is original to this project, apart from small changes noted below. The licences and where each part is used are listed in [NOTICE.md](../NOTICE.md).

| Folder | What it is | Upstream project | Licence |
|---|---|---|---|
| `rpiplay/` | AirPlay server core: pairing, mirroring and audio. Includes `renderers/fdk-aac/` (AAC-ELD decoder) | RPiPlay | GPL-3.0 (`rpiplay/LICENSE`) |
| `libplist/` | Reads and writes Apple property lists (the format AirPlay talks in) | libplist (libimobiledevice) | LGPL-2.1 (`libplist/COPYING.LESSER`) |

## Changes made here
- `rpiplay/` has been adapted for Android and JNI (the Java side is in `com.mb.airplay`). For example `raop.c` also routes `/pair-setup`, `/pair-verify` and `/fp-setup` in the plain-HTTP path. The git history of this folder shows every change.
- Both are built by [`app/src/main/cpp/CMakeLists.txt`](../app/src/main/cpp/CMakeLists.txt), which points here.

Because RPiPlay is GPL-3.0, a build that includes it follows GPL-3.0. GitHub's language statistics skip this folder (see `.gitattributes`).
