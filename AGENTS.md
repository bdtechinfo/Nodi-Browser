# Nodi Browser & NodiDM — Master Contributor & AI Agent Guide (`AGENTS.md`)

- **Canonical Repository:** `https://github.com/bdtechinfo/Nodi-Browser` (`branch: main`)
- **Live Releases:** `https://github.com/bdtechinfo/Nodi-Browser/releases`
- **Canonical Evergreen Privacy Policy & User Guide:** `https://www.jaberit.com/p/privacy-policy-complete-user-guide-nodi.html`
- **Android Package:** `io.nodi.browser` (`minSdkVersion="29"`, GitHub `targetSdkVersion="34"`, Play Store `targetSdkVersion="36"`)
- **Active Baseline:** Android `0.70` (`versionCode="70"`) · Windows NodiDM `0.61` · Chrome / Edge / Firefox Extensions `0.55`

Any developer or AI agent (`Antigravity`, `Codex`, `Claude Code`, `Cursor`, `Qoder`, etc.) working on this repository **MUST read and obey every rule in this file before modifying code, building binaries, or publishing releases**.

---

## 1. Non-Negotiable Hard Rules (WHAT YOU CAN & CANNOT DO)

### NEVER DO (Strictly Prohibited)
1. **NEVER generate a replacement production signing key** for Android (`debug.jks`, official SHA-256 certificate digest: `0d530fd1b95500d38eec171012c6c30096bd6a8b266d875165a2fa85ccbfa69c`) or Windows (`windows-key.dpapi` paired with `DexTop-File/src/UpdatePublic.xml`). Changing the signing key breaks in-place updates for every existing user.
2. **NEVER commit, log, print, or upload secrets/binaries to Git:** Keep `*.jks`, `*.dpapi`, `firebase_local.xml`, `google_sign_in.xml`, `ZIP-PASSWORD.txt`, local machine paths, compiled `*.apk`, `*.exe`, `*.zip`, `*.xpi`, `GitHub-Releases/`, `Store-Submission/`, `History/`, `Project/tests/`, and `DexTop-File/tests/` out of Git.
3. **NEVER mix up the Two Distribution Tracks (`GitHub-Releases/` vs `Store-Submission/`):**
   - `GitHub-Releases/` (and live GitHub Releases) MUST retain **100% full features** (including self-updater, YouTube Ad-Skip, and full media/yt-dlp handoff).
   - `Store-Submission/` MUST remain **100% Store-Policy-Safe** (Google Play AAB/APK built with `-PlayStore -Bundle` has `targetSdk=36`, no `REQUEST_INSTALL_PACKAGES`/`UpdateJob`/`UpdateFile`, and `HostRules.isPlayStoreBuild == true`; Chrome Web Store & Edge Add-ons ZIPs are built with `store_safe=True` containing `exclude_matches` for YouTube domains and `0` YouTube/yt-dlp strings).
4. **NEVER click "Delete Add-on" on Mozilla AMO (`addons.mozilla.org`):** Deleting an add-on permanently burns `nodidm-addon@bdtechinfo.github.io`. Always bump `version` in `Firefox_Extensions/src/manifest.json` and use **"Upload New Version"**. Also, never publish `.xpi` files on GitHub Releases — publish only `.zip` for Firefox on GitHub.
5. **NEVER hardcode version numbers inside the hosted Blogger Privacy Policy (`Blogger-Privacy-Page-HTML.html`):** Keep all links evergreen (`/releases/latest`, `/releases?q=windows-v`, `/releases?q=firefox-v`, `/releases?q=chrome-v`, `/releases?q=edge-v`) so future releases never require editing the Privacy Policy.
6. **NEVER move or delete an existing source Git tag (`v0.50`..`v0.61`), force-push `main`, `git reset --hard`, or delete `04-Credentials-And-Keys` in the Cloud Backup.**
7. **NEVER write UTF-8 BOM (`EF BB BF`) into `SHA256SUMS.txt`:** Always write BOM-free UTF-8 (`New-Object System.Text.UTF8Encoding($false)`).
8. **NEVER swap Brand Logos with Action Icons:** Keep the Nodi/NodiDM brand mark (`N + Arrow`) strictly in app launchers, splash screens, and popup/dialog headers; use dedicated download action icons (`arrow + tray`) on video player overlays and download rows.

### ALWAYS DO (Mandatory Practices)
1. **Sync Git cleanly first:** Run `git status -sb`, `git remote -v`, and `git fetch origin --prune --tags`. If clean, `git pull --ff-only origin main` and verify `HEAD == origin/main`. Preserve any uncommitted user work before integrating.
2. **Edit the single source of truth for extensions:** Always edit `Firefox_Extensions/src/*`, then run `python Firefox_Extensions/package.py`. Never hand-edit `Chrome_Extensions/src/*` or `Edge_Extensions/src/*` separately, because `package.py` regenerates them automatically alongside both `GitHub-Releases` and `Store-Submission` ZIPs.
3. **Keep only the two clean local/cloud distribution folders (`Store-Submission/` and `GitHub-Releases/`):** Never leave duplicate `Portable-*`, `Releases/*`, or old version ZIPs/APKs/EXEs lying around. When releasing a new version on GitHub, prune superseded platform releases so GitHub Releases stays clean with one active release per platform (`android-v*` marked `--latest`, `windows-v*`, `chrome-v*`, `edge-v*`, `firefox-v*`).
4. **Verify staged diffs before committing:** Run `git diff --cached --stat`, `git diff --cached --check`, and scan `git diff --cached` for Firebase/Google API keys, local paths, or private filenames before `git commit`.
5. **Mirror updates to the Cloud Backup** (when present on the owner's machine) while keeping `04-Credentials-And-Keys/` intact.

---

## 2. Complete Repository & Two-Track Folder Map

### Public Git-Tracked Paths
| Path | Purpose |
|---|---|
| `Project/src/`, `Project/res/`, `Project/assets/`, `Project/lib/`, `Project/AndroidManifest.xml` | Android Browser (`io.nodi.browser`) Java source, vector drawables, adaptive full-bleed launcher icon, `adblock.dat` (222,413 rules), `player.js`, and offline JAR libraries (`zxing-core.jar`, `webkit-1.14.0.jar`). |
| `build.ps1` | Builds & signs the GitHub APK (`./build.ps1`) or the Google Play compliant APK (`./build.ps1 -PlayStore`), running 3,600 filename checks + `FeaturesCheck` + `LocalTransferTest` automatically. Supports `-Unsigned` on clean public clones. |
| `DexTop-File/src/`, `DexTop-File/*.ps1` | Windows `NodiDM.exe`, `NodiDM-Host.exe`, `Setup.cs` UAC/per-user Setup Wizard, `Updater.cs` RSA-3072 signed in-app updater, and local HTTP bridge (`127.0.0.1:17891–17893`). |
| `Firefox_Extensions/src/`, `Firefox_Extensions/package.py` | Master MV3 extension source + dual-profile packager that generates `Chrome_Extensions/src/`, `Edge_Extensions/src/`, full-featured GitHub ZIPs, and Store-Safe submission ZIPs. |
| `README.md`, `CHANGELOG.md`, `BACKLOG.csv`, `PRIVACY.md`, `DEVELOPMENT.md`, `CHROMEWEBSTORE.md`, `docs/screens/` | Public documentation, evergreen privacy summary, release history, QA backlog, and verified UI screenshots. |

### Local & Cloud Backup Distribution Paths (`.gitignore`d — Never Commit!)
| Folder | What Goes Inside |
|---|---|
| **`Store-Submission/`** *(Track 1 — Marketplace Uploads)* | `README.md` (index), `Blogger-Privacy-Page-HTML.html`, `Google-Play-Store/` (`Nodi-Browser-PlayStore-<VER>.apk` + `512×512` icon + `1024×500` feature graphic + phone/tablet screenshots + `GOOGLE-PLAY-CONSOLE-GUIDE.md`), `Chrome-Web-Store/` (`NodiDM-Chrome-WebStore-<VER>.zip` + tiles/screenshots + `CHROME-WEB-STORE-GUIDE.md`), `Edge-Addons/` (`NodiDM-Edge-Addons-<VER>.zip` + `300×300` logo + tiles/screenshots + `EDGE-PARTNER-CENTER-GUIDE.md`), `Firefox-AMO/` (`NodiDM-Firefox-AMO-<VER>.zip` + `StoreSafe` backup + screenshots + `MOZILLA-AMO-GUIDE.md`). |
| **`GitHub-Releases/`** *(Track 2 — Direct Full-Featured Releases)* | `README.md` (release URLs, hashes & `gh` CLI commands), `Nodi-Browser-<VER>.apk`, `Nodi-source-<VER>.zip`, `NodiDM-Setup-<VER>.exe`, `NodiDM-Windows-<VER>.zip` + `.sig`, `NodiDM-Chrome-<VER>.zip`, `NodiDM-Edge-<VER>.zip`, `NodiDM-Firefox-<VER>.zip`, `Unpacked/` (`Chrome-Unpacked`, `Edge-Unpacked`, `Firefox-Unpacked`), `Icon-Tester.html`, and BOM-free `SHA256SUMS.txt`. |
| **Untracked Private Keys & Maintainer QA** | Restored from Cloud Backup `04-Credentials-And-Keys/` & `01-Android-App/tests/`: `Project/debug.jks`, `Project/res/values/firebase_local.xml`, `Project/res/values/google_sign_in.xml`, `History/NodiDM-Signing/windows-key.dpapi`, `Project/tests/`, `DexTop-File/tests/`, `DexTop-File/build/bin/` (`ffmpeg.exe`, `yt-dlp.exe`), `test-ui.ps1`, `test-video.ps1`, `TESTS-<VER>.md`. |

---

## 3. Architecture & Technical Reference (Everything Built Through `0.70`)

### A. Android Browser (`Project/src/*.java`)
- **UI, Backdrop & Splash (`Browser.java`, `BrowserBars.java`, `WaveIntro.java`, `RecentSites.java`, `UrlSuggestions.java`):**
  - Unified edge-to-edge theme backdrop (`syncUnifiedBackdrop`) across status bar, floating frosted-glass top URL bar, web/home viewport, and compact floating crystal-glass bottom capsule dock (`ic_nav_back`, `ic_nav_forward`, glowing mint-jewel center `ic_nav_hub`, `ic_nav_tabs` stack with live badge, `ic_nav_home`).
  - 1.92s Midnight Sapphire vector-animated cold-boot splash (`WaveIntro.java` + `splash_back.xml`) with zero icon-size jump and bottom `jABER-IT™` brand badge.
  - Vertically centered Home layout with 2-row pinned/recent `RecentSites` grid, 60fps upward search-to-URL docking (`dockHomeSearchToTop`), rounded mint Go button (visible only while typing), and real-time `UrlSuggestions` autocomplete dropdown (ranking pinned shortcuts, bookmarks, and history with `↖` fill-to-edit and long-press history delete).
  - Unified animated `SettingsPanel.Knob` switches across `SettingsPanel`, `ToolsPanel`, `AdShieldPanel`, `VpnPanel`, and `VideoPanel`; zero background timer polling when downloads/videos are idle.
- **Cloud Sync & Google Sign-In (`CloudAccount.java`):**
  - Segmented 2-tab glass sheet (`Sign in` | `Create account`), 4-color `ic_google` button, icon-prefixed inputs (`Typeface.DEFAULT`), password eye toggle, inline status banner (never auto-closes on validation error), signed-in profile hero card, password reset, and `Delete cloud account`.
  - **Critical Google Sign-In Rule:** `com.google.android.libraries.identity.googleid:googleid:1.1.1` stores the ID token under Bundle key `"com.google.android.libraries.identity.googleid.BUNDLE_KEY_ID_TOKEN"` (never `"idToken"`!). `CloudAccount.extractGoogleIdToken` extracts `BUNDLE_KEY_ID_TOKEN` across `TYPE_GOOGLE_ID_TOKEN_CREDENTIAL` and `TYPE_GOOGLE_ID_TOKEN_SIWG_CREDENTIAL`, and falls back automatically to an SHA-1-independent in-app Firebase OAuth sheet (`openGoogleWebSheet`, strictly validating `nodi-browser.firebaseapp.com/__/auth/handler` and `nodi-browser.web.app/__/auth/handler`).
- **Privacy, Bookmarks, Ad Shield & VPN (`SettingsPanel.java`, `Extras.java`, `HostRules.java`, `FilteredClient.java`, `NetworkShield.java`):**
  - Bookmark Backup exports/imports both **Nodi JSON (`.json`)** and **Universal Netscape Bookmark HTML (`.html`)** via `Extras.openSafeWriteStream` (`"wt"` with fallback for Google Drive/OEM SAF providers) and `Extras.parseBookmarkPayload` (handles UTF-8 BOM, JSON, Netscape HTML folders, and URL lists).
  - `HostRules` enforces 222,413 FNV-1a 64-bit sorted host hashes (`assets/adblock.dat`) + atomic `pgl.yoyo.org` live filter updates + per-site pause. When `HostRules.isPlayStoreBuild(Context)` is `true` (detected via absence of `io.nodi.browser.update` provider in `-PlayStore` builds), YouTube Ad-Skip and YouTube `player.js` download hooks are automatically disabled while keeping all general web ad/tracker rules active.
  - `PrivateWindow` runs in an isolated `:private` OS process (`WebView.setDataDirectorySuffix("private_session")`) and wipes cookies, cache, storage, and history on exit.
- **CGNAT-Resilient Self-Updater (`UpdateJob.java`, `UpdateFile.java`):**
  - Removed automatically in `-PlayStore` builds (`SettingsPanel.hasSelfUpdater()` hides the Updates UI).
  - Includes a **15-minute in-memory cache**, skips mid-upload assets (`state != "uploaded"`), honors `NetworkShield.shouldBlockWithoutVpn`, verifies SHA-256 + package name + higher `versionCode` + exact signing certificate before `UpdateFile` ContentProvider shares the APK, and **falls back automatically to GitHub's rate-limit-free `releases/latest` 302 redirect + `SHA256SUMS.txt` + `HEAD` size check** whenever mobile 4G+ CGNAT / shared Wi-Fi hits `api.github.com` `HTTP 403/429` (60 req/hr limit).

### B. Windows NodiDM (`DexTop-File/src/*.cs`)
- 8-segment work-stealing HTTP range downloader (`Engine.cs` — reuses HTTP 200 full responses, isolates stalled segment reads, shares one global speed limiter across segments, zero idle UI timers), 3-tab live progress dialog, multi-select batch controls, and local HTTP loopback bridge (`BrowserBridge.cs` on `127.0.0.1:17891–17893` with `X-Nodi-Bridge: 1` header and protocol `1`).
- `Setup.cs` builds a real multi-step per-user Setup Wizard (`NodiDM-Setup-<VER>.exe`) bundling `NodiDM.exe`, `NodiDM-Host.exe`, unpacked extensions, `Connect.html`, and optional `ffmpeg.exe` (GPLv3/LGPL) + `yt-dlp.exe` (Unlicense), refreshing Windows shell/Desktop shortcut icons cleanly.
- `Updater.cs` checks GitHub Releases with a 15-minute cache, friendly 403/429 rate-limit handling, SHA-256 digest check, and RSA-3072 signature verification (`NodiDM-Windows-<VER>.zip` + `384`-byte `.zip.sig`).

### C. Browser Extensions (`Firefox_Extensions/src/*` & `package.py`)
- Single MV3 codebase supporting Chrome, Edge, and Firefox (Desktop + Firefox Android `nodidm://download/v1` handoff).
- Compact Shadow-DOM circular download trigger on playable HTML5 `<video>` elements, single-line metadata chips (format, resolution, duration, byte size), multi-quality/HLS selector, `127.0.0.1:17891–17893` port probing, and `confirm: true, showDialog: true` handoff so NodiDM opens its Download confirmation dialog first.
- Excluded from Incognito/Private windows (`"incognito": "not_allowed"`) and skips DRM/EME (`mediaKeys` / `encrypted`) streams.

---

## 4. Exact Build, Test & Release Workflows

### Build & Test Commands (Windows PowerShell)
```powershell
# 1. Environment setup (JDK 17, Android SDK 35, Build-Tools 35.0.0)
Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass -Force

# 2. Android JS player test + Signed GitHub APK + Signed Play Store APK + Full Robolectric UI Suite (83 tests)
node Project/tests/player-sources.cjs
$env:NODI_STORE_PASSWORD = "<keystore-password>"
$env:NODI_KEY_PASSWORD   = "<key-password>"
./build.ps1
./build.ps1 -PlayStore
./test-ui.ps1
# (On a clean public clone without private keys/tests, run: ./build.ps1 -Unsigned)

# 3. Browser Extensions (regenerates Chrome/Edge src, full-featured ZIPs, and Store-Safe Store-Submission ZIPs)
python Firefox_Extensions/package.py

# 4. Windows NodiDM & Setup Wizard
./DexTop-File/build.ps1
./DexTop-File/Build-Setup.ps1
```

### Publishing Checklist (Only When Requested by the Owner)
1. **Android Release (`android-v<VER>`):**
   - Bump `android:versionCode` and `android:versionName` together in `Project/AndroidManifest.xml`.
   - Update `README.md`, `CHANGELOG.md`, `BACKLOG.csv`, `PRIVACY.md` header, `TESTS-<VER>.md` (remove previous `TESTS-*.md`), and copy fresh Robolectric renders (`nodi-home.png`, `nodi-harbor51.png`, `nodi-settings.png`) to `docs/screens/`.
   - Commit intended public paths only, tag `v<VER>`, and push `origin main` + `origin v<VER>`.
   - Create `Nodi-source-<VER>.zip` from `git archive --format=zip --prefix="Nodi-Browser-<VER>/" -o ... v<VER>`, write **BOM-free** `SHA256SUMS.txt`, and publish `android-v<VER>` with `--target $(git rev-parse HEAD) --latest`. Delete the superseded `android-v<OLD>` release.
2. **Windows Release (`windows-v<VER>`):**
   - Bump `Shared.Version` and assembly versions, build & test, sign `NodiDM-Windows-<VER>.zip` → `.zip.sig` (384 bytes, verified against `UpdatePublic.xml`), build `NodiDM-Setup-<VER>.exe`, and publish `windows-v<VER>` with `--latest=false` (so `releases/latest` always resolves to `android-v*` for the Android CGNAT web fallback!).
3. **Extension Releases (`firefox-v<VER>`, `chrome-v<VER>`, `edge-v<VER>`):**
   - Bump `version` in `Firefox_Extensions/src/manifest.json` and `dataset.nodidmOverlay` in `Firefox_Extensions/src/content.js`, run `python Firefox_Extensions/package.py`, verify `0` YouTube/yt-dlp matches inside `Store-Submission` Chrome/Edge ZIPs, commit source changes, and publish `firefox-v<VER>`, `chrome-v<VER>`, and `edge-v<VER>` (`--latest=false`) using the **full-featured** ZIPs.
4. **Two-Track Sync & Safe-Clean:**
   - Place full-featured binaries + `Unpacked/` + recalculated BOM-free `SHA256SUMS.txt` into `GitHub-Releases/` (update `GitHub-Releases/README.md`).
   - Place Store-Safe packages (`Nodi-Browser-PlayStore-<VER>.apk`, `NodiDM-Chrome-WebStore-<VER>.zip`, `NodiDM-Edge-Addons-<VER>.zip`, `NodiDM-Firefox-AMO-<VER>.zip`) into `Store-Submission/` (update `*GUIDE.md` & `Store-Submission/README.md`).
   - Remove stale APKs/ZIPs from `Project/out/`, `GitHub-Releases/`, and `Store-Submission/`, and mirror everything cleanly to the Cloud Backup (`04-Credentials-And-Keys/` untouched).

## Independent package versions

Do not tie the Setup version to an extension version. Verify each manifest and bridge protocol independently. Keep the primary AMO ZIP separate from the alternate profile in Backup-only/. Keep docs/privacy.html release links version-independent.

Keep nodi-fgs-download-demo.mp4 on each Android Latest release for the stable Play demo URL. Identify reused footage as historical.

## Android appearance and sessions

Choose System, Light, Dark or AMOLED appearance. Set a tab limit of 10 to 30 in Settings → Browser (default 20). Oversized sessions keep the active tab. Control background downloads and resume interrupted transfers. Address suggestions are faster with large bookmark libraries.
