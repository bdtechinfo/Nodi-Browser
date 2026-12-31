# Context Handoff Summary

## Project / Task Name
Nodi Browser (`io.nodi.browser`) & NodiDM — Two-Track Release & Android `0.69` Cross-Origin Embedded Video (`FramePlayer`), Appearance, Tab Limit & Background Download Lifecycle

## Main Goal
Maintain and ship **Nodi Browser** (Android) and **NodiDM** (Windows + Chrome/Edge/Firefox MV3 extensions) across two strictly separated distribution tracks:
1. **`GitHub-Releases/`** — 100% full-featured direct builds (`targetSdk=34`, self-updater, full media/ad-skip features).
2. **`Store-Submission/`** — 100% marketplace-compliant builds (Google Play `targetSdk=36` AAB/APK without `REQUEST_INSTALL_PACKAGES`/`UpdateJob`/`RECEIVE_BOOT_COMPLETED` and with `HostRules.isPlayStoreBuild == true`; Store-Safe Chrome/Edge MV3 ZIPs).

## Current Status
- **Android `0.69` (`versionCode=69`)** built, visually verified across all 84 Robolectric UI & visual render tests + Node JS player suite, published to GitHub Releases (`android-v0.69`, `--latest`), and mirrored to `Store-Submission/Google-Play-Store/` (`Nodi-Browser-PlayStore-0.69.aab` + `.apk`) and the owner's Cloud Backup mirror.
- **Windows NodiDM `0.61`** (`windows-v0.61`) and **Chrome / Edge / Firefox Extensions `0.55`** (`chrome-v0.55`, `edge-v0.55`, `firefox-v0.55`) remain active on their independent package versions.
- `Store-Submission/Blogger-Privacy-Page-HTML.html` is up to date locally; remember to paste into the live Blogger page if any local HTML edits were not yet published online.

```mermaid
flowchart LR
  SRC["Project/src/ (v0.69 Single Source)"] --> GH["./build.ps1 -> GitHub-Releases/"]
  SRC --> PS["./build.ps1 -PlayStore -Bundle -> Store-Submission/"]

  GH --> GHA["Nodi-Browser-0.69.apk (Full, targetSdk=34)"]
  GH --> GHS["Nodi-source-0.69.zip + SHA256SUMS.txt (BOM-free)"]
  GHA --> GHR["GitHub Release: android-v0.69 (--latest)"]

  PS --> PSA["Nodi-Browser-PlayStore-0.69.aab (Store-Safe, targetSdk=36)"]
  PS --> PSV["nodi-fgs-download-demo.mp4 (FGS dataSync Demo)"]

  GHR --> CB["Cloud Backup Mirror (04-Credentials-And-Keys preserved)"]
  PS --> CB
```

## User Requirements
- Show the floating video download icon inside cross-origin HTTPS embedded `<iframe>` video players (such as third-party anime/streaming hosts) as well as main-frame HTML5 `<video>` players, capturing HLS/DASH playlists fetched via `fetch`/`XHR`.
- Support `System`, `Light`, `Dark`, and `AMOLED` appearance modes, configurable `10–30` tab limit (default `20`), directional tab-swipe motion, collapsible Bookmark folder tree (auto-expanding active tab's folder), compact minimal URL history rows/icons, and background download exit/notification controls.
- Keep clean two-track release separation (`GitHub-Releases/` vs `Store-Submission/`), prune old duplicate versions, and sync everything to the Cloud Backup mirror.

## Final Decisions Already Made
- Keep independent verified package baselines (`Android 0.69`, `Windows 0.61`, `Extensions 0.55`).
- Keep `android-v*` marked `--latest` on GitHub so `UpdateJob` CGNAT fallback (`/releases/latest` + `SHA256SUMS.txt`) always resolves to the latest Android APK, and retain `nodi-fgs-download-demo.mp4` on Android Latest.
- Cross-origin embedded frames communicate strictly over per-WebView nonce-authenticated `WebViewCompat.addWebMessageListener` (`FramePlayer.java`), never auto-start transfers without opening the **Media on this page** sheet, stay disabled in `PrivateWindow`, and enforce `HostRules.isPlayStoreBuild` restricted-host checks.

## Important Files / Pages / Tables / Items
- **Files:** `Project/AndroidManifest.xml`, `Project/src/FramePlayer.java`, `Project/assets/player.js`, `Project/src/Browser.java`, `Project/src/Appearance.java`, `Project/src/SettingsPanel.java`, `Project/src/Transfers.java`, `Project/src/HostRules.java`, `build.ps1`, `AGENTS.md`.
- **Components:** `FramePlayer.attach()`, `FramePlayer.handleMessage()`, `FramePlayer.broadcastMode()`, `Browser.showMedia()`, `Appearance`, `TabSession`, `Transfers` (`foregroundServiceType="dataSync"`).
- **Distribution Paths:** `GitHub-Releases/`, `Store-Submission/Google-Play-Store/`, and the owner's Cloud Backup mirror.

## Latest Changes Done
- Completed and hardened `FramePlayer.java` + `Project/assets/player.js` for cross-origin HTTPS `<iframe>` video detection: early `loadedmetadata`/`canplay`/`DOMContentLoaded` handshake, `fetch`/`XMLHttpRequest` HLS & disguised `.txt` manifest capture, live `Settings → Download button` mode broadcast (`FramePlayer.broadcastMode`), direct **Media on this page** sheet presentation, and `WebView` lifecycle cleanup (`FramePlayer.clear`).
- Added JS player unit assertions (`Project/tests/player-sources.cjs`) and Robolectric security/UI test `embeddedFramePlayerSecurityAndMediaSheet` (`84/84` tests passing).
- Built signed `0.69` GitHub APK + Play Store `targetSdk=36` AAB/APK, safe-cleaned temporary Codex attachments and retired `0.67`/`0.68` build duplicates, published `android-v0.69` (`--latest`), and synced Cloud Backup.

## Problems / Errors Found
- **Resolved:** Codex hit `usage_limit_exceeded` mid-turn at 16:43 leaving `FramePlayer.java`, `player.js`, `Browser.java`, `.codex-attachments/`, and `History/Retired-067-after-068/` unfinished — completed, tested, cleaned, and released as `0.69`.

## What Must Not Be Changed
- NEVER replace `Project/debug.jks` (`SHA-256: 0d530fd1b95500d38eec171012c6c30096bd6a8b266d875165a2fa85ccbfa69c`) or `windows-key.dpapi`.
- NEVER delete or alter `04-Credentials-And-Keys/` in the Cloud Backup mirror.
- NEVER commit private keys, local paths, or compiled binaries (`*.apk`, `*.aab`, `*.exe`, `*.zip`) to Git.
- NEVER write UTF-8 BOM into `SHA256SUMS.txt` or hardcode version numbers in `Blogger-Privacy-Page-HTML.html`.
- NEVER mix `GitHub-Releases/` (full features) with `Store-Submission/` (store-policy-safe).

## Next Steps For New Agent
- Upload `Store-Submission/Google-Play-Store/Nodi-Browser-PlayStore-0.69.aab` (`versionCode=69`, `targetSdk=36`) to Google Play Console when ready for the next store rollout, and ensure the latest `Store-Submission/Blogger-Privacy-Page-HTML.html` is pasted on Blogger if not yet updated live.
- Always run `node Project/tests/player-sources.cjs`, `./build.ps1`, `./test-ui.ps1`, and visually inspect `Project/out/robo/*.png` before publishing any future Android release.

## Exact Instruction To Continue
You are continuing an existing task. Read `AGENTS.md` and `HANDOFF_SUMMARY.md` first. Do not restart from zero. Continue from the current `0.69` Android / `0.61` Windows / `0.55` Extensions baseline and follow all two-track and signing rules strictly.
