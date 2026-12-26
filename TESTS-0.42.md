# Nodi 0.42 Verification Report

## 1. Privacy Policy Integration & Evergreen Audit

- Verified canonical URL `https://www.jaberit.com/p/privacy-policy-complete-user-guide-nodi.html` across:
  - **Android (`0.42`):** *Settings → Privacy & Data → Privacy policy & user guide*, *Sign in / Create account*, and *Account & Cloud → Session*.
  - **Windows (`0.42`):** *Help → Privacy Policy & User Guide*, *About NodiDM*, Windows Installed Apps `HelpLink`, Setup Wizard license box, and post-install `Connect.html`.
  - **Extensions (`0.42` — Chrome, Edge, Firefox):** `manifest.json` (`homepage_url`), `popup.html`, and `about.html`.
- Verified **zero hardcoded version numbers** in `PRIVACY.md` and `docs/privacy.html` so future version updates never require editing the hosted Privacy Policy.

## 2. Official Store Compliance & Automated Suites

- **Android (`versionCode=42`, `versionName=0.42`):**
  - Standard GitHub build (`Nodi-Browser-0.42.apk`): verified `zipalign`, official signing certificate (`0d530fd1b95500d38eec171012c6c30096bd6a8b266d875165a2fa85ccbfa69c`), **51/51** Robolectric/JUnit UI tests (`test-ui.ps1`), and `player-sources.cjs`.
  - Google Play Store build (`-PlayStore`): verified `targetSdkVersion='35'`, removal of `REQUEST_INSTALL_PACKAGES`, `UpdateJob`, and `UpdateFile`, and automatic hiding of external self-update UI in `SettingsPanel`.
- **Windows (`0.42.0.0`):**
  - Verified `NodiDM.exe`, `NodiDM-Host.exe`, `NodiDM-Setup-0.42.exe` (FFmpeg 9.0.2 Opus-to-MP4 mux check + 31 embedded payload entries + UAC manifest), `NodiDM-Windows-0.42.zip` + `384`-byte `RSA-3072` `.sig`, and **7/7** `EngineTest` multi-segment acceptance tests.
- **Browser Extensions (`0.42`):**
  - `npx web-ext lint --source-dir Firefox_Extensions/src` passed with **0 errors, 0 warnings, 0 notices**.
  - Store-submission packages (`Chrome Web Store`, `Edge Add-ons`, `Firefox AMO`) verified with clean Manifest V3 structure and policy-compliant domain exclusions.
