# NodiDM Windows 0.61

Exit the old tray app and install as a regular Windows user. Setup defaults to %LOCALAPPDATA%\Programs\NodiDM. It no longer grants all local users permission to change application binaries. Setup does not forcibly close active downloads. For legacy machine-wide deployments, an administrator should retire the old installation and review its permissions separately.

Open Connect.html from the installation folder for instructions. Keep NodiDM running to receive media requests over 127.0.0.1:17891–17893. Supported servers can use up to eight parallel workers. Use Updates for the signed application ZIP. Run full Setup for updated media tools and extension folders.

The 0.61 installer includes [FFmpeg](https://www.ffmpeg.org/) and [yt-dlp](https://github.com/yt-dlp/yt-dlp) for supported media. Each tool retains its own license. The GitHub Firefox package is source only.

[Documentation and support](https://github.com/bdtechinfo/Nodi-Browser)

Each running download can show its own progress window. Enable automatic progress windows under Settings. Cancel pauses and keeps the entry. Use Ctrl+A for the filtered list and Ctrl/Shift for individual selections. Restart discards partial progress and keeps completed files.

Setup reads each extension manifest independently. The runtime checks bridge protocol 1. Installing Setup does not grant browser permissions or replace a store-managed extension.
