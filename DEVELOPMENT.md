# Development & Release Workflow · 0.41

## Prerequisites (Windows)

- Windows 10/11 with PowerShell, `.NET Framework 4.8` (`csc.exe`), **JDK 17**, **Android SDK Platform 35**, **Build-Tools 35.0.0**, **Node.js**, and **Python 3**.

## 1. Build & Test Android (`Project/`)

```powershell
./build.ps1 -Unsigned
./test-ui.ps1 -Unsigned
node Project/tests/player-sources.cjs
./test-video.ps1 -Extended
```

-Unsigned APKs (`Project/out/Nodi-Browser-0.41-unsigned.apk`) are for local development and CI testing only. Maintainer release builds use the private original `Project/debug.jks` signing key (`./build.ps1`) and verify the official SHA-256 signing certificate (`0d530fd1b95500d38eec171012c6c30096bd6a8b266d875165a2fa85ccbfa69c`). Never commit signing keys, passwords, or local Firebase/OAuth XML files (`firebase_local.xml`, `google_sign_in.xml`).

## 2. Build & Test Windows (`DexTop-File/`)

```powershell
# Compile NodiDM.exe and NodiDM-Host.exe
./DexTop-File/build.ps1

# Build full offline installer NodiDM-Setup-0.41.exe (requires bundled bin/ffmpeg.exe 9.0.2+ & bin/yt-dlp.exe and signed Firefox XPI)
./DexTop-File/Build-Setup.ps1

# Create RSA-3072 signed in-app update archive (NodiDM-Windows-0.41.zip + .sig)
./DexTop-File/Package-Release.ps1 -OutputZip Releases/0.41/NodiDM-Windows-0.41.zip
```

Run C# acceptance suites under `DexTop-File/tests/` (`EngineTest.cs`, `SelectionCheck.cs`, `UpdateCheck.cs`, `Check.cs`, `UpdaterIntegrationTest.cs`) to validate multi-segment work-stealing, SSRF guards, and cryptographic update verification.

## 3. Build & Lint Browser Extensions (`Firefox_Extensions/`)

`Firefox_Extensions/src` is the primary extension source. Regenerate synchronized Chrome and Edge MV3 packages and archives with:

```powershell
python Firefox_Extensions/package.py
npx web-ext lint --source-dir Firefox_Extensions/src
```

Submit `NodiDM-Firefox-<version>.zip` to Mozilla Add-ons (AMO) to obtain the signed `NodiDM-Firefox-<version>-signed.xpi` before building the final Windows Setup EXE.

## 4. Publishing a Release

1. Bump `versionCode` and `versionName` in `Project/AndroidManifest.xml`, `Shared.Version` / assembly versions in `DexTop-File/src/Shared.cs` & `setup.manifest`, and `"version"` in `Firefox_Extensions/src/manifest.json`.
2. Run all Android, Windows, and extension verification suites and record results in `TESTS-<version>.md`.
3. Update `README.md`, `PRIVACY.md`, `docs/index.html`, `docs/privacy.html`, `CHANGELOG.md`, and `BACKLOG.csv`. Run `git diff --check` and confirm no secrets, binaries, or local machine paths are staged.
4. Publish platform-tagged GitHub releases (`android-v<version>`, `windows-v<version>`, `firefox-v<version>`, `chrome-v<version>`, `edge-v<version>`, plus `v<version>` bridge tag when needed) with `SHA256SUMS.txt` and verify live asset hashes.
