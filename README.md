<div align="center">

<img src="docs/images/logo.svg" width="128" alt="Odysseus logo">

# Odysseus

**Tie yourself to the mast.**<br>
Private, offline self-control for your Android phone.

[English](README.md) · [العربية](README.ar.md)

[<img src="docs/images/download-en.svg" width="300" alt="Get it on GitHub: Download APK">](https://github.com/odysseus-apps/odysseus-android/releases/latest/download/odysseus.apk)

[![License: GPL v3](https://img.shields.io/badge/license-GPL--3.0-blue.svg)](LICENSE)
![Android 11+](https://img.shields.io/badge/Android-11%2B-3DDC84.svg)
![No internet permission](https://img.shields.io/badge/internet-no%20permission-success.svg)
![Version](https://img.shields.io/badge/version-0.1.0-lightgrey.svg)

</div>

---

Odysseus asked his crew to tie him to the mast so that he could hear the Sirens and still sail home.
A tie you choose while you are calm is not a cage. It frees you from bargaining with every urge.

Odysseus is that tie for your phone. You decide the rules once, then tie yourself for a set time.
Until the timer ends, nothing in the phone, including you at 2 a.m., can quietly undo your decision.

It is built to be **stigma-free** (the app never names what it protects you from) and **private** (it has no internet permission at all).

## Download

| | |
|---|---|
| **Latest release** | [**Download Odysseus (APK)**](https://github.com/odysseus-apps/odysseus-android/releases/latest/download/odysseus.apk) |
| Requirements | Android 11 or newer |

Install the APK, open Odysseus, and follow the short setup. Android asks you to turn on two permissions:
**Accessibility** (so Odysseus can see the screen on this phone) and **Device admin** (so it cannot be uninstalled while you are tied).
On Android 13 and later you may first need **App info → ⋮ → Allow restricted settings** because the APK is installed outside a store.

## If Android blocks or warns about the install

<div align="center"><img src="docs/images/playprotect-en.svg" alt="Steps: open Google Play, tap Play Protect, turn off scanning, install, turn it back on" width="100%"></div>

**Why it happens.** Google Play Protect scans apps that do not come from Google Play. Odysseus is installed from GitHub, and it asks for two sensitive
permissions (**Accessibility** and **Device admin**), which are exactly what Play Protect is cautious about. So it may say *"Blocked by Play Protect"* or refuse to install.
It does not mean the app was found to be harmful.

**First, try without turning anything off.** On the warning, tap **More details → Install anyway**.

**If there is no such option:**
1. Open **Google Play**.
2. Tap your **profile picture**.
3. Tap **Play Protect**.
4. Tap the **gear**.
5. Turn off **Scan apps with Play Protect**.
6. **Install Odysseus.**
7. Open **Google Play** again.
8. Tap your **profile picture**.
9. Tap **Play Protect**.
10. Tap the **gear**.
11. **Turn the scan back on.** Do not skip this step.

On some Samsung phones the same block comes from **Auto Blocker** (Settings → Security and privacy → Auto Blocker). Use the same idea: turn it off, install, turn it back on.

**Is it dangerous?** Only a little, and only for a few minutes. While the scan is off, Play Protect does not check the apps you install, so the risk is installing something harmful in that window.
To keep it safe:
- Download only from this repository's [Releases page]({R}/releases/latest) and check that the file's SHA-256 matches the one shown there.
- Install nothing else while the scan is off, and turn it back on as soon as Odysseus is installed. Do not leave it off.
- The source code is public, and Odysseus itself has no internet permission, so it cannot send anything out of your phone.

## Screenshots

<table>
<tr>
<td align="center"><img src="docs/images/01-tour.png" width="200"><br><sub>First-run tour</sub></td>
<td align="center"><img src="docs/images/02-home-tied.png" width="200"><br><sub>Tied, with the session timer</sub></td>
<td align="center"><img src="docs/images/03-home-untied.png" width="200"><br><sub>Untied</sub></td>
<td align="center"><img src="docs/images/07-untie-pin.png" width="200"><br><sub>Partner PIN to untie early</sub></td>
</tr>
<tr>
<td align="center"><img src="docs/images/04-warning.png" width="200"><br><sub>Warning with a breathing pause</sub></td>
<td align="center"><img src="docs/images/05-app-paused.png" width="200"><br><sub>App paused for a set time</sub></td>
<td align="center"><img src="docs/images/06-settings-locked.png" width="200"><br><sub>Settings locked after a tamper attempt</sub></td>
<td align="center"><img src="docs/images/08-settings.png" width="200"><br><sub>Settings</sub></td>
</tr>
</table>

The interface is available in **English and Arabic** (right-to-left). See the [Arabic README](README.ar.md) for the Arabic screens.

## What it does

**Commitment**
- **Tie for a time you choose** (15 minutes to 30 days). The timer starts at once and the tie ends by itself when it runs out.
- **Optional partner PIN.** Someone you trust can untie you early with a 6-digit PIN. Set it once, reuse it for every tie.
  Leave it empty and nobody can untie you: you wait for the timer. While you are tied, the PIN cannot be removed.
- **No carry-over.** Penalties from one session never leak into the next. Untying clears everything.

**Detection, all on the device**
- An image classifier checks the screen for explicit content, and optionally revealing or borderline content.
  Frames are processed in memory and never saved or sent anywhere.
- **Allowed sites are not scanned.** A site you allow is skipped by the image check as well as by the website and word checks.
- **Websites in every browser.** Odysseus reads the address bar, so it works with Chrome, Firefox, Brave, Cromite and other browsers
  without a per-browser list. It blocks by **website lists** (adult, gambling, social media), **word lists** (English, Arabic, Franco-Arab) and your own allow and block rules.
- **Private and incognito tabs** are detected and warned about.
- **Hidden screens.** Apps that forbid screenshots get a short countdown, then a pause.
- **Private DNS (optional).** Set a family-filter Private DNS in your phone's Settings. Odysseus remembers the hostname and treats any attempt to change it as tampering.

**Response**
- **Warnings, then a per-app pause.** You choose how many warnings, and how long an app is paused.
- **Blocked apps** stay closed while you are tied. **Never-scan apps** (for example banking apps) are left alone.
- **Tamper protection.** Trying to uninstall Odysseus, deactivate its device admin, turn off its accessibility service or change Private DNS
  sends you back and **locks Settings** for the time you chose, never longer than the time left in the tie.
- **A journal button** on every block screen opens the notes or journal app you picked.

**Support**
- Block screens show a short quote chosen for the moment. Collections: English, Arabic, Islamic, imported (CSV or TXT) and your own words.
  Themes: hope, striving and awe.
- A breathing screen for when an urge peaks.

## Privacy and safety

- **No internet permission.** The APK requests none. `tools/verify_offline.sh` checks this on every build.
- **No account, no analytics, no ads.**
- Settings are encrypted on the device (AES-256-GCM through Tink) and the activity log uses SQLCipher.
- Odysseus only stores what it needs to enforce your choices, and only on this phone.

## Build from source

Requirements: JDK 17 and the Android SDK (API 35).

```bash
git clone https://github.com/odysseus-apps/odysseus-android.git && cd odysseus-android

# 1. Build the on-device classifier once (about 12 MB, not committed)
python3 -m venv .venv && .venv/bin/pip install "tensorflow-cpu==2.17.*" tf_keras
.venv/bin/python -I tools/convert_model.py /tmp/odysseus-model app/src/main/assets/nsfw_mobilenet_v2_224.tflite

# 2. Build, test, and check that the APK asks for no network permission
tools/gw :app:assembleDebug
tools/gw test
tools/verify_offline.sh app/build/outputs/apk/debug/app-debug.apk
```

Without the classifier file the app still runs: website, tamper and app protection keep working and image detection reports itself unavailable.
Set `ODYSSEUS_GRADLE_HOME` if you want Gradle's cache on another drive.

**Layout**

| Layer | Modules |
|---|---|
| core | `model`, `designsystem` |
| domain (pure Kotlin, JVM tests) | `policy`, `commitment`, `detection`, `webfilter`, `tamper`, `enforcement`, `support`, `activity`, `runtime` |
| platform (Android adapters) | `storage`, `device`, `ml`, `capture`, `overlay`, `monitor` |
| feature (Compose) | `setup`, `home`, `unlock`, `intervention` |
| app | wiring (Hilt), navigation, shipped data |

More: [`docs/GLOSSARY.md`](docs/GLOSSARY.md), [`docs/LOG.md`](docs/LOG.md), [`CHANGELOG.md`](CHANGELOG.md).
Release signing and screenshots are scripted: `tools/readme_screenshots.sh` renders the screens above without a device.

## Releases and versioning

Odysseus follows [Semantic Versioning](https://semver.org). Each release is a git tag (`v0.1.0`) with a signed APK and its checksum on the
[Releases](https://github.com/odysseus-apps/odysseus-android/releases) page. Changes are listed in [`CHANGELOG.md`](CHANGELOG.md).

## Contributing

Issues and pull requests are welcome. Please keep the core promises: no network permission, no wording that names the content
the app protects against, and tests for domain logic. Run `tools/gw test` before opening a pull request.

## License

Odysseus is free software, licensed under the **GNU General Public License v3.0**. See [LICENSE](LICENSE).
Third-party software, data and fonts, and their licenses, are listed in [NOTICE.md](NOTICE.md).

## Acknowledgements

The guard-rule file format is inspired by the rule syntax of [Curbox](https://github.com/curbox-app/curbox-android), a free and open-source
app and website blocker (GPL-3.0). Odysseus does not include Curbox code; its parser and rules are written from scratch.
Everything else it builds on is credited in [NOTICE.md](NOTICE.md).
