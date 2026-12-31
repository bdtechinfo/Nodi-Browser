# Building Nodi

Use the main branch of https://github.com/bdtechinfo/Nodi-Browser. Pull with git pull --ff-only origin main on a clean checkout. Check the package versions before changing anything.

## Android 0.54

Verify that android-v0.54 offers Nodi-Browser-0.54.apk to 0.53 clients. Check full-bleed adaptive launcher icon rendering, zero-jump splash transition, keyboard dismissal with address focus retained and scroll auto-hide disabled. Confirm that nested protection panels return to their original parent and that reduced motion skips transitions. On the last home tab, check the centered exit prompt with Cancel and Exit.

Use JDK 17, Android SDK 35 and build-tools 35.0.0. Run ./build.ps1 -Unsigned from PowerShell 7. Use -PlayStore for target SDK 35 without the APK installer permission and update components. The GitHub variant targets 34. Outputs go to Project/out. Linux users can inspect Project/build.sh for alternative tooling.

A local Firebase configuration and Google client ID are required for the corresponding account providers. Do not commit local configuration or keys. Only the owner signs with the original keystore. Check package, version code, alignment and the previous certificate before release.

## Windows

Use Windows, PowerShell 7 and .NET Framework 4.8. Run ./DexTop-File/build.ps1. Run python Firefox_Extensions/package.py before making Setup. Supply approved builds of ffmpeg.exe and yt-dlp.exe in DexTop-File/build/bin. Run ./DexTop-File/Build-Setup.ps1. The installer checks MP4 muxing support. Review the licenses and source requirements of distributed binaries whenever changing dependencies.

## Verification and publication

The full QA suite is retained locally by maintainers. A public checkout can build without it. Before publishing, verify the Android simulation, media fixtures, Windows range tests, rollback, archive signing, extension lint and a controlled media handoff. A tag points to a reviewed commit. The desktop updater requires the exact Windows ZIP name and detached signature. Publish Firefox ZIP only. Verify the SHA-256 digest for every asset against GitHub. See [AGENTS.md](AGENTS.md).

## Independent releases

Read each MV3 manifest separately when building Setup. Verify the three embedded manifests in Payload.zip and the protocol 1 health check. Keep Android as GitHub Latest. Verify the five product links in docs/privacy.html both online and with the API rate limited. Keep the alternative Firefox AMO ZIP under Backup-only/.

### Android regression checks for maintainers

Use the local UI harness with `./test-ui.ps1 -TestApk "out/Nodi-Browser-0.68.apk"` (replace the filename with the current candidate, relative to Project). Keep preview builds separate from published artifacts. Check an oversized session with the active tab beyond 30, stale suggestions after rapid edits with 5,000 bookmarks, five queued transfers, video dismissal and cloud merge with local-only bookmarks. Measure input handling separately from suggestion delivery. Confirm background transfers, power, responsiveness and account recovery on a device before claiming runtime coverage.
