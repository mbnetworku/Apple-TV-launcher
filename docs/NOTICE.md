# Third-party code and licences

Apple TV Home is MIT-licensed (see [LICENSE](../LICENSE)) **until version 1.2.x**. From version **1.3.0** it contains the AirPlay receiver below, so a build that includes it is distributed under the **GNU General Public License v3.0**.

| Part | Where | Licence |
|---|---|---|
| RPiPlay (AirPlay server core: pairing, mirroring, audio) | `third_party/rpiplay/` | GPL-3.0 (`third_party/rpiplay/LICENSE`) |
| libplist (reads and writes Apple property lists) | `third_party/libplist/` | LGPL-2.1 (`third_party/libplist/COPYING.LESSER`) |
| fdk-aac (AAC-ELD audio decoder, bundled with RPiPlay) | `third_party/rpiplay/renderers/fdk-aac/` | Fraunhofer FDK AAC licence (`third_party/rpiplay/renderers/fdk-aac/NOTICE`) |
| OpenSSL 1.1.1 for Android | Gradle dependency | OpenSSL / SSLeay licence |
| AndroidX Media3 (player for videos cast from an iPhone) | Gradle dependency | Apache-2.0 |

If you publish a build, include this file and offer the source code, as the GPL requires. The repository is that source.
