# Changes

## Android 0.71

- Expanded `player.js` video detection to support custom-UI `<video>` players without native `controls`, lowered minimum size threshold to `140×90`, narrowed muted-loop skip to `< 8s`, and traversed open Shadow DOM trees via `queryVideos()` + `e.composedPath()`.
- Added a self-disconnecting `MutationObserver` in `FramePlayer.java` so dynamically injected cross-origin HTTPS `<iframe>` `<video>` players trigger the mode handshake immediately.

## Android 0.70

- Added `BrowseFlow`: single-owner Back/Forward/Stop/Home dispatcher with 2-second double-back exit warning, per-tab loading/cancelled/restoring state, stale-callback rejection, scroll anchor restoration, and bounded speculative background tab loading (`Open in background · Switch`).
- Added `LocalProfile`: atomic guest vs authenticated UID library isolation across scoped history, bookmarks, shortcuts, and tab metadata.
- Added `VisitLog`: Video & Website History tabs with collapsible local-date groups, submitted query recall, bookmark star toggle, long-press actions, and deliberate main-frame playback tracking (`player.js` `nodi:watch-progress` after 5 seconds).
- Added `FolderPanel`: replace-in-place nested Bookmark folder browser with Visual/Compact layout toggle, 6 sort modes, descendant counts, empty folder support, cycle-safe move/rename/delete with Undo, and one-level Back returning to the parent top.
- Added `Settings → Privacy & Data → Browsing controls` feature-flag switches (`flowNavigation`, `flowTabs`, `flowHistory`, `flowBooks`), TabPanel Compact/Grid toggle with **Tab closed · Undo**, and versioned `tabMeta` session persistence.

## Android 0.69

- Added cross-origin HTTPS `<iframe>` video player detection (`FramePlayer` via `WebViewCompat.addDocumentStartJavaScript` + per-tab nonce-authenticated `WebMessageListener`), bringing the floating download trigger to third-party embedded video players without exposing main-frame prompts or DOM.
- Captured `fetch` and `XMLHttpRequest` HLS/DASH playlists (including disguised `.txt` manifest endpoints), broadcast live `Settings → Download button` visibility changes to active embedded frames, and opened the **Media on this page** inspection sheet directly while preserving Play Store restricted-host isolation.

## Android 0.68

Choose System, Light, Dark or AMOLED appearance. Set a tab limit of 10 to 30 in Settings → Browser (default 20). Oversized sessions keep the active tab. Control background downloads and resume interrupted transfers. Address suggestions are faster with large bookmark libraries.

Preserve local bookmarks on merge, handle malformed media types and stop stale player callbacks. Play excludes boot permission and restricts external media downloads.

## Android 0.67

- Swipe the bottom bar to switch tabs with directional motion. History opens and closes smoothly. Reload stays hidden while editing the address and returns after loading. Home uses softer colors and clearer suggestions.
- Nested HTML bookmark exports retain folder levels. Cloud restore merges up to 5,000 bookmarks within the backup size limit, preserving existing local names and folders.

## Android 0.66

- Open Bookmark folders to see the active page highlighted inside its expanded branch. Other branches start collapsed. Tap an arrow to expand or collapse a branch, or a name to filter bookmarks. History and address suggestions now use smaller icons and tighter rows.
- Prevent automatic HTTP retries after HTTPS failures. Preserve pending UI callbacks when pausing and avoid stale bulk saves.

## Android 0.65

- Unified multi-select toolbars and checkboxes across **Bookmarks**, **History**, **Watch later** and **Downloads** with compact 30dp wrap-content pill buttons, crisp centered vector icons (`smartIconBitmap` + `getScrollX()` offset alignment), 18dp circular checkmarks (`selectionBadge`) and standard long-press multi-select activation.
- Updated the bottom navigation tab counter badge (`BrowserBars.updateTabs(current, total)`) to show `current/total` (e.g., `5/15`) whenever more than one tab is open.
- Eliminated main-thread stalls and background battery/memory drain: offloaded bulk bookmark/history removals to background `O(N)` `writePool` tasks, paused WebView JS timers and cancelled `clock` callbacks in `onPause()`, cleared preview bitmaps in `onStop()` and freed inactive WebView memory in `onTrimMemory()`.
- Added HTTP cleartext fallback on `ERR_CONNECTION_REFUSED`, minimal dark error page, pull-to-refresh, bottom-bar swipe tab switching, independent tab back-to-home navigation, Desktop Site 1280px viewport override, 5,000-bookmark capacity with nested HTML subfolder hierarchy and Play Store `targetSdkVersion="36"` App Bundle compliance.

## Android and Windows 0.61

- Android keeps GitHub Latest as a fallback. When it points to another product, the check reports a temporary failure instead of caching an incorrect result for 15 minutes.
- Windows Setup bundles the available Firefox, Chrome and Edge packages independently. This build includes 0.55 for all three. The local connection still uses protocol 1.
- The privacy guide resolves stable downloads per product and keeps release search links available if the API fails. Firefox submission backups have their own directory.

## Extensions 0.55

- Unified Firefox, Chrome and Edge extension packages at `0.55` alongside store-compliant submission archives (`exclude_matches` for restricted streaming domains and deduplicated host permissions).

## Android 0.60

- Added automatic Google Play Store policy isolation (`HostRules.isPlayStoreBuild`): `-PlayStore` builds disable YouTube ad-skip and restricted streaming download hooks while keeping all 222,413 web ad/tracker rules active and preserving 100% full features in direct GitHub APKs.
- Added store-safe extension packaging (`Firefox_Extensions/package.py`) for Chrome Web Store and Edge Add-ons (`exclude_matches` for YouTube domains, deduplicated host permissions, and zero restricted downloader references), updated `PRIVACY.md` to evergreen links, and clarified upstream FFmpeg/yt-dlp open-source licenses in Windows `Setup.cs`.

## Android 0.59

- Hardened **Check for updates** (`UpdateJob`) against mobile carrier CGNAT / shared Wi-Fi GitHub REST API rate limits (`HTTP 403/429`, 60 req/hr per shared IP) with a 15-minute in-memory cache (matching Windows `Updater.cs`) and automatic fallback to GitHub's rate-limit-free `releases/latest` redirect + `SHA256SUMS.txt` digest verification.
- Ignored mid-upload release assets (`state != "uploaded"`), enforced **VPN Kill-Switch** during update checks, and replaced the generic verification error toast with clear network/rate-limit/VPN diagnostics.

## Android 0.58

- Fixed silent Google Sign-In failure by extracting `com.google.android.libraries.identity.googleid.BUNDLE_KEY_ID_TOKEN` (supporting both `TYPE_GOOGLE_ID_TOKEN_CREDENTIAL` and `TYPE_GOOGLE_ID_TOKEN_SIWG_CREDENTIAL`) with automatic fallback to an SHA-1-independent in-app Google OAuth sheet.
- Redesigned **Nodi Cloud Sync** (`Sign in` / `Create account`) with a segmented tab switcher, multicolor vector Google button, icon inputs, password show/hide toggle, inline error/progress banner (never auto-closing on validation errors), profile hero card and cloud account deletion.
- Added live **URL & History Autocomplete** (`UrlSuggestions`) while typing from Home or the top address bar, ranking pinned shortcuts, bookmarks and browsing history with one-tap `↖` address fill and long-press history removal.
- Audited **Privacy & Data** and upgraded **Bookmark backup** to support both Nodi JSON and universal Netscape Bookmark HTML (`.html`) export/import with safe SAF stream fallback, plus upgraded **Clear browsing data** with animated switches and HTML5 site storage cleanup.

## Android 0.57

- Redesigned the bottom navigation bar into a sleek, compact floating crystal-glass capsule dock (removing the cluttered 5-box inner borders) with a glowing mint-jewel center Hub action and a custom vector navigation icon set (`ic_nav_back`, `ic_nav_forward`, `ic_nav_hub`, layered `ic_nav_tabs` card stack with live pill badge, and curved `ic_nav_home`).

## Android 0.56

- Redesigned `WaveIntro` & `splash_back.xml` with a Midnight Sapphire dual-aura backdrop, extended 1.92s duration, live vector logo animation (luminous N-stroke energy pulse + spring-rebound download arrow + glass prism card + orbital sweep), wordmark and compact bottom `jABER-IT™` brand badge.
- Unified the full-window browser backdrop across status bar, top URL bar, page/home canvas and bottom navigation bar (`syncUnifiedBackdrop`), eliminating solid top/bottom cutoff bands and upgrading the top URL bar, Ad/VPN shield pill and bottom dock into floating frosted-glass surfaces with 60fps animated glass icons.

## Android 0.55

- Expanded Home shortcuts to a balanced two-row grid with pinned badges, manual add/edit dialog, host-hide support and optional cloud backup/restore sync, while vertically centering the Home layout without altering user themes.
- Added smooth 60fps upward search-to-URL bar docking motion from Home and redesigned `WaveIntro` with a zero-jump orbital light-arc sweep, specular sheen and portal zoom transition.
- Promoted **Desktop site** and **Ad Shield** directly into **Menu**, removed redundant Refresh from Menu, and unified every boolean option across **Tools**, **Ad Shield**, **VPN Shield** and **Video controls** onto the animated `SettingsPanel` switch.

## Windows 0.55

- Reuse full responses when servers ignore range requests. Isolate blocking segment reads and retry stalled ranges sooner.
- Share one speed limiter across ranges, reduce media progress output and remove the unused legacy transfer loop.

## 0.54

- Android adds Recent shortcuts with local pins and manual entries.
- Windows resumes progress updates in existing dialogs. The extensions check the local bridge on ports 17891–17893 before handing off a transfer, without automatically repeating a submitted download.

## 0.53

- Unified Android, Windows and all three browser extensions at 0.53 with clean separation between brand logos and download action icons.
- Browser extensions show a dedicated download action icon on video players and quality rows while keeping the NodiDM brand mark in popup and card headers.
- Android uses a full-bleed vector adaptive launcher icon without an inner bordered box, aligns cold-boot OS splash and WaveIntro icon dimensions to eliminate startup size jumps, compacts UI chrome and stops idle download/player background polling.
- Windows refreshes Desktop and Start Menu shortcuts and Windows shell icon caches during Setup, in-app updates and startup, stops idle queue/progress timers and fixes Win32 GDI icon handle cleanup.

## Android 0.52

- Rounded the home search field, bottom bar and tab counter. The mint Go arrow keeps its 48 dp touch target without a filled background.
- Hid normal navigation while the keyboard is open and restored it on dismissal. Added hover, focus and touch feedback in regular and private navigation.
- Windows and browser extensions remain at 0.51.

## 0.51

- Android, Windows and all three extensions share the mint N and arrow. Android adds Harbor slate, a 1.5-second splash, sliding panels and a compact Go control with a 48 dp touch target.
- Windows adds multi-selection, batch pause, resume, restart and removal. Cancel keeps the entry. Automatic progress windows follow running transfers including queued starts.
- Windows Setup and the signed in-app update are separate downloads. Firefox remains ZIP-only.

## Android 0.50

- Added the adaptive launcher icon, larger Nodi Browser wordmark, jABER-IT™ footer, updated search field and optional Tidal mint theme.
- Added Ad Shield and VPN indicators. The key tracks the active VPN route, independently of proxy and DNS settings.
- Consolidated panel transitions and retained the parent screen when opening protection controls.
- Centered the exit confirmation and separated the Cancel and Exit colors. Other dialogs retain their existing placement.
- Windows and all browser extensions remain at 0.49.

## 0.49

- Android checks the active app network for VPN access. Ad Shield refreshes the supplementary list with size checks and atomic replacement. GitHub-only update startup now checks for its provider.
- Windows uses the Android artwork throughout the application, system tray, setup and shortcuts. The new per-user installer requires a normal user session. Exit the old copy before installation.
- Firefox, Chrome and Edge use updated icons and version labels. Firefox releases contain the ZIP only.
- The offline connection guide, public downloads, privacy guide and build instructions reflect the current distribution.

## 0.43–0.48

Added the compact overlay, new brand artwork, Ad Shield host rules, proxy and VPN settings, address bar changes, splash animation and panel transitions.

## 0.41–0.42

Introduced the Windows setup guide, browser handoff, privacy documentation and media tool updates. See Git history for earlier changes.
