# Nodi 0.38 verification

- Android unsigned build and 47 Robolectric tests passed. Existing resource ID warnings. Player overlay and source tests passed. Extended FFmpeg/video tests passed for MP4, HLS, range recovery, TS and ZIP, including encrypted stream rejection. FFmpeg reported a non-file rename warning.
- Windows builds and five engine checks passed. Selection tests covered separate tags, combined tags and invalid metadata.
- Firefox web-ext lint returned zero errors, warnings and notices. Temporary Firefox installation displayed an overlay on a controlled video page.
- Chromium with the Chrome package and Microsoft Edge with the Edge package sent the sample video through the actual local bridge and download engine in a separate test process. Both files were 1,128,375 bytes and had identical SHA-256 hashes. This test bypassed the WinForms queue.
- Pending checks include the actual installed Windows application, branded Chrome, Firefox download completion, physical Android installation and handoff, Mozilla signing and store distribution. Windows direct media downloads do not cover HLS/DASH. No new performance measurements.
