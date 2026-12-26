# NodiDM Browser Extensions · 0.41 (Firefox, Chrome & Edge)

Unified video detection and download handoff extensions for **Mozilla Firefox (Desktop & Android)**, **Google Chrome**, and **Microsoft Edge**.

- **Source & Packaging:** `Firefox_Extensions/src` is the canonical source. Running `python Firefox_Extensions/package.py` generates `NodiDM-Firefox-0.41.zip`, `NodiDM-Chrome-0.41.zip` (Manifest V3), and `NodiDM-Edge-0.41.zip` (Manifest V3). Lint with `npx web-ext lint --source-dir Firefox_Extensions/src`.
- **On-Video Badge & Metadata:** Renders a compact `27px` Nodi wave button over eligible HTML5 and streaming videos. Collects multi-`<source>` candidates, direct media tabs, resolutions, formats, byte sizes, and video durations. Excluded from Incognito / Private windows.
- **Windows Handoff:** Sends user-selected HTTPS URLs to NodiDM Desktop over `http://127.0.0.1:17891` (`protocol 1`). When NodiDM's bundled `yt-dlp` + `FFmpeg 9.0.2` engine is available, offers quality selection (`144p`–`1080p+` and audio) and merges video+audio tracks automatically.
- **Android Handoff (Firefox):** Uses the Mozilla-signed `NodiDM-Firefox-0.41-signed.xpi` package and hands off chosen downloads directly to Nodi Browser (`io.nodi.browser`) via `nodidm://download/v1`.
