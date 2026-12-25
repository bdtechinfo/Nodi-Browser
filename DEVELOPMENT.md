# Development and release workflow · 0.31

## Windows

For a public build, run ./build.ps1 -Unsigned and ./test-ui.ps1 -Unsigned. The unsigned APK cannot be installed as an update. For maintainer builds, supply the original Project/debug.jks privately and let apksigner prompt locally, or supply NODI_STORE_PASSWORD and optionally NODI_KEY_PASSWORD through a private process environment. Never pass secrets in a command line, commit or chat.

Use [Windows verification](WINDOWS-TESTS.md) from the workspace root. For a custom SDK use ./build.ps1 -Sdk 'D:\Android\Sdk'. The UI runner expects the SDK under LOCALAPPDATA/Android/Sdk. Keep the APK in Project/out for test-ui.ps1. The separate copy in Releases/0.31 is the published reference. Verify both before distributing. Rebuilds may differ in ZIP timestamps.

## Linux or WSL

1. Read START-HERE.md, BACKLOG.csv and the latest report. Make changes in Project. Use Git for new work and keep the existing Releases folders unchanged.
2. Build on Linux or WSL using Java 21, Linux Android SDK platform 34, build-tools 34.0.0, ECJ 3.38.0, R8 8.9.35, zip, Python 3 and curl. This project uses Bash, not Gradle. See Project/README.md. External tools, raw video recordings and Git history are not included.
3. For the existing scripts use /tmp/android.jar (platform 34), /tmp/ecj.jar, /tmp/r8new.jar and /tmp/android-14 (build-tools directory), or adapt paths in the scripts. Only use trusted SDK and compiler files. For host media tests also install FFmpeg, Chromium and Python Playwright.

~~~bash
cd Project
bash build.sh # use --unsigned without the signing key, output out/Nodi-unsigned.apk
mkdir -p /tmp/robo
(cd /tmp/robo && python3 "$OLDPWD/tests/android-deps.py")
bash tests/android.sh
bash tests/names.sh
bash tests/features.sh
bash tests/run.sh
# Set SAMPLE to a local authorized MP4, at least 10 seconds long
bash tests/media.sh "$SAMPLE"
bash tests/hls.sh "$SAMPLE"
python3 tests/player.py "$SAMPLE"
python3 tests/video_sources.py "$SAMPLE"
~~~

Linux build.sh writes Project/out/Nodi.apk. The Linux commands are retained for development and were not rerun for this cleanup.

## Next release

1. Review [outstanding work](BACKLOG.csv), [test results](TESTS-0.31.md) and Git changes. Use the editable Project directory. Keep Project/debug.jks private.
2. Increase versionCode from 31 and set versionName in Project/AndroidManifest.xml. Settings reads the installed version. Keep the package and certificate for in-place updates.
3. Run the build, Android, player and video tests. Record device evidence separately. Verify installation over the prior version using adb install -r only on an authorized device.
4. Create a new versioned Releases directory with the APK, source ZIP, versioned test report and SHA256SUMS.txt. Exclude keys, credentials, local history and build caches from the source ZIP. Keep previously issued checksums intact.
5. Update the root documentation, BACKLOG.csv and CHANGELOG.md. Run git diff --check. Keep [historical reports](docs/history/) separate.
6. For a portable snapshot, run python Project/tools/export_snapshot.py from the workspace root. By default it reads the current version from Releases and writes a new ZIP there. The optional directory argument selects a different release folder. The exported Copy-to-P.ps1 requires -DestinationRoot and is for manual use from the extracted snapshot only.

## Cleanup

Keep source tests, libraries, licenses, test dependencies and the signing key. After tests finish, temporary classes, native extractions, frames and test screenshots can be regenerated. Do not clean the entire Project/out directory when retaining the local offline tools.

Build Windows with DexTop-File/build.ps1. Run python Firefox_Extensions/package.py to regenerate Chrome and Edge from Firefox source. Lint Firefox_Extensions/src with web-ext. Each product has its own version and tag. Preserve protocol 1 for compatible updates. See TESTS-0.38.md.

For Windows releases, sign the final NodiDM-Windows-<version>.zip with DexTop-File/Sign-Update.ps1 and include its .sig asset in the release and checksums. Keep the private key outside Git.
