# Privacy Policy & Complete User Guide — Nodi Browser & NodiDM

**Official Canonical Privacy Policy URL:** [https://www.jaberit.com/p/privacy-policy-complete-user-guide-nodi.html](https://www.jaberit.com/p/privacy-policy-complete-user-guide-nodi.html)
**Interactive Web Mirror:** [docs/privacy.html](docs/privacy.html) · **Browser Connect Guide:** [docs/index.html](docs/index.html)

Nodi is an open-source software suite licensed under Apache License 2.0 comprising **Nodi Browser for Android**, **NodiDM Download Manager for Windows**, and **NodiDM Video Downloader Extensions for Chrome, Edge, and Firefox**. All core browsing and download features operate locally on your device with **zero analytics, zero telemetry, zero ads, and no third-party data sales**.

---

## 1. Official Downloads & Product Overview

Every link below permanently points to the latest cryptographically verified release package:

| Product | Platform | Purpose | Official Download |
|:--|:--|:--|:--|
| **Nodi Browser APK** | Android | Privacy-first mobile browser with two-column visual tab cards, ad/tracker filtering, built-in HTML5 & HLS media downloader, isolated Private Window, and optional Firebase cloud backup | [Latest Android APK](https://github.com/bdtechinfo/Nodi-Browser/releases/latest) |
| **NodiDM Setup EXE** | Windows | Full offline Windows installer with UAC setup wizard, multi-segment HTTP download engine, three-tab live transfer window, bundled media muxing engine, and bundled browser extensions | [Latest Windows Setup](https://github.com/bdtechinfo/Nodi-Browser/releases?q=windows-v) |
| **NodiDM for Firefox** | Firefox Desktop & Android | Mozilla-signed add-on that detects playable HTML5 video resolutions, sizes & durations and hands off chosen files to NodiDM Windows (`127.0.0.1:17891`) or Nodi Browser Android (`nodidm://`) | [Firefox Extension Releases](https://github.com/bdtechinfo/Nodi-Browser/releases?q=firefox-v) |
| **NodiDM for Chrome** | Google Chrome / Chromium | Manifest V3 extension placing a compact download badge on playable web videos for one-click handoff to NodiDM Windows | [Chrome Extension Releases](https://github.com/bdtechinfo/Nodi-Browser/releases?q=chrome-v) |
| **NodiDM for Edge** | Microsoft Edge | Manifest V3 extension for Edge on Windows with multi-source quality, format, and size selection | [Edge Extension Releases](https://github.com/bdtechinfo/Nodi-Browser/releases?q=edge-v) |

---

## 2. Visual Guide: Windows Installation & Connecting Browser Extensions

<p align="center">
  <img src="docs/screens/setup.png" width="48%" alt="NodiDM Windows Setup Wizard">
  <img src="docs/screens/desktop.png" width="48%" alt="NodiDM Desktop Queue and Local Bridge">
</p>
<p align="center">
  <img src="docs/screens/desktop-popup.png" width="48%" alt="NodiDM 3-Tab Live Download Progress Window">
  <img src="docs/screens/extension-popup.png" width="32%" alt="NodiDM Browser Extension Quality Picker">
</p>

1. **Guided Windows Setup:** Run the Setup EXE, approve the Windows UAC prompt, accept the Apache 2.0 license, and choose your installation folder and shortcuts.
2. **Automatic Browser Connection Guide:** Right after setup finishes, NodiDM launches in your system tray (`Bridge: Ready` on `127.0.0.1:17891`) and opens `Connect.html` in your default browser with ready-to-copy local extension folders (`<InstallDir>\Extensions\Chrome`, `Edge`, and `Firefox`) alongside official web store links.
3. **3-Tab Live Transfer Dialog & Quality Picker:** Click the compact badge on any eligible web video to pick resolution, format, and size, then monitor real-time speed, ETA, per-segment progress, speed limits, and completion actions in NodiDM.

---

## 3. Visual Guide: Using Nodi Browser on Android

<p align="center">
  <img src="docs/screens/home.png" width="23%" alt="Nodi Browser Home">
  <img src="docs/screens/tabs.png" width="23%" alt="Nodi Browser Two-Column Visual Tabs">
  <img src="docs/screens/downloads.png" width="23%" alt="Nodi Browser Downloads">
  <img src="docs/screens/settings.png" width="23%" alt="Nodi Browser Privacy Settings">
</p>

- **Clean Browsing & 2-Column Tabs:** Navigate quickly with fast back/forward page caching, ad/tracker host filtering, visual two-column tab previews, QR tools, reading mode, and local notes.
- **Built-In Media Queue & Isolated Private Mode:** Save eligible HTML5 media and finite HLS streams with pause/resume and Wi-Fi/charging rules, or open an isolated Private Window whose separate OS process wipes cookies, cache, and history on exit.

---

## 4. Benefits of Optional User Sign-In & Cloud Sync

Every core feature works offline without signing in. Optional sign-in (via Email & Password or supported system Google Sign-In) unlocks:

- **Encrypted Cloud Backup & Restore:** Back up bookmarks, non-private history, Watch Later items, local notes, and preferences to your private owner-only Firebase database node.
- **Instant Device Migration:** Restore and merge your workspace onto a new phone or reinstalled OS in one tap.
- **Strict Private Mode Exclusion:** Private tabs, cookies, passwords, and temporary tokenized stream URLs are never uploaded.
- **One-Tap Cloud Deletion:** Erase your stored cloud backup anytime via **Account & Cloud → Delete cloud backup**.

---

## 5. Privacy Policy & Permissions Disclosure

### Browser Extensions (`Chrome`, `Edge`, `Firefox`)
- **`activeTab`, `scripting`, `webRequest` & `http(s)://*/*`:** Used ephemerally in local tab memory to detect HTML5 `<video>` / `<source>` elements and read media MIME types and `Content-Length` byte sizes for the quality selector popup. No browsing history is recorded or sent to external servers.
- **`http://127.0.0.1/*`:** Used solely to send user-selected download requests to NodiDM running locally on the same PC (`127.0.0.1:17891`).
- **No Cookies, Analytics, or Incognito Tracking:** Extensions are disabled in Private/Incognito tabs (`"incognito": "not_allowed"`) and never read or transmit cookies, passwords, or form data.

### Windows & Android Applications
- **Local Data Storage:** Downloaded files and queue records remain on your device (`Downloads\NodiDM` and DPAPI-protected local app data on Windows; app-private storage and system `MediaStore` Downloads on Android).
- **Cryptographically Verified Updates:** Update checks query official GitHub Releases over HTTPS and validate SHA-256 digests and cryptographic signatures before installation.
- **Optional Third-Party Infrastructure:** Only when you opt in to Cloud Backup does the app communicate over HTTPS with Google Firebase ([Google Privacy Policy](https://policies.google.com/privacy)); update checks query GitHub ([GitHub Privacy Statement](https://docs.github.com/en/site-policy/privacy-policies/github-general-privacy-statement)).
- **Authorized Media Policy:** Nodi tools are intended strictly for public or user-authorized HTTPS media and respect website Terms of Service and DRM protections.

### Contact & Support
Canonical Policy URL: [https://www.jaberit.com/p/privacy-policy-complete-user-guide-nodi.html](https://www.jaberit.com/p/privacy-policy-complete-user-guide-nodi.html) · Maintainer Contact: [GitHub Issues](https://github.com/bdtechinfo/Nodi-Browser/issues) · Website: [www.jaberit.com](https://www.jaberit.com)
