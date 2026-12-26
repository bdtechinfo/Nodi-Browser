# Nodi 0.41 Verification Report

## 1. Windows NodiDM & Offline Setup Installer (`0.41`)

- **Core Engine & 3-Tab Progress Dialog:** `EngineTest` passed **7/7** acceptance suites (4-segment & 8-segment parallel `HTTP 206` transfers with and without `ETag`, `HTTP 200` fallback, validator change detection, `HTTP 416` recovery, zero-byte handling, and dynamic work-stealing splitting slow segments with exact `SHA-256` verification). Main window opens at `920×565` (maximizable) with unified dark palette on the widened 3-tab progress dialog.
- **Full Offline Installer (`NodiDM-Setup-0.41.exe`):**
  - Verifies bundled **FFmpeg 9.0.2** Opus-to-MP4 muxing (`libopus` + `empty_moov+frag_keyframe`), Mozilla `META-INF/mozilla.rsa` signature on `NodiDM-Firefox-0.41-signed.xpi`, and version parity (`0.41`) across `NodiDM.exe`, `NodiDM-Host.exe`, Chrome MV3, Edge MV3, and Firefox manifests during build.
  - Verified all 31 embedded payload entries (`NodiDM.exe`, `NodiDM-Host.exe`, `Uninstall-NodiDM.exe`, `Connect.html`, `Privacy.html`, `README.md`, `Extensions/{Chrome,Edge,Firefox}`, `bin/ffmpeg.exe`, `bin/yt-dlp.exe`), UAC `requireAdministrator` manifest, `Connect.html` install-directory path injection, and non-destructive uninstaller cleanup (preserving unrelated files in target folder).
- **Signed In-App Update Archive (`NodiDM-Windows-0.41.zip` + `.sig`):** Verified `384`-byte `RSA-3072` signature against embedded `UpdatePublic.xml`.

## 2. Browser Extensions (`0.41` — Chrome, Edge & Firefox)

| Browser | MDN `flower.mp4` Direct Video | YouTube `g1JmFq4JN0Q` Video + Opus Mux |
|:--|:--|:--|
| Chromium 161 (`NodiDM-Chrome-0.41.zip`) | `1,128,375` bytes (`SHA-256` match) | `640 × 360` MP4 (31s clean decode) |
| Microsoft Edge 159 (`NodiDM-Edge-0.41.zip`) | `1,128,375` bytes (`SHA-256` match) | `1280 × 720` MP4 (31s clean decode) |
| Mozilla Firefox 162 (`NodiDM-Firefox-0.41-signed.xpi`) | `1,128,375` bytes (`SHA-256` match) | `256 × 144` MP4 (31s clean decode) |

- Compact `27px` on-video badge, multi-`<source>` candidate enumeration, direct `.mp4` tab handling, and `144p / 360p / 720p / 1080p` quality picker verified.
- Mozilla validation reported **0 errors, 0 warnings**. Mozilla approved and signed `NodiDM-Firefox-0.41-signed.xpi` (`SHA-256: ef1d1c9dd9613dc4b2593d91a6ef64c83cd9c27fbf4e1758aff2c25f54ae73fe`), verified in a fresh non-temporary Firefox 162 profile.

## 3. Android Nodi Browser (`0.41`)

- **Package & Signing:** `io.nodi.browser`, `versionCode=41`, `versionName=0.41`. Verified `zipalign` and `apksigner` certificate (`SHA-256: 0d530fd1b95500d38eec171012c6c30096bd6a8b266d875165a2fa85ccbfa69c`, matching `0.37–0.40` for seamless in-place upgrades). Signed APK `SHA-256: 0b0a5a576ed887a5595c5c6f8c48cf6ae9ffbd929ae4735a7ff8c9953c80a4da`.
- **Automated Suites:** Passed **51/51** JUnit/Robolectric UI simulation tests (`test-ui.ps1`), 3,600 filename normalization cases, local transfer & QR checks (`build.ps1`), and `player-sources.cjs` overlay/playback tests.
- **Live Android 16 Device Hub (`emulator-5554`):** Installed signed `Nodi-Browser-0.41.apk`, verified Home, Settings (`NODI 0.41`, `GitHub releases · v0.41`), 2-column visual Tab Switcher, and external `nodidm://download/v1` Firefox handoff dialog & queue entry.
- **Remaining Physical-Phone Checks:** Long-session battery measurement, live cellular network handoff, and Android 14+ Google Credential Manager sign-in with a personal Google account on physical hardware.
