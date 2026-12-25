# Nodi Browser 0.30 • Android 10+
Experimental independent browser. Install the debug APK for testing only. Not affiliated with UC. Normal-mode local preferences store history, download URLs (which may contain sensitive tokens), tabs and bookmarks. Use public test files. Firebase account backup and restore are available in Settings.

## Current behavior

See the [workspace guide](../README.md) and [release history](../CHANGELOG.md). The Android test build uses versionCode 30. The Windows build uses JDK 17 and SDK 35. The Linux instructions below are separate.

Finite MPEG-TS HLS supports explicit and chained byte ranges when the server supplies matching 206 responses. Nested variant playlists can be archived without a filename extension. Damaged packets and mismatched ranges are rejected. An expired link needs a fresh authorized source. Partial data stays separate. A failed ZIP attempt starts over. Signed links with recognized token parameters are excluded from automatic browser history and persisted tab lists. Download records and explicit bookmarks can still contain sensitive URLs.

## Build
Use Java 21, Eclipse ECJ 3.38.0, Android SDK platform 34 and Linux build-tools 34.0.0, zip and keytool. Set ECJ to the compiler jar, ANDROID_JAR to android.jar, BUILD_TOOLS to the build-tools directory. Run bash build.sh. Use --unsigned for a development build or restore the original debug.jks privately for signing. The script verifies the signing certificate before writing out/Nodi.apk. On Windows see ../README.md. Keep the signing key private. A new debug key cannot update a differently signed build.

## Verification
Run bash tests/run.sh with Python 3. Run python tests/player.py /path/to/sample.mp4 with Python Playwright and /usr/bin/chromium. The latter tests the exact JS asset on a local intercepted video page. No device test has been performed.
On Android, open https://www.w3schools.com/html/html5_video.asp and play the first video. Tap the circular arrow at right, inspect the domain and name, confirm, and use Downloads to inspect progress and open the file. Repeat with a larger direct HTTPS file to test Pause and Resume.

## Scope
Top-level ordinary HTML videos with direct public HTTPS media links. Finite unencrypted HLS playlists with MPEG-TS segments can be saved as .ts. No DRM, live HLS, fMP4 playlist conversion, authenticated media, cross-origin embedded players, VPN, account sync, ad acceleration, or AI services. Wi-Fi and charging waits are bounded to 30 minutes per wait, subject to Android background limits. Resume requires a validator and valid range response. The engine copies from private temporary storage to Downloads on completion, so free space must accommodate both. Browser tabs restore URLs only. The replica folder contains reference observations and fixtures, not a list of shipped features.

Run bash tests/hls.sh /path/to/sample.mp4 with ffmpeg and ffprobe to test segment recovery. Player detection can present page-level file and playlist candidates even with multiple video elements. Verify the source before confirming. The Android UI, storage and device-specific media formats still need on-device testing.

## Media coverage
Run bash tests/media.sh /path/to/sample.mp4 for byte comparison on 16 synthetic video containers and HLS/DASH archives. See [0.30 verification](../TESTS-0.30.md). Direct filenames use response metadata and a bounded header inspection. Unknown containers may be saved as .bin. No transcoder ships in the app. The test fixture generator uses ffmpeg only on the development computer.
Static DASH SegmentList or SegmentTemplate with a finite SegmentTimeline and finite HLS are supported as ZIP archives, not offline players. Only relative, simple same-host folder layouts are supported. ZIP contains original manifests (may include signed URLs) and all referenced renditions; size may be large. Partial ZIP jobs require restart. No protected, live, remote BaseURL or unlimited timeline support. Joined TS is an optional, separate HLS mode. HTTP test fixtures run on loopback; app downloads require HTTPS.
Duplicate choices apply to names in Nodi's records. Overwrite requests remove the selected prior copy only after a new file is saved. External name collisions are left to MediaStore. Recovered tasks open paused. Test with non-sensitive data. Release builds, proprietary UC services and physical device verification are not included.

## Historical notes

The following sections describe earlier versions.

## 0.4
Graphite interface with vector controls, contour backdrop, animated sheets, search shortcuts, four home palettes and scroll-aware bottom bar. Settings > Downloads > Download button: Auto-hide after 3s / Always show / Hidden. The compact button returns on pointer interaction or pause. HLS behavior is configurable; ZIP saves original playlists and segments, TS joins compatible MPEG-TS segments only.
Run bash tests/names.sh to verify 3600 filename cases. Previously cleaning a long title before adding the suffix could push the suggested filename above 95 characters. The first tap cleaned it again and returned before enqueue. The same normalization now applies to the initial value, edit preview and submission. tests/hls.sh verifies the long-title output against the original TS payload.
No Android emulator or USB device was available. Android UI rendering, MediaStore and live site compatibility need device tests. Use only public authorized material.

## 0.5 additions
- Private window uses an isolated Android process and a dedicated WebView directory. It disables cookies, DOM storage, downloads, autofill, previews and Nodi history. Private windows are stacked (Close returns to the previous one). Site compatibility is limited. Not a VPN, a forensic eraser or an anonymity guarantee. Exit before handing the phone to someone else.
- Ad & tracker filtering uses a small bundled domain set, not a comprehensive ad blocker. It never filters top-level requests. Main menu > Ad block controls normal tabs. Private windows inherit that setting at startup.
- Choose QR code to generate a page QR or decode an existing image. No camera or background scanning. This build bundles ZXing core 3.5.3 under Apache 2.0 in lib/. See assets/NOTICE.txt.
- Tools adds reading mode, screen capture, picture-in-picture where Android permits, manually copying a file to a selected Android document provider, system VPN settings, and local notes with optional Android speech input. Dictation depends on the user's provider. Translation asks before sending a page URL to Google. No proprietary backend, AI meeting summaries or automatic account sync.
- The home screen search widget opens search or downloads. Android decides whether to offer Nodi as default. Incoming HTTP addresses are upgraded to HTTPS. Set the image, tab recovery, Wi-Fi, charging and per-transfer speed preferences under Settings.
- Download speed limits throttle file writes approximately; network buffers and playlist metadata can briefly exceed the target. Queue processing starts the oldest eligible entry first. Wi-Fi detection uses active-network transport, which may be obscured by VPNs.
- Test using bash tests/features.sh. For the Android simulation run build.sh first. Download test dependencies with (mkdir -p /tmp/robo && cd /tmp/robo && python /absolute/path/to/tests/android-deps.py), then run bash tests/android.sh from this repo. This uses Robolectric 4.14.1 under Java 21 with Android API 34 and the packaged resources. Android service and provider interactions are simulated. The source archive excludes signing credentials.

## 0.6 changes
- Browser and Downloads settings tabs, grouped list rows and animated accessible switches. Saved links show the host and path. Long press for actions.
- Recent HTTPS sources from page resource timing and WebView resource callbacks help with blob players. Confirm the host and filename because candidates may include ads or unrelated media. Scan again after playback starts or enter a direct HTTPS link. This cannot reconstruct every segmented stream or renew expired links.
- Run python tests/video_sources.py /path/to/sample.mp4 for the multi-player regression. Run bash tests/android.sh for simulated settings, queue and storage checks. The reported site was not tested.

## 0.7
See replica/status-07.md for audit and limitations. AndroidX WebKit 1.14.0 classes.jar from Google's Maven repository is bundled with its Apache license in lib. Set R8 to the R8 8.9.35 jar for D8 when using build tools 34 (the older bundled D8 fails on WebKit classes). Enable fast back/forward only on WebView providers advertising support. Normal HTTP cache semantics remain unchanged.

## 0.8
Media on this page shows per-source dimensions, size and duration. Opening the sheet probes public HTTPS sources using three background workers, with bounded manifest and media reads. HLS estimates use bandwidth or a segment sample, so an estimate may differ significantly from the final download. Rates exclude archive overhead. Filename hints are lower confidence. Some servers reject range requests, redirects, or metadata access. Unsupported formats will show unknown fields. See replica/status-08.md.

## 0.9
The HLS picker describes the single MPEG-TS file and original ZIP archive options in English or Bengali. Use Settings > Downloads > HLS format to choose a default or ask each time. Output selection is followed by a separate download confirmation. No transcoding is performed.
