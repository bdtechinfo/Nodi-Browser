<div align="center">

<img src="docs/screens/launcher.png" alt="Nodi" width="80">

# Nodi Browser & NodiDM

**Browse on Android. Pick a video on the page. Manage transfers on Windows.**

[![Android](https://img.shields.io/github/v/release/bdtechinfo/Nodi-Browser?filter=android-v*&label=Android&color=16846b&style=flat-square)](https://github.com/bdtechinfo/Nodi-Browser/releases?q=android-v)
[![Windows](https://img.shields.io/github/v/release/bdtechinfo/Nodi-Browser?filter=windows-v*&label=Windows&color=4269bb&style=flat-square)](https://github.com/bdtechinfo/Nodi-Browser/releases?q=windows-v)
[![License](https://img.shields.io/github/license/bdtechinfo/Nodi-Browser?color=8064ba&style=flat-square)](LICENSE)

[Setup](#connect-your-browser) · [Privacy and accounts](PRIVACY.md) · [Build](DEVELOPMENT.md) · [Changes](CHANGELOG.md)

</div>

## Downloads

| Product | Download | What it does |
|---|---|---|
| **Android** | [Nodi-Browser-0.71.apk](https://github.com/bdtechinfo/Nodi-Browser/releases/download/android-v0.71/Nodi-Browser-0.71.apk) | Browse on Android 10+, manage tabs and save supported media. |
| **Windows** | [NodiDM-Setup-0.61.exe](https://github.com/bdtechinfo/Nodi-Browser/releases/download/windows-v0.61/NodiDM-Setup-0.61.exe) | Queue files, resume supported transfers and merge compatible tracks. |
| **Firefox** | [NodiDM-Firefox-0.55.zip](https://github.com/bdtechinfo/Nodi-Browser/releases/download/firefox-v0.55/NodiDM-Firefox-0.55.zip) | Send media to Windows or, with a compatible signed add-on, to Android. |
| **Chrome** | [NodiDM-Chrome-0.55.zip](https://github.com/bdtechinfo/Nodi-Browser/releases/download/chrome-v0.55/NodiDM-Chrome-0.55.zip) | Choose a video on the page and send it to NodiDM on Windows. |
| **Edge** | [NodiDM-Edge-0.55.zip](https://github.com/bdtechinfo/Nodi-Browser/releases/download/edge-v0.55/NodiDM-Edge-0.55.zip) | Use the local download queue from Microsoft Edge. |

## Android 0.71

Improves video download button detection across custom-control players, muted/looping clips (`>= 8s`), open Shadow DOM `<video>` elements (`queryVideos` + `composedPath`), and dynamically inserted HTTPS `<iframe>` players (`FramePlayer` `MutationObserver` handshake).

## Android 0.70

Adds the `NODI_BROWSING_IMPLEMENTATION_PLAN.md` browsing architecture behind reversible **Settings → Privacy & Data → Browsing controls** flags: single-owner Back/Forward/Stop/Home flow (`BrowseFlow`) with 2-second double-back exit confirmation, speculative background tab loading and scroll restoration, compact/grid tab switcher toggle with **Tab closed · Undo**, versioned `tabMeta` session storage, local profile isolation (`LocalProfile`), Video & Website **History** with collapsible date groups (`VisitLog`) and deliberate playback tracking (`player.js`), and replace-in-place **Bookmark folders** (`FolderPanel`) with Visual/Compact modes, 6 sort orders, descendant counts and cycle-safe folder editing.

## Android 0.69

Embedded cross-origin HTTPS video iframes now show the floating download button via an isolated `WebMessageListener` bridge (`FramePlayer`), capturing both direct HTML5 sources and `fetch` / `XMLHttpRequest` HLS or DASH manifests (including disguised `.txt` HLS playlists) and opening the **Media on this page** picker directly while enforcing Play Store restricted-host compliance.

Choose System, Light, Dark or AMOLED appearance. Set a tab limit of 10 to 30 in Settings → Browser (default 20). Oversized sessions keep the active tab. Control background downloads and resume interrupted transfers. Address suggestions are faster with large bookmark libraries.

Lowering the limit leaves existing tabs open. Only the selected number can be restored next time. Bookmark extra tabs first.

Swipe the bottom bar to switch tabs with directional motion. History opens and closes smoothly. Reload stays hidden while editing the address and returns after loading. Home uses softer colors and clearer suggestions.

Nested HTML bookmark exports retain folder levels. Cloud restore merges up to 5,000 bookmarks within the backup size limit, preserving existing local names and folders.

[Address editing preview](docs/screens/address.png)

Open Bookmark folders to see the active page highlighted inside its expanded branch. Other branches start collapsed. Tap an arrow to expand or collapse a branch, or a name to filter bookmarks. History and address suggestions now use smaller icons and tighter rows.

[Folder tree](docs/screens/bookmark-tree.png) · [Suggestions](docs/screens/recent.png) · [History](docs/screens/history.png)

Multi-select across **Bookmarks**, **History**, **Watch later** and **Downloads** uses compact wrap-content pill buttons with centered vector icons, 18dp circular selection checkmarks, long-press selection activation, nested Netscape HTML folder preservation (`Parent / Subfolder`), up to 5,000 bookmarks, recency-ranked URL suggestions with one-tap removal and time-range history cleanup (`Last 7 / 15 / 30 days / All`). When multiple tabs are open, the bottom tab badge displays `current/total` (such as `3/15`), and horizontal swiping across the bottom dock cycles tabs directly. Bulk changes update preferences in order with asynchronous disk writes. Backgrounding pauses media and download UI polling.

If GitHub limits update checks, Nodi checks GitHub Latest. If that points to another product, retry later. An inconclusive check no longer counts as being up to date.

Separates the full-featured GitHub APK from the Google Play Store compliant profile (`-PlayStore`), automatically disabling restricted streaming download/ad-skip hooks when `UpdateFile` is absent while preserving all 222,413 general web ad/tracker rules. **Check for updates** (`UpdateJob`) caches GitHub release responses for 15 minutes, skips mid-upload release assets cleanly, honors **VPN Kill-Switch**, shows specific network/rate-limit diagnostics, and falls back automatically to GitHub's rate-limit-free `releases/latest` + `SHA256SUMS.txt` endpoint whenever carrier CGNAT or shared Wi-Fi exhausts GitHub's 60 req/hr unauthenticated REST API quota.

Typing in the Home search box or top URL bar displays live frosted-glass autocomplete suggestions from your browsing history, bookmarks and pinned shortcuts (with a one-tap `↖` fill button and long-press history removal). **Account & Cloud** features a redesigned segmented **Sign in / Create account** sheet with an official Google sign-in button, fixed Android `CredentialManager` `BUNDLE_KEY_ID_TOKEN` extraction plus universal browser OAuth fallback, password visibility toggle and inline status banners. **Bookmark backup** exports and imports both Nodi JSON and universal Netscape Bookmark HTML (compatible with Chrome, Firefox and Edge).

Home, top URL bar and bottom navigation share a single unified edge-to-edge backdrop with a compact floating crystal-glass bottom capsule dock, a luminous mint-jewel center Hub button and custom vector navigation glyphs (`Back`, `Forward`, `Menu Hub`, layered `Tabs` stack with badge, arched `Home`). Opening Nodi Browser plays a 1.92-second Midnight Sapphire splash featuring an animated vector N-wave energy pulse, spring-rebound download arrow, frosted glass prism emblem and bottom `jABER-IT™` brand badge.

Home sits centered vertically with a two-row **Shortcuts** grid right below the search bar. Tap **Add** to save a custom shortcut name and address, or long-press any tile to pin, unpin, edit, remove or hide it. Pinned shortcuts stay fixed at the front even when history changes or is cleared. Tapping the Home search box glides smoothly upward into the top address bar.

**Menu** puts **Desktop site** and **Ad Shield** up front while removing redundant Refresh, and **Tools**, **Ad Shield**, **VPN Shield** and **Video controls** use the unified animated Settings switch.

The adaptive launcher icon fills OEM masks edge-to-edge without an inner bordered box, and cold-boot hands off seamlessly to the splash screen without resizing. The rounded address field shows a mint Go arrow while typing, and the bottom bar hides when the keyboard opens.

Home shows a shield for ad filtering and a key for the active Android VPN route. Mint means on. Tap either icon to open its controls. Idle download lists and paused video controls stop background polling automatically. Try **Settings → Browser → Home theme → Harbor slate**.

Install the signed APK over your current Nodi Browser. Android asks you to approve installation. Use **Settings → Check for updates** for GitHub builds. Under **Privacy & Data**, adjust filtering, pause it for a site or require an active VPN. Android provides the VPN connection.

<p align="center"><img src="docs/screens/home.png" width="23%" alt="Home shortcuts"> <img src="docs/screens/harbor.png" width="23%" alt="Harbor slate with a typed address"> <img src="docs/screens/settings.png" width="23%" alt="Settings and network controls"> <img src="docs/screens/downloads.png" width="23%" alt="Downloads"></p>

## Windows 0.61

Setup includes the 0.55 extensions for Firefox, Chrome and Edge. Each extension can update independently while it supports the same local protocol. Use Setup to refresh bundled files or Updates to replace just the application and its host.

Use **Ctrl+A** to select all visible downloads or **Ctrl/Shift** for a subset. Resume or pause them together. **Tasks → Restart selected** starts over. Cancel keeps the queue entry. Delete removes entries and partial data while keeping completed files.

Pause downloads and choose **Exit** in the tray menu. Run Setup as a normal user. Keep the media tools selected for supported streams. Use **Updates** for the signed application update. Use Setup to refresh the bundled tools, extension files and offline guide. For older machine-wide installations, migrate to the new per-user installation and avoid running both copies.

![NodiDM with a sample queue](docs/screens/desktop.png)

The preview uses an isolated sample queue. Keep NodiDM running and check the local bridge before sending a download.

## Connect your browser

Setup opens **Connect.html**. Reopen it in the installation folder, normally `%LOCALAPPDATA%\Programs\NodiDM`. Approve access in the browser.

* **Chrome** — go to `chrome://extensions`, enable Developer mode and click **Load unpacked**. Select `Extensions\Chrome` or the extracted Chrome folder containing manifest.json.
* **Edge** — go to `edge://extensions`, enable Developer mode and select **Load unpacked**. Choose `Extensions\Edge` or the extracted Edge folder.
* **Firefox Desktop** — unzip the package. Open `about:debugging#/runtime/this-firefox`, choose **Load Temporary Add-on** and select manifest.json. Setup also includes these files in `Extensions\Firefox\source`. Repeat after restarting Firefox.
* **Firefox Android** — use a compatible signed build from [Mozilla Add-ons](https://addons.mozilla.org/firefox/addon/nodidm-video-downloader/) when available. Allow opening links in apps and install Nodi Browser first. GitHub distributes the Firefox source ZIP only.

Play an authorized video, click the arrow and select a file. Formats, duration and sizes depend on the source. An estimated size may change after merging. Protected streams are unsupported. Try the [MDN sample](https://interactive-examples.mdn.mozilla.net/media/cc0-videos/flower.mp4).

If the menu is missing, grant site access, reload and play the video in a normal window. Reload the extension after updating unpacked files. Android backups and the Windows queue are separate.

[Report a problem](https://github.com/bdtechinfo/Nodi-Browser/issues) with the product version and a public example. Remove account details, tokens and private links first.
