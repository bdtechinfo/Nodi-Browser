# Nodi Browser 0.11 • UI

| কাজ | কোথায় পাবেন |
|---|---|
| পেজ পড়া, ডেস্কটপ মোড, ঠিকানা বার, কপি, স্ক্রিনশট, ফর্ম সেভ | Tools → Current page |
| ভিডিও নিয়ন্ত্রণ, গতি, ছোট উইন্ডো, পরে দেখা | Tools → Video |
| অফলাইন পেজ, বর্তমান লিংক ডাউনলোড, ফাইল কপি, নোট | Tools → Files & notes |
| বন্ধ ট্যাব বা কপি করা লিংক খোলা | Tools → Navigation |
| সার্চ ইঞ্জিন, হোম থিম ও লেখার আকার | Settings → Browser |
| বুকমার্ক ব্যাকআপ, Android VPN সেটিংস, ফিল্টার, ব্রাউজিং ডেটা মুছা | Settings → Browser → Privacy & data |
| ভিডিও বাটন, HLS ফরম্যাট, ফোল্ডার ও নেটওয়ার্ক | Settings → Downloads |
| এই ট্যাবে কতটি অনুরোধ আটকে গেছে | Home → Ad block |

হোম ও মেনুর শর্টকাট একই কাজ খোলে। ফর্ম সেভের অনুরোধ ও অটোফিল সেবা নির্বাচন আলাদা রাখা হয়েছে। VPN লিংকটি ফোনের নিজস্ব সেটিংস খোলে।

## Windows verification

Run ./build.ps1 with JDK 17 and Android SDK 35. For a new checkout, create Project/out/robo and run python ../../tests/android-deps.py there with Python 3 and curl. Back at the root run ./test-ui.ps1. The simulator writes PNGs in Project/out/robo. The media and transfer checks in TESTS-0.10.md still apply.

The Android API 34 simulation uses 320dp and 390dp layouts. Screenshots contain sample data. Device installation, actual website compatibility, system permissions, cloud providers and native WebView playback still need a phone. The build uses the existing debug identity. Compiler annotation and deprecation warnings remain. Robolectric emits invalid resource ID diagnostics during setup.

Passed 19 Robolectric tests including compact layouts, Tools and Settings separation, tabs, download filters, bookmarks, history, autofill policy, HLS choices, publishing and restore. Passed filename, QR, host, transfer, player source, MP4 and HLS regression checks. APK SHA-256 48CFA97F69B5BE305E96B80F0A90E5E10DEDDF25C372D6E4194605BEFE735A3B.
