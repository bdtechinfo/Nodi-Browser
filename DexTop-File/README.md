# NodiDM for Windows · 0.41

Native Windows `.NET Framework 4.8` 8-segment download accelerator and local browser bridge (`127.0.0.1:17891`).

## Installation & Usage

- **Full Offline Installer (`NodiDM-Setup-0.41.exe`):** Prompts for Windows UAC permission, installs `NodiDM.exe`, `NodiDM-Host.exe`, `Uninstall-NodiDM.exe`, bundled `bin\ffmpeg.exe` (`9.0.2`) + `bin\yt-dlp.exe`, and pre-extracted Chrome, Edge, and Mozilla-signed Firefox extensions under `<InstallDir>\Extensions\`. On completion, launches `Connect.html` in your default browser with one-click copy paths.
- **Downloads & Streaming:** Saves files to `Downloads\NodiDM` by category. Supports up to 8 concurrent HTTP Range segments with dynamic work-stealing, 3-tab live progress dialog (*Download status*, *Speed Limiter*, *Options on completion*), pause/resume with validator verification, and automatic video+Opus/AAC audio MP4 muxing.
- **Browser Connection:** Keep NodiDM running in the system tray. Chrome, Edge, and Firefox extensions connect automatically to `127.0.0.1:17891` using `X-Nodi-Bridge: 1`.

## In-App Updates & Release Packaging

NodiDM checks GitHub Releases (`windows-v*` / `v*`) at startup, every two hours while open, or immediately when clicking **Updates**. Before applying an update, `Updater.cs` verifies both `SHA-256` digests and the `RSA-3072` signature (`NodiDM-Windows-<version>.zip.sig`) against embedded `UpdatePublic.xml`.

Maintainer build commands:
- `./DexTop-File/build.ps1` — Builds `build\NodiDM.exe` and `build\NodiDM-Host.exe`.
- `./DexTop-File/Build-Setup.ps1` — Verifies FFmpeg Opus-to-MP4 muxing, Mozilla XPI signature, and extension versions, then compiles `build\NodiDM-Setup-0.41.exe`.
- `./DexTop-File/Package-Release.ps1 -OutputZip Releases\0.41\NodiDM-Windows-0.41.zip` — Packages and signs the in-app update archive using the owner's DPAPI-protected private key.
