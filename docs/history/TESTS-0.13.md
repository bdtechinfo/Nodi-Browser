# Nodi Browser 0.13 • Android 10+

অ্যাড্রেস বারে তীর চিহ্ন দিয়ে ঠিকানা খুলুন। ডান পাশের বোতাম দিয়ে রিলোড করুন। নিচের সংখ্যাটি খোলা ট্যাবের সংখ্যা। ট্যাবের তালিকা খুলতে সংখ্যায় ট্যাপ করুন।

Private মোডে বেগুনি ঠিকানা বার, ব্যাক, নতুন ট্যাব, বর্তমান ট্যাব বন্ধ ও Exit আছে। আলাদা WebView প্রোফাইল, স্ক্রিন ক্যাপচার নিষেধাজ্ঞা, কুকি, অটোফিল ও ডাউনলোডের বিধিনিষেধ আগের মতো রাখা হয়েছে। ওয়েবসাইট ও নেটওয়ার্ক আপনার কার্যকলাপ দেখতে পারে।

ভিডিও চালিয়ে Tools → Video controls খুলুন। প্লে, পজ, দশ সেকেন্ড পিছনে ও সামনে যাওয়া, সময় নির্বাচন, মিউট, লুপ, গতি এবং পিকচার ইন পিকচার ব্যবহার করা যায়। সময় জানা না থাকলে সিক বন্ধ থাকে। ওয়েবসাইটের নিজস্ব প্লেয়ার ও DRM বিধিনিষেধ প্রযোজ্য।

## Verification

Use ./build.ps1 and ./test-ui.ps1 with the setup in TESTS-0.11.md. Run node Project/tests/player-sources.cjs and ./test-video.ps1 with FFmpeg as described in TESTS-0.10.md.

API 34 Robolectric and Node tests cover address editing, tab count, private controls and autofill settings, sample playback state, seek bounds and the previous regression suite. Visual fixtures use an empty private session and synthetic media metadata. No physical Android device was connected. Test upgrades, real pages, keyboard, full screen playback, PiP and WebView-specific behavior on device. Debug certificate retained. Compiler annotation and deprecation warnings and simulator resource ID diagnostics remain.

Passed 23 Robolectric tests including compact layouts, Tools and Settings separation, tabs, download filters, bookmarks, history, autofill policy, HLS choices, publishing and restore. Passed filename, QR, host, transfer, player source, MP4 and HLS regression checks. APK SHA-256 BAD6CB6E20102273D9EEC6A5C2CC7D9D1FB52C4FD5B5D02E556EB7FBDD3B8976.
