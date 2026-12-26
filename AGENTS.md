# Nodi Browser · contributor and agent guide

Canonical repository: https://github.com/bdtechinfo/Nodi-Browser
Shared branch: main. Package: io.nodi.browser. Minimum Android API: 29.

## Start on either PC

1. First use on a PC, clone with git clone https://github.com/bdtechinfo/Nodi-Browser.git and open the cloned directory. Sign in with your own authorized GitHub credentials. Configure Git identity with a verified GitHub noreply email.
2. Read README.md, DEVELOPMENT.md, BACKLOG.csv, CHANGELOG.md and the latest release notes and any local TESTS report. Check the manifest for the current version.
3. Run git status -sb, git remote -v and git fetch origin --prune --tags. Verify the origin owner and repo. If the working tree is clean, switch to main and run git pull --ff-only origin main. Check git rev-parse HEAD against git rev-parse origin/main.
4. Preserve local work. If there are changes or divergence, inspect them before integrating. Never discard user files, force-push, reset hard or push all branches. The original PC can have private legacy history. Never merge it into public branches.
5. For parallel work use separate branches such as feature/download-retry and feature/session-tests. Coordinate overlapping files. Work from updated main, then merge through a pull request.

## Build and test

- Edit Project/src, Project/res and Project/assets. Preserve the existing UI and behavior unless the task explicitly changes them. Use only authorized test media. Respect private browsing and protected streams.
- Windows PowerShell 7, JDK 17, SDK 35, build-tools 35.0.0. The owner keeps the test harness outside the public tree. Restore the private QA archive for full tests. A clean public clone supports unsigned builds. Run ./build.ps1 -Unsigned, ./test-ui.ps1 -Unsigned, node Project/tests/player-sources.cjs and ./test-video.ps1 -Extended -Ffmpeg <path-to-ffmpeg>. See DEVELOPMENT.md for Linux.
- Unsigned APKs are for local verification. Do not publish them. Only the owner signs an update with the original private key. Never generate a replacement production key.
- Report tests actually run, any warnings and remaining real-device checks. Keep the backlog and version report accurate.

## Finish on either PC

1. Review git diff and git status --short. Stage only intended public paths. Inspect git diff --cached --stat, git diff --cached --check and git diff --cached before committing. Scan staged files for private data and local paths.
2. Keep signing material, credentials, chat transcripts, recordings, private research, local paths, generated APKs and build caches out of Git. Never print credentials. Never upload an old local source ZIP. Create public source archives from the reviewed release tag only.
3. For authorized publication, fetch again before pushing. Push the named branch only. If main advanced, integrate on a branch, resolve conflicts and repeat tests. Never overwrite remote changes. Verify the remote commit. Tell the user the branch, commit, test results, and whether the changes are merged into main. The second PC can pull merged changes with git pull --ff-only origin main.
4. Uncommitted files, local tools, signing keys and download history do not sync. Never rely on copying the entire original workspace to another PC.

## Releases

Only publish when the owner requests it. Bump versionCode and versionName together for a new app release. Update README links, CHANGELOG, BACKLOG and the private TESTS-<version>.md. Build from a clean reviewed commit. Verify package, version, alignment and signing certificate against the previous official APK. Tag that commit v<version>. Never move an existing release tag. Use GitHub Releases for Nodi-Browser-<version>.apk, Nodi-source-<version>.zip from git archive, and SHA256SUMS.txt. Verify public links and asset hashes after publishing. Do not commit downloaded releases or local secret files.

## Distribution since 0.49

Create separate android-v, windows-v, firefox-v, chrome-v and edge-v releases. The plain v tag identifies the reviewed source. Keep the Windows updater ZIP and signature together. Publish only a ZIP for Firefox. The owner handles Mozilla submissions. Do not upload private QA archives.
