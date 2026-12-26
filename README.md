<div align="center">

<img src="docs/screens/launcher.png" width="84" alt="Nodi logo">

# Nodi Browser & NodiDM

**Fast Android Browser · 8-Segment Windows Download Accelerator · Chrome, Edge & Firefox Video Bridge**

[![Release v0.42](https://img.shields.io/badge/Release-v0.42-1E7361?style=flat-square&labelColor=1D2229)](https://github.com/bdtechinfo/Nodi-Browser/releases)
[![Android 10+](https://img.shields.io/badge/Android-10%2B%20APK-2A8570?style=flat-square&labelColor=1D2229)](https://github.com/bdtechinfo/Nodi-Browser/releases/download/android-v0.42/Nodi-Browser-0.42.apk)
[![Windows 10/11](https://img.shields.io/badge/Windows-Setup%20EXE-3A6EA5?style=flat-square&labelColor=1D2229)](https://github.com/bdtechinfo/Nodi-Browser/releases/download/windows-v0.42/NodiDM-Setup-0.42.exe)
[![Firefox Signed XPI](https://img.shields.io/badge/Firefox-Signed%20XPI-6E5494?style=flat-square&labelColor=1D2229)](https://github.com/bdtechinfo/Nodi-Browser/releases/download/firefox-v0.41/NodiDM-Firefox-0.41-signed.xpi)
[![License Apache 2.0](https://img.shields.io/badge/License-Apache%202.0-495C57?style=flat-square&labelColor=1D2229)](LICENSE)

[Official Releases](https://github.com/bdtechinfo/Nodi-Browser/releases) · [Browser Connect Guide](docs/index.html) · [Privacy Policy & Complete User Guide](https://www.jaberit.com/p/privacy-policy-complete-user-guide-nodi.html) · [Verification Report](TESTS-0.42.md) · [Report an Issue](https://github.com/bdtechinfo/Nodi-Browser/issues)

</div>

---

## Product Suite & Direct Downloads (v0.42)

Each package in the Nodi ecosystem has a dedicated role and independent signed update channel:

| Product | Platform | What It Does | Direct Download |
|:--|:--|:--|:--|
| **Nodi Browser** | Android 10+ (`API 29+`) | Minimal, privacy-focused mobile browser with 2-column tab previews, ad/tracker filtering, built-in MP4/WebM/HLS downloader, isolated Private Window, and optional Firebase cloud backup | [**Nodi-Browser-0.42.apk**](https://github.com/bdtechinfo/Nodi-Browser/releases/download/android-v0.42/Nodi-Browser-0.42.apk) |
| **NodiDM Setup** | Windows 10 / 11 | Full offline Windows installer with UAC setup wizard, 8-segment dynamic HTTP engine, 3-tab progress window, bundled `FFmpeg 9.0.2` + `yt-dlp`, and pre-extracted browser extensions | [**NodiDM-Setup-0.42.exe**](https://github.com/bdtechinfo/Nodi-Browser/releases/download/windows-v0.42/NodiDM-Setup-0.42.exe) |
| **NodiDM Firefox** | Firefox Desktop & Android | **Mozilla-signed XPI** + `0.42` source archive detecting page videos, resolutions, durations & sizes for NodiDM Windows (`127.0.0.1:17891`) or Nodi Browser Android (`nodidm://`) | [**Firefox XPI / 0.42 ZIP**](https://github.com/bdtechinfo/Nodi-Browser/releases/tag/firefox-v0.42) |
| **NodiDM Chrome** | Google Chrome / Chromium | Manifest V3 extension placing a compact `27px` download badge on HTML5 & streaming video players for instant desktop handoff | [**NodiDM-Chrome-0.42.zip**](https://github.com/bdtechinfo/Nodi-Browser/releases/download/chrome-v0.42/NodiDM-Chrome-0.42.zip) |
| **NodiDM Edge** | Microsoft Edge | Manifest V3 extension for Edge on Windows with multi-source detection and HD video+audio stream selection | [**NodiDM-Edge-0.42.zip**](https://github.com/bdtechinfo/Nodi-Browser/releases/download/edge-v0.42/NodiDM-Edge-0.42.zip) |

---

## 1. NodiDM for Windows (`EXE`)

<p align="center">
  <img src="docs/screens/desktop.png" width="49%" alt="NodiDM 0.41 Main Window">
  <img src="docs/screens/desktop-popup.png" width="49%" alt="NodiDM 0.41 3-Tab Live Download Popup">
</p>

NodiDM is a native Windows `.NET Framework 4.8` download manager built for high-speed transfers and near-zero background footprint:

- **8-Segment Dynamic Work-Stealing Engine:** Splits large HTTPS files across up to 8 concurrent `HTTP 206` connections, dynamically subdividing slow segments down to `128 KB` blocks with `256 KB` write-coalescing disk buffers.
- **3-Tab Minimizable Progress Dialog:** Live transfer window with **Download status** (speed, ETA, resume capability, and expandable *Show details >>* per-segment table), **Speed Limiter**, and **Options on completion**.
- **Offline HD Video & Opus Audio Muxing:** Ships with `yt-dlp` and `FFmpeg 9.0.2` inside `bin\` to download and merge separate 144p–1080p+ video and Opus/AAC audio tracks into clean `.mp4` files offline.
- **Real Windows Installer + Instant Browser Onboarding:** Running `NodiDM-Setup-0.42.exe` requests Windows UAC permission, installs program files & browser extensions, registers in Windows *Installed Apps* with a clean uninstaller, and automatically opens the local **Browser Setup Guide (`Connect.html`)** in your default browser.
- **Signed In-App Updates:** Checks GitHub Releases automatically and verifies `SHA-256` digests plus `RSA-3072` cryptographic signatures (`NodiDM-Windows-0.42.zip` + `.sig`) before updating `NodiDM.exe` and `NodiDM-Host.exe`.

<details>
<summary><strong>View Windows Setup Wizard Preview</strong></summary>
<p align="center">
  <img src="docs/screens/setup.png" width="520" alt="NodiDM 0.41 Setup Wizard">
</p>
</details>

---

## 2. Nodi Browser for Android (`APK`)

<p align="center">
  <img src="docs/screens/home.png" width="23%" alt="Nodi Browser 0.41 Home">
  <img src="docs/screens/tabs.png" width="23%" alt="Nodi Browser 0.41 Compact 2-Column Tabs">
  <img src="docs/screens/downloads.png" width="23%" alt="Nodi Browser 0.41 Downloads">
  <img src="docs/screens/settings.png" width="23%" alt="Nodi Browser 0.41 Settings">
</p>

Designed for Android 10 and newer (`minSdkVersion 29`), Nodi Browser delivers fast daily browsing without bloat:

- **Compact 2-Column Visual Tabs:** Clean preview grid showing page thumbnails, favicons, titles, and domains with smooth open/close motion and one-tap cleanup.
- **Predictable Navigation & Exit Guard:** Smart Back/Forward history traversal that returns cleanly to the start page and asks before exiting the browser.
- **Built-In Media & HLS Downloader:** Detects playable HTML5 MP4/WebM sources and finite HLS (`.m3u8`) streams (saving as merged `.ts` or `.zip` archive) with pause, validator-checked resume, speed limits, and Wi-Fi/charging rules.
- **Isolated Private Window:** Runs in a dedicated Android `:private` process with separate WebView storage—cookies, history, autofill, and downloads stay off and wipe cleanly on close.
- **Optional Cloud Account & Backup:** Sign in with Email/Password (Android 10+) or system Google Sign-In via Credential Manager (Android 14+) to back up and restore bookmarks, history, Watch Later items, notes, and settings to your private Firebase node.
- **Verified In-App Updates:** Checks `android-v*` releases on GitHub, purges stale cached APKs automatically, and verifies SHA-256 checksums before prompting Android package installation.

---

## 3. Browser Extensions (`Firefox`, `Chrome` & `Edge`)

<p align="center">
  <img src="docs/screens/extension-popup.png" width="310" alt="NodiDM 0.41 Extension Quality & Duration Picker">
</p>

Each browser extension shares the unified Nodi mint wave branding (`16px–128px`) and a compact **`27px` on-video download badge**, while targeting its browser's native security model:

### NodiDM for Mozilla Firefox (`Signed XPI`)
- **Mozilla Approved & Signed:** `NodiDM-Firefox-0.41-signed.xpi` installs permanently in regular Firefox 142+ releases without temporary debug mode.
- **Dual-Platform Handoff:** On Windows, connects directly to NodiDM Desktop over loopback `127.0.0.1:17891`. On Android, hands off video downloads directly into Nodi Browser's download queue via `nodidm://download/v1`.

### NodiDM for Google Chrome (`Manifest V3`)
- **MV3 Service Worker Architecture:** Inspects multiple `<video>` / `<source>` candidates, direct `.mp4`/`.webm` tabs, and response headers (`Content-Type`, `Content-Length`) to display exact resolution, format, file size, and duration.
- **Local Desktop Bridge:** Communicates exclusively with `http://127.0.0.1:17891` using `X-Nodi-Bridge: 1` and Private Network Access headers. Never active in Incognito tabs.
- **Quick Load:** Bundled automatically at `C:\Program Files\NodiDM\Extensions\Chrome` when you run `NodiDM-Setup-0.42.exe` (load via `chrome://extensions` → *Developer mode* → *Load unpacked*).

### NodiDM for Microsoft Edge (`Manifest V3`)
- **Native Edge Integration:** Tailored MV3 package pre-extracted to `C:\Program Files\NodiDM\Extensions\Edge` during Windows installation (load via `edge://extensions` → *Developer mode* → *Load unpacked*).
- **Multi-Resolution Stream Picker:** Queries NodiDM's local `yt-dlp` + `FFmpeg 9.0.2` engine on supported watch pages so you can pick `144p`, `360p`, `720p`, `1080p`, or audio-only output in one click.

---

## Privacy, Scope & Responsible Use

- **Zero Telemetry & Zero Ads:** No browsing analytics, tracking pixels, or cookies are collected or transmitted to third-party servers. Read the official [**Privacy Policy & Complete User Guide**](https://www.jaberit.com/p/privacy-policy-complete-user-guide-nodi.html) ([repo mirror](PRIVACY.md)).
- **Authorized Media Only:** Use Nodi Browser and NodiDM exclusively for public or user-authorized HTTPS files and streams. DRM-protected media, encrypted live streams, and restricted platforms whose Terms of Service prohibit downloading are respected.

---

## Build From Source & Verification

- **Android (`Project/`):** Built with JDK 17 and Android SDK 35 (`./build.ps1 -Unsigned`, `./build.ps1 -PlayStore -Unsigned`, `./test-ui.ps1 -Unsigned`).
- **Windows (`DexTop-File/`):** Built with `.NET Framework 4.8` C# compiler (`./DexTop-File/build.ps1`, `./DexTop-File/Build-Setup.ps1`).
- **Extensions (`Firefox_Extensions/`):** Built and synchronized via `python Firefox_Extensions/package.py` and validated with `web-ext lint`.

See [**DEVELOPMENT.md**](DEVELOPMENT.md) for reproducible build steps, [**CHROMEWEBSTORE.md**](CHROMEWEBSTORE.md) for Chrome Web Store listing metadata, [**TESTS-0.42.md**](TESTS-0.42.md) for verification benchmarks, [**CHANGELOG.md**](CHANGELOG.md) for version history, and [**LICENSE**](LICENSE) for Apache License 2.0 terms.
