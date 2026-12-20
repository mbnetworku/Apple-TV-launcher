# Contributing

Thank you for helping. Bug reports, ideas, translations of the docs and pull requests are all welcome.

## Report a bug or suggest something
Use [GitHub Issues](https://github.com/mbnetworku/Apple-TV-launcher/issues/new/choose). The bug form asks which app, its version, your TV box and what happened. **Never post passwords, Wi-Fi names, IP addresses or e-mail addresses.** A security problem goes through the private route in [SECURITY.md](SECURITY.md).

## Send a change
1. Fork the repository and make a branch.
2. Read [CLAUDE.md](../CLAUDE.md) (gotchas and rules) and [docs/TECHNICAL.md](../docs/TECHNICAL.md) (how it is built).
3. Build all three apps before you open the pull request:
   ```powershell
   gradle :app:assembleModernRelease :app:assembleLegacyRelease :airplay-app:assembleRelease
   ```
   Changes in `app/src/main/java/com/mb/airplay/` affect both the launcher and AirPlay TV.
4. Test on a real TV if you can. On boxes whose operator app deletes `adb install` apps, install through a file manager.
5. Open the pull request and say what changed and on which TV and Android version you tried it.

## Rules
- **No personal data in the repository:** no Wi-Fi names, IP addresses (use `<TV_IP>`), MAC addresses, e-mail addresses or local file paths.
- Write plain-language comments in code, and keep wording in the app and the docs simple.
- Keep the version of `airplay-app` equal to `app`.
- Update the docs that your change touches, and add a line to [CHANGELOG.md](../docs/CHANGELOG.md) when it is user-visible.
- Be kind: [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md).

## Licence
Your contribution is released under the project's licences: MIT for the launcher code, GPL-3.0 for anything that is part of the AirPlay receiver. See [NOTICE.md](../docs/NOTICE.md).
