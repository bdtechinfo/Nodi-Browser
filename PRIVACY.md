# Privacy Policy & Complete User Guide — Nodi Browser & NodiDM (v0.41)

**Effective & Last Updated:** December 26, 2026
**Interactive Responsive Web Version:** [docs/privacy.html](docs/privacy.html) · **Browser Setup Guide:** [docs/index.html](docs/index.html)

Nodi is an open-source suite licensed under Apache 2.0 comprising **Nodi Browser for Android**, **NodiDM Download Manager for Windows**, and **NodiDM Video Downloader Extensions for Chrome, Edge, and Firefox**. All core features operate locally on your device with **zero analytics, zero telemetry, zero ads, and no third-party data sharing**.

---

## 1. Official Downloads & Product Overview (v0.41)

| Product | Platform | Purpose | Direct Download (v0.41) |
|:--|:--|:--|:--|
| **Nodi Browser APK** | Android 10+ (`API 29+`) | Fast mobile browser with compact 2-column tab previews, built-in MP4/WebM/HLS downloader, isolated Private Window, and optional Firebase cloud backup | [Nodi-Browser-0.41.apk](https://github.com/bdtechinfo/Nodi-Browser/releases/download/android-v0.41/Nodi-Browser-0.41.apk) |
| **NodiDM Setup EXE** | Windows 10 / 11 (`.NET 4.8`) | Full offline Windows installer with UAC setup wizard, 8-segment HTTP engine, 3-tab download popup, bundled `FFmpeg 9.0.2` + `yt-dlp`, and bundled Chrome/Edge/Firefox extensions | [NodiDM-Setup-0.41.exe](https://github.com/bdtechinfo/Nodi-Browser/releases/download/windows-v0.41/NodiDM-Setup-0.41.exe) |
| **NodiDM Windows ZIP** | Windows 10 / 11 | RSA-SHA256 signed core update package (`NodiDM.exe` + `NodiDM-Host.exe`) used by NodiDM's built-in updater | [NodiDM-Windows-0.41.zip](https://github.com/bdtechinfo/Nodi-Browser/releases/download/windows-v0.41/NodiDM-Windows-0.41.zip) |
| **NodiDM for Firefox** | Firefox Desktop & Android | **Mozilla-signed XPI** that detects page videos, resolutions, sizes & durations and sends downloads to NodiDM Windows (`127.0.0.1:17891`) or Nodi Browser Android (`nodidm://`) | [NodiDM-Firefox-0.41-signed.xpi](https://github.com/bdtechinfo/Nodi-Browser/releases/download/firefox-v0.41/NodiDM-Firefox-0.41-signed.xpi) |
| **NodiDM for Chrome** | Google Chrome / Chromium | Manifest V3 extension with compact `27px` video download badge, quality/size picker, and local bridge handoff | [NodiDM-Chrome-0.41.zip](https://github.com/bdtechinfo/Nodi-Browser/releases/download/chrome-v0.41/NodiDM-Chrome-0.41.zip) |
| **NodiDM for Edge** | Microsoft Edge | Manifest V3 extension for Edge on Windows with multi-source video & stream quality selection | [NodiDM-Edge-0.41.zip](https://github.com/bdtechinfo/Nodi-Browser/releases/download/edge-v0.41/NodiDM-Edge-0.41.zip) |

---

## 2. How Each Product Works

- **NodiDM Windows (`NodiDM.exe` & `NodiDM-Host.exe`):** Accelerates public HTTPS downloads using up to 8 parallel HTTP `206 Partial Content` segments with dynamic work-stealing and 256 KB buffered disk writes. Displays a 3-tab live transfer window (*Download status*, *Speed Limiter*, *Options on completion* + per-segment progress table). For adaptive video+audio streams, NodiDM uses the bundled `yt-dlp` and `FFmpeg 9.0.2` tools locally to merge high-definition video and Opus/AAC audio into a clean `.mp4` file.
- **Browser Extensions (Chrome, Edge & Firefox):** Inspect HTML5 `<video>` / `<source>` elements and media response headers (`Content-Type`, `Content-Length`) in standard tabs. Private/Incognito tabs are strictly excluded. Clicking the `27px` badge on a video or the toolbar button shows available resolutions, durations, formats, and file sizes, and hands off only the link you choose to `http://127.0.0.1:17891` (Windows) or `nodidm://` (Android).
- **Nodi Browser (Android):** Provides ad/tracker host filtering, two-column visual tab cards, back/forward page state navigation with exit confirmation, media detection (direct files + HLS `.m3u8` to `.ts`/`.zip`), QR link sharing, local notes, and a dedicated Private Window that clears all session data on exit.

---

## 3. Installation & Connecting Browser Extensions

1. **Install NodiDM on Windows:** Run `NodiDM-Setup-0.41.exe`, approve the Windows UAC permission prompt, accept the license agreement, select your install folder (default `C:\Program Files\NodiDM`), and finish setup.
2. **Automatic Browser Connection Guide:** Right after installation finishes, NodiDM opens `Connect.html` in your default browser with copyable local extension paths already extracted to `<InstallDir>\Extensions\`:
   - **Chrome:** Open `chrome://extensions` → enable **Developer mode** → click **Load unpacked** → choose `C:\Program Files\NodiDM\Extensions\Chrome`.
   - **Edge:** Open `edge://extensions` → enable **Developer mode** → click **Load unpacked** → choose `C:\Program Files\NodiDM\Extensions\Edge`.
   - **Firefox:** Click **Install Bundled Firefox XPI** on `Connect.html` (or open `about:addons` → Gear icon → **Install Add-on From File…** → select `C:\Program Files\NodiDM\Extensions\Firefox\NodiDM-Firefox.xpi`). Because Mozilla has signed `0.41`, it installs permanently in standard Firefox.
3. **Install or Upgrade on Android:** Open `Nodi-Browser-0.41.apk` on Android 10+. Existing `0.37–0.40` users can install directly over the current app without losing bookmarks or settings, or use **Settings → Check for updates** for future releases.

---

## 4. Benefits of Optional User Login & Cloud Backup

Signing in is completely optional. Without signing in, every browser and download feature works locally. When you choose to sign in (via Email/Password on Android 10+ & Windows, or system Google Credential Manager on Android 14+):

- **Encrypted Cloud Backup:** Save bookmarks, non-private browsing history, Watch Later links, local notes, and preferences to your personal Firebase Realtime Database path (`backups/{uid}`).
- **Instant Device Migration:** Restore and merge your saved data onto a new phone or clean install in one tap.
- **Private Browsing Exclusion:** Private tabs, cookies, passwords, and temporary tokenized stream URLs are never backed up.
- **Full User Control:** Delete your cloud backup at any time via **Account & Cloud → Delete cloud backup**.

---

## 5. Data Collection, Permissions & Security Disclosure

### Browser Extensions (`Chrome`, `Edge`, `Firefox`)
- **`webRequest` & `http://*/*`, `https://*/*`:** Used locally in memory to read media MIME types and `Content-Length` headers so the popup can show accurate video sizes and formats. No browsing history is logged or sent anywhere.
- **`activeTab` & `scripting`:** Used to render the on-video download badge and query media elements on the active page.
- **`http://127.0.0.1/*`:** Used solely to communicate with NodiDM running on your own computer (`127.0.0.1:17891`) using the `X-Nodi-Bridge: 1` header.
- **No Cookies or Remote Servers:** The extensions never read or transmit cookies, passwords, form inputs, or analytics. Incognito mode is disabled (`"incognito": "not_allowed"`).

### Windows & Android Applications
- **Local Storage:** Downloads save to `Downloads/NodiDM` (Windows) or system `Downloads` via `MediaStore` (Android). Windows queue/account tokens use Windows user-scoped DPAPI protection (`%LOCALAPPDATA%\NodiDM`).
- **GitHub Update Checks:** Both apps check `https://api.github.com/repos/bdtechinfo/Nodi-Browser/releases` over HTTPS and verify SHA-256 digests plus RSA-3072 (`Windows`) or APK signing certificates (`Android`) before installing updates.
- **Third-Party Services:** None, unless you explicitly sign in to the optional Firebase Cloud Backup service ([Google Privacy Policy](https://policies.google.com/privacy)) or check GitHub Releases for updates ([GitHub Privacy Statement](https://docs.github.com/en/site-policy/privacy-policies/github-general-privacy-statement)).

### Contact
For privacy inquiries, bug reports, or data questions, please contact the maintainer via [GitHub Issues](https://github.com/bdtechinfo/Nodi-Browser/issues).
