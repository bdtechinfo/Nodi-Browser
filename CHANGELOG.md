# Changelog

## 0.42 · Official Privacy Policy Integration & Store-Compliance Readiness

- **Privacy Policy & Evergreen Visual Guide (`jaberit.com`):**
  - Integrated canonical Privacy Policy & Complete User Guide URL (`https://www.jaberit.com/p/privacy-policy-complete-user-guide-nodi.html`) directly inside **Nodi Browser Android** (*Settings → Privacy & Data*, *Sign in / Create account*, and *Account & Cloud*), **NodiDM Windows** (*Help* menu, *About NodiDM*, Windows Installed Apps `HelpLink`, and post-install `Connect.html`), and **Chrome, Edge & Firefox Extensions** (`manifest.json` `homepage_url`, `popup.html`, and `about.html`).
  - Made `PRIVACY.md` and `docs/privacy.html` completely version-independent (evergreen) with 8 embedded visual setup and usage screenshots.
- **Official Store Readiness (`Play Store`, `Chrome Web Store`, `Edge Add-ons`, `Mozilla AMO`):**
  - Added `./build.ps1 -PlayStore` build mode (`targetSdkVersion=35`, omitting `REQUEST_INSTALL_PACKAGES` and external self-update components while automatically hiding the self-update settings section) alongside standard GitHub self-updating APK builds.
  - Added `CHROMEWEBSTORE.md` with permissions justifications and data-use disclosures. [Verification](TESTS-0.42.md)

## 0.41 · Offline Setup Wizard, Signed Firefox XPI, FFmpeg 9.0.2 & Navigation Polish

- **Windows NodiDM (`0.41`):**
  - Added full offline Windows Setup Wizard (`NodiDM-Setup-0.41.exe`) with UAC permission prompt, Apache 2.0 license agreement, component selection, real-time extraction progress, Windows *Installed Apps* uninstaller (`Uninstall-NodiDM.exe`), and bundled Chrome/Edge/Firefox extensions.
  - Added automatic post-install **Browser Setup Guide (`Connect.html`)** and responsive **Privacy Policy & User Guide (`Privacy.html` / `PRIVACY.md`)** with dynamic light/dark theme support and one-click path copying.
  - Set default main window size to `920×565` (maximizable), widened and unified the 3-tab download progress popup palette, and eliminated redundant buffer copies to lower CPU usage.
  - Upgraded bundled muxer to **FFmpeg 9.0.2** (fixing MP4 + Opus audio muxing on HD streams) and added automated Opus mux verification to `Build-Setup.ps1`.
- **Browser Extensions (`0.41` — Firefox, Chrome & Edge):**
  - **Mozilla-approved & signed `NodiDM-Firefox-0.41-signed.xpi`** for permanent installation in standard Firefox builds.
  - Refined on-video download badge from `38px` to `27px`, fixed multi-`<source>` detection when `<video src>` is present, fixed direct `.mp4` tab icon/click handling, and improved resolution, file size, format, and duration metadata collection.
- **Android Nodi Browser (`0.41`):**
  - Improved panel close/open transitions, enlarged 2-column tab preview cards, smoothed new-tab animation, added Back-through-history to Home with exit confirmation, Forward button, and URL Clear button.
  - Switched Android 14+ Google Sign-In to system `CredentialManager` account picker while keeping email/password sign-in across Android 10+.
  - Passed 51/51 UI simulation tests and live Android 16 Device Hub verification (`nodidm://download/v1` handoff, settings, and 2-column tabs). [Verification](TESTS-0.41.md)

## 0.40 · 3-Tab Progress Dialog, 8-Segment Work-Stealing Engine & Compact Tabs

- **Android:** Automatic purge of stale cached update APKs, isolated OAuth flow fix, smooth panel slide transitions, compact 2-column tab switcher, and background WebView/timer pause.
- **Windows:** Non-modal 3-tab download progress window (*Download status*, *Speed Limiter*, *Options on completion* + per-segment table), 8-segment HTTP 206 dynamic work-stealing engine, 256 KB buffered writes, and 0% idle tray CPU.
- **Extensions & Branding:** Chrome MV3 Private Network Access headers, extensionless CDN URL detection, and unified mint wave branding (`16–256px`).

## 0.38 · Independent Platform Release Channels

- Split Android (`android-v*`) and Windows (`windows-v*`) update channels while maintaining backward compatibility with combined `v*` tags.
- Introduced Chrome, Edge, and Firefox video overlay packages talking directly to `127.0.0.1:17891` on Windows and `nodidm://download/v1` on Android.

## 0.37 · Cryptographically Verified Updates

- Combined Windows and Android signed update verification (`RSA-3072` `.sig` + `SHA-256` digests on Windows; APK signing certificate & digest checks on Android).

## Earlier Milestones (0.1 – 0.35)

- **0.35:** Multi-segment HTTP Range download engine, categories sidebar, transfer ETA, Remove vs. Delete, and `EngineTest` acceptance suite.
- **0.30–0.31:** Cross-platform Nodi Browser + Firefox + Windows desktop release with signed self-updater.
- **0.14–0.28:** Two-column tab previews, cloud backup/restore with Firebase Auth, HLS byte-range & ZIP archiving, URL token privacy filtering, and animated mint wave splash.
- **0.1–0.13:** Core Android browser, isolated `:private` window, ad/tracker host filter, ZXing QR tools, local notes, and media stream inspector.
