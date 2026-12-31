# Context Handoff Summary

## Project / Task Name
Nodi Browser (`io.nodi.browser`) & NodiDM — Two-Track Release & Android `0.68` Home, motion and backup improvements

## Main Goal
Maintain and ship **Nodi Browser** (Android) and **NodiDM** (Windows + Chrome/Edge/Firefox MV3 extensions) across two strictly separated distribution tracks:
1. **`GitHub-Releases/`** — 100% full-featured direct builds (`targetSdk=34`, self-updater, full media/ad-skip features).
2. **`Store-Submission/`** — 100% marketplace-compliant builds (Google Play `targetSdk=36` AAB/APK without `REQUEST_INSTALL_PACKAGES`/`UpdateJob` and with `HostRules.isPlayStoreBuild == true`; Store-Safe Chrome/Edge MV3 ZIPs).

## Current Status
- **Android `0.68` (`versionCode=68`)** built, visually verified across all 83 Robolectric UI & visual render tests, published to GitHub Releases (`android-v0.68`, `--latest`), and mirrored to `Store-Submission/Google-Play-Store/` (`Nodi-Browser-PlayStore-0.68.aab` + `.apk`) and the owner's Cloud Backup mirror.
- **Windows NodiDM `0.61`** (`windows-v0.61`) and **Chrome / Edge / Firefox Extensions `0.55`** (`chrome-v0.55`, `edge-v0.55`, `firefox-v0.55`) remain active on their independent package versions.
- Previous handoff reported (not rechecked) `0.63` (`Changes in review`); `Nodi-Browser-PlayStore-0.68.aab` is ready for the next Play Console rollout.

```mermaid
flowchart LR
  SRC["Project/src/ (v0.68 Single Source)"] --> GH["./build.ps1 -> GitHub-Releases/"]
  SRC --> PS["./build.ps1 -PlayStore -Bundle -> Store-Submission/"]

  GH --> GHA["Nodi-Browser-0.68.apk (Full, targetSdk=34)"]
  GH --> GHS["Nodi-source-0.68.zip + SHA256SUMS.txt (BOM-free)"]
  GHA --> GHR["GitHub Release: android-v0.68 (--latest)"]

  PS --> PSA["Nodi-Browser-PlayStore-0.68.aab (Store-Safe, targetSdk=36)"]
  PS --> PSV["nodi-fgs-download-demo.mp4 (FGS dataSync Demo)"]

  GHR --> CB["Cloud Backup Mirror (04-Credentials-And-Keys preserved)"]
  PS --> CB
```

## User Requirements
- Compact `30dp` wrap-content pill buttons with crisp visible centered icons across **Bookmarks**, **History**, **Watch later**, **Downloads**, and confirmation dialogs (no oversized stretched buttons or missing icons).
- Clean `18dp` circular selection checkmarks (`selectionBadge`) and standard Android long-press multi-select across all list screens.
- Bottom dock tab badge displays **`current/total`** (e.g. `5/15`) whenever more than 1 tab is open, and `1` for a single tab.
- Zero ANR ("App Not Responding") and zero background CPU/battery drain when the app is minimized or handling up to 5,000 bookmarks/history items.
- Clean two-track release separation (`GitHub-Releases/` vs `Store-Submission/`), old versions pruned, and full sync to the Cloud Backup mirror.

## Final Decisions Already Made
- Never tie Android, Windows Setup, and Browser Extension version numbers arbitrarily; keep independent verified baselines (`Android 0.68`, `Windows 0.61`, `Extensions 0.55`).
- Keep `android-v*` marked `--latest` on GitHub so `UpdateJob` CGNAT fallback (`/releases/latest` + `SHA256SUMS.txt`) always resolves to the latest Android APK.
- Render custom button icons via `smartIconBitmap` + `getScrollX()` compensation inside `Browser.iconBtn(...)` so icons never clip or vanish on `singleLine` Android `Button`s.
- Preserve nested Netscape Bookmark HTML folders (`Parent / Subfolder`) up to `5,000` bookmarks.

## Important Files / Pages / Tables / Items
- **Files:** `Project/AndroidManifest.xml`, `Project/src/Browser.java`, `Project/src/BrowserBars.java`, `Project/src/DownloadSelection.java`, `Project/src/ListUi.java`, `Project/src/Prompt.java`, `Project/src/FilteredClient.java`, `Project/src/HostRules.java`, `Project/src/Transfers.java`, `build.ps1`, `AGENTS.md`.
- **Components:** `Browser.links()`, `Browser.iconBtn()`, `Browser.compactPillBtn()`, `Browser.selectionBadge()`, `BrowserBars.updateTabs(int current, int total)`, `DownloadSelection`, `Transfers` (`foregroundServiceType="dataSync"`).
- **Distribution Paths:** `GitHub-Releases/`, `Store-Submission/Google-Play-Store/`, and the owner's Cloud Backup mirror.

## Latest Changes Done
- Fixed `Browser.iconBtn(...)` missing/clipped icons caused by `Button.setSingleLine(true)` internal `mScrollX` canvas shift (`+getScrollX()` / `+getScrollY()` + cached anti-aliased `smartIconBitmap`).
- Unified `Bookmarks`, `History`, `Watch later`, and `Downloads` multi-select toolbars (`30dp` `WRAP_CONTENT` pills + `18dp` `selectionBadge`) and fixed `ListUi.text()` child-index lookup during selection mode (`ClassCastException` fix).
- Updated `BrowserBars.updateTabs(current, total)` to show `current/total` when `total > 1` (`1` when `total == 1`).
- Hardened ANR & background lifecycle: background `O(N)` `writePool` bulk deletes in `Browser.links()`, `clock.removeCallbacksAndMessages(null)` + `web.pauseTimers()` in `onPause()`, preview bitmap release in `onStop()`, and `w.freeMemory()` on inactive tabs in `onTrimMemory()`.
- Built signed `0.68` GitHub APK + Play Store `targetSdk=36` AAB/APK, passed 3,600 build checks + 83 Robolectric UI/visual tests, published `android-v0.68` (`--latest`), pruned stale `0.67` artifacts, and synced Cloud Backup.

## Problems / Errors Found
- **Resolved:** `ClassCastException` in `ListUi.text()` when `selectionBadge` was inserted at index `0` in `Browser.links()` — fixed by dynamic `LinearLayout` child lookup and pre-insertion reference capture.
- **Resolved:** Invisible icons in `iconBtn` (`All folders`, `All`, `None`, `Delete`, `Clear`, `Download`) caused by `TextView` `singleLine` horizontal `scrollX` offset shifting `onDraw` coordinates off-canvas — fixed and visually verified in `Project/out/robo/*.png`.

## What Must Not Be Changed
- NEVER replace `Project/debug.jks` (`SHA-256: 0d530fd1b95500d38eec171012c6c30096bd6a8b266d875165a2fa85ccbfa69c`) or `windows-key.dpapi`.
- NEVER delete or alter `04-Credentials-And-Keys/` in the Cloud Backup mirror.
- NEVER commit private keys, local paths, or compiled binaries (`*.apk`, `*.aab`, `*.exe`, `*.zip`) to Git.
- NEVER write UTF-8 BOM into `SHA256SUMS.txt` or hardcode version numbers in `Blogger-Privacy-Page-HTML.html`.
- NEVER mix `GitHub-Releases/` (full features) with `Store-Submission/` (store-policy-safe).

## Next Steps For New Agent
- After checking pending releases and used version codes, upload `Store-Submission/Google-Play-Store/Nodi-Browser-PlayStore-0.68.aab` (`versionCode=68`, `targetSdk=36`) for the next production update.
- Always run `./build.ps1`, `./test-ui.ps1`, and visually inspect `Project/out/robo/*.png` before publishing any future Android release.

## Exact Instruction To Continue
You are continuing an existing task. Read `AGENTS.md` and `HANDOFF_SUMMARY.md` first. Do not restart from zero. Continue from the current `0.68` Android / `0.61` Windows / `0.55` Extensions baseline and follow all two-track and signing rules strictly.
