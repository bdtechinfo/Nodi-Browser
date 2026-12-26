# Chrome Web Store Listing — NodiDM Video Downloader

> Last Updated: 2026-12-26

## Store Listing

**Extension Name** [REQUIRED]
NodiDM Video Downloader

**Short Description** [REQUIRED]
Detect playable HTML5 videos on web pages, inspect resolution and file size, and send downloads to NodiDM on Windows in one click.

**Detailed Description** [REQUIRED]
Send web videos and direct media files straight to NodiDM Download Manager on your Windows PC with clear resolution and file-size choices.

FEATURES
• Compact On-Video Download Badge — Shows a minimal button on eligible HTML5 videos without cluttering playback controls
• Quality, Format & Size Preview — Displays detected video resolutions, file formats, byte sizes, and durations before you download
• Multi-Source Detection — Lists multiple quality options on pages that offer several video sources
• Fast Local Desktop Handoff — Sends your chosen download directly to NodiDM on Windows for accelerated multi-segment downloading, pause, and resume
• Privacy First — Never runs in Incognito tabs, contains zero ads or analytics, and never sends your browsing data to external servers

HOW TO USE
1. Install and run NodiDM Download Manager on your Windows PC (available free from https://www.jaberit.com/p/privacy-policy-complete-user-guide-nodi.html)
2. Open any web page with a public or authorized HTML5 video and start playback
3. Click the compact NodiDM badge on the video corner or the NodiDM icon in your browser toolbar
4. Choose your preferred resolution or file format to start downloading in NodiDM

PRIVACY
NodiDM Video Downloader does not collect, store, sell, or transmit any personal information or browsing history. Video metadata is read locally inside your active tab and sent only to the NodiDM application running on your own computer (127.0.0.1) when you click Download. Restricted streaming sites whose Terms of Service prohibit downloading (including YouTube) and DRM-encrypted streams are not supported.

PERMISSIONS
• "Read and change all your data on all websites" — Required to place the download button over playable HTML5 video players on websites you visit and read media file sizes and formats so you can choose a quality before downloading.
• "Connect to 127.0.0.1" — Used exclusively to hand off your selected download link to the NodiDM desktop app running locally on your PC.

SUPPORT
Need help or want to report an issue? Visit our complete visual setup guide at https://www.jaberit.com/p/privacy-policy-complete-user-guide-nodi.html or open an issue at https://github.com/bdtechinfo/Nodi-Browser/issues

Version 0.42 — Added in-popup Privacy Policy & Visual User Guide link, refined compact 27px video badge, and improved multi-source resolution and file-size detection.

**Category** [REQUIRED]
Productivity

**Single Purpose** [REQUIRED]
Detects playable HTML5 video sources on the active webpage and sends user-selected download links to the local NodiDM desktop download manager.

**Primary Language** [REQUIRED]
English

---

## Graphics & Assets (`Store-Submission/Chrome-Web-Store/`)

| Asset | Dimensions | Status | Filename |
|-------|-----------|--------|----------|
| Store Icon [REQUIRED] | 128×128 PNG | ✅ Ready | `icon-128x128.png` |
| Screenshot 1 [REQUIRED] | 1280×800 PNG (24-bit) | ✅ Ready | `screenshot-1-video-quality-picker-1280x800.png` |
| Screenshot 2 [RECOMMENDED] | 1280×800 PNG (24-bit) | ✅ Ready | `screenshot-2-desktop-8segment-queue-1280x800.png` |
| Screenshot 3 [RECOMMENDED] | 1280×800 PNG (24-bit) | ✅ Ready | `screenshot-3-live-3tab-transfer-1280x800.png` |
| Small Promo Tile [RECOMMENDED] | 440×280 PNG (24-bit) | ✅ Ready | `small-promo-tile-440x280.png` |
| Marquee Promo Tile | 1400×560 PNG (24-bit) | ✅ Ready | `marquee-promo-tile-1400x560.png` |
| Submission Package [REQUIRED] | Clean MV3 ZIP | ✅ Ready | `NodiDM-Chrome-WebStore-0.42.zip` |

---

## Permissions Justification (Copy-Paste into CWS Dashboard)

| Permission | Type | Justification |
|------------|------|---------------|
| `activeTab` | permissions | Reads the active tab's URL and title when the user opens the NodiDM toolbar popup to check for downloadable HTML5 media on the current page. |
| `scripting` | permissions | Restores or queries the on-page HTML5 video detector on the active tab when the user clicks the NodiDM toolbar button. |
| `webRequest` | permissions | Inspects HTTP response headers (`Content-Type` and `Content-Length`) of media files loaded in non-incognito tabs so the popup can display accurate video file sizes and formats before downloading. No request bodies, cookies, or browsing history are stored or transmitted. |
| `https://*/*` and `http://*/*` | host_permissions | Allows the content script and media header observer to detect HTML5 `<video>` players across any standard website where a user watches public or authorized videos. Incognito tabs and restricted streaming domains (such as YouTube) are excluded. |
| `http://127.0.0.1/*` | host_permissions | Communicates exclusively with the local NodiDM Windows desktop companion listening on loopback port `127.0.0.1:17891` on the user's own PC when the user clicks Download. |

---

## Privacy & Data Use (CWS Privacy Tab Answers)

**Does the extension collect user data?** No

*(Check ZERO data collection boxes — all media URLs stay in ephemeral local tab memory and only pass to `127.0.0.1` on the user's own machine upon explicit user click. `chrome.storage.sync` and external servers are NOT used.)*

### Data Use Certification (Check all three boxes)
- [x] I certify that my disclosures are true and that data is NOT sold to third parties outside of approved use cases
- [x] I certify that data is NOT used or transferred for purposes unrelated to the item's single purpose
- [x] I certify that data is NOT used or transferred to determine creditworthiness or for lending purposes

**Remote Code:** Select **No, I am not using Remote code.** (All JavaScript is self-contained inside `NodiDM-Chrome-WebStore-0.42.zip`.)

## Privacy Policy

**Privacy Policy URL** [REQUIRED]
https://www.jaberit.com/p/privacy-policy-complete-user-guide-nodi.html

## Notes for Chrome Web Store Reviewers (Copy-Paste into Reviewer Instructions)

```text
NodiDM Video Downloader is the local browser companion for NodiDM Download Manager on Windows (open-source Apache 2.0: https://github.com/bdtechinfo/Nodi-Browser).
1. To test without installing the desktop app: open https://interactive-examples.mdn.mozilla.net/media/cc0-videos/flower.mp4 (or any HTML5 <video> page), play the video, and click the 27px NodiDM badge on the top-right of the video or the toolbar icon. When the desktop app is not running, the popup cleanly shows "PC Offline" and offers "Copy link".
2. To test full desktop handoff: run NodiDM for Windows from https://github.com/bdtechinfo/Nodi-Browser/releases?q=windows-v (listens locally on 127.0.0.1:17891) and click the MP4 row in the popup.
3. Policy compliance: YouTube (youtube.com / youtu.be), DRM/EME encrypted media, and Incognito tabs are explicitly excluded. No remote code, analytics, or external servers are used.
```

## Developer Info

- **Publisher Name:** jABER-IT
- **Homepage URL:** https://www.jaberit.com/p/privacy-policy-complete-user-guide-nodi.html
- **Support URL:** https://github.com/bdtechinfo/Nodi-Browser/issues

## Version History

| Version | Date | Changes | Status |
|---------|------|---------|--------|
| `0.42` | 2026-12-26 | Store-ready MV3 build with embedded Privacy Policy URL (`jaberit.com`), CWS YouTube exclusion guard, 27px video badge, and multi-source metadata | Ready to Submit |
