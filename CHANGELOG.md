# Changelog

All notable changes are listed here. The project follows [Semantic Versioning](https://semver.org) and
[Keep a Changelog](https://keepachangelog.com).

## [Unreleased]

### Added
- **Partner unlock.** A partner (a "guardian", no permissions needed, any phone running Odysseus) can set a 6-digit PIN and send you one key. Onsite they type the PIN; from far away they send a 6-digit one-time code (works in any authenticator app or inside Odysseus) that works once.
- Guardian section in Settings and on the first screen: add someone, live code, add to an authenticator app, send the pairing link or a code, check your own PIN.
- Links on https://odysseus-apps.github.io open the app (App Links), with `odysseus://` and Share as fallbacks. Nothing acts on its own: pairing asks to confirm, a code link only fills the boxes.
- The PIN pad is scrambled each time and these screens cannot be captured.

### Changed
- "Untie early" asks whether the partner is here (PIN) or away (code) when a partner was added by key.

## [0.1.1] - 2026-12-02

### Changed
- Screenshots are now scanned as square tiles instead of squashed strips (fewer false alarms on landscape video). Detection thresholds are unchanged.
- Sites you allow are no longer scanned by the image check.

### Removed
- Test mode is no longer part of release builds.

## [0.1.0] - 2026-12-01

First public release.

### Added
- Tie for 15 minutes to 30 days; the tie ends by itself when its timer ends.
- Optional 6-digit partner PIN: set once, reused, changeable without the old PIN while untied, removable while untied.
- On-device image detection (explicit, optional revealing and borderline) with warnings, breathing pause and per-app pauses.
- Website protection in every browser: adult, gambling and social-media site lists; English, Arabic and Franco-Arab word lists; custom allow and block rules; private and incognito tab detection.
- Tamper protection: uninstalling, deactivating the device admin, turning off accessibility or changing Private DNS sends you back and locks Settings for a configurable time.
- Optional Private DNS guide with change detection.
- Block screens with quotes (English, Arabic, Islamic, imported, personal), a journal-app button and a breathing screen.
- English and Arabic interface with a language choice at first run and in Settings.
- About page, settings save feedback, home screen with session timer and paused apps.
- No network permission; settings encrypted with Tink and activity log in SQLCipher.

[0.1.1]: https://github.com/odysseus-apps/odysseus-android/releases/tag/v0.1.1
[0.1.0]: https://github.com/odysseus-apps/odysseus-android/releases/tag/v0.1.0
