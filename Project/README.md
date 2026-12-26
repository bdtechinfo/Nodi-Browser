# Nodi Browser for Android · 0.41

Independent, lightweight Android 10+ (`minSdkVersion 29`, `targetSdkVersion 34`) browser built with pure Android platform APIs, AndroidX WebKit `1.14.0`, and ZXing `3.5.3` (Apache License 2.0).

## Highlights

- **Browsing & UI:** Graphite & Mint wave design, compact 2-column visual tab switcher, fast back/forward page restoration, URL clear & compact navigation bar, ad/tracker domain filter, reading mode, page QR generator, and local notes.
- **Media & HLS Downloads:** Detects direct HTML5 media (`MP4`, `WebM`, `MP3`, `M4A`, etc.) and finite unencrypted HLS playlists (`.m3u8` saved as `.ts` or `.zip` archive). Supports queue limits, speed throttling, Wi-Fi/charging constraints, validator-checked HTTP Range resume, and external `nodidm://download/v1` handoff from Firefox.
- **Isolated Private Window:** Separate `:private` OS process and WebView data directory with cookies, history, autofill, previews, and downloads disabled.
- **Optional Cloud Backup:** Email/Password authentication (Android 10+) and system `CredentialManager` Google Sign-In (Android 14+) backing up bookmarks, non-private history, Watch Later items, notes, and preferences to owner-only Firebase Realtime Database paths.
- **Signed GitHub Updates:** Checks `android-v*` releases, purges stale cached APKs (`<=` installed version), and verifies SHA-256 digests before handing off to Android's package installer.

## Building & Testing

See root [DEVELOPMENT.md](../DEVELOPMENT.md) and [WINDOWS-TESTS.md](../WINDOWS-TESTS.md) for Windows JDK 17 + SDK 35 build commands (`./build.ps1 -Unsigned`, `./test-ui.ps1 -Unsigned`), or run `bash build.sh --unsigned` on Linux. Use only public or authorized test media; DRM-protected and unauthorized copyrighted streams are not supported.
