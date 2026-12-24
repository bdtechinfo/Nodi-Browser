# Nodi Browser 0.10 • Android 10+ • test build

Package io.nodi.browser, versionCode 10. APK SHA-256 BF9A2CAB3233166616460257A0D3686578DE07D99E602AA4116F4C18D6421563.
Signed with the verified 0.9 debug identity. APK alignment passed. Compiler warnings about deprecated APIs and AndroidX annotation metadata remain.

## Reproduce on Windows with JDK 17, SDK 35, Node and FFmpeg

~~~powershell
node Project/tests/player-sources.cjs
./test-video.ps1 -Ffmpeg "C:\path\to\ffmpeg.exe"
./build.ps1
~~~

- Passed 3,600 filename checks, QR, host filters, 8 MiB interruption, server ignoring ranges and recovery.
- Generated 12 s of video with audio. Measured 320×180 and 00:12. Reassembled 480,115 MP4 bytes from 16 KiB responses. Changed ETag and HTTP 410 left the first 16 KiB intact.
- HLS without a filename extension, master playlist, interrupted TS, ZIP entries and long title passed byte comparisons. FFmpeg decoded the TS without errors. Encrypted test playlist rejected. FFmpeg warned about non-atomic playlist renaming on Windows during generation. Tests read the finished files.
- Simulated player events in Node. Confirmed MIME candidates, source reset after navigation, direct link and protected playback handling. Probes depend on WebView exposing resource metadata.
- No connected phone or emulator. The 0.9 Android simulation results do not cover this release. Original problem sites have not been reproduced. Download requests use the browser user agent without copying login cookies. Login-only, encrypted, live and some multi-track sources remain limited.
- Details hide URL query strings and fragments. Full URLs still exist in local records for retries and can be copied explicitly. Save browsing history controls future visits and closed pages. It does not clear old history, tab restore data or download records.

## ফোনে যাচাই

1. ০.৯ আনইনস্টল না করে আপডেট দিন। বুকমার্ক ও সেটিংস দেখুন।
2. নিজের MP4 ও HLS চালিয়ে ডাউনলোড করুন। TS প্লে করে শব্দ ও সময় মিলিয়ে দেখুন। ZIP-এ মূল অংশগুলো দেখুন।
3. নেটওয়ার্ক বন্ধ ও চালু করে Resume দেখুন। মেয়াদোত্তীর্ণ হলে Get a fresh link ব্যবহার করুন। নতুন লিংকে পুরোনো অংশ মেশানো হবে না।
4. সেভ ব্যর্থ হলে জায়গা খালি করে Save again চাপুন। অ্যাপ বন্ধ করে খুলেও দেখুন। ব্যর্থ হলে স্ট্যাটাস ও সাইটের নাম জানান। ব্যক্তিগত টোকেন পাঠাবেন না।
5. Back/Forward, স্ক্রল, ডামি ফর্মে Android autofill ও প্রাইভেট মোড যাচাই করুন।
