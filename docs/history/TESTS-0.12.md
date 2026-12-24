# Nodi Browser 0.12 • Android 10+

হোমের ৮টি শর্টকাট Library ও Browser বিভাগে আছে। মেনুর ১২টি কাজ Browser, Current page ও Quick actions বিভাগে আছে। থিমের চারটি রঙের সেট ও ঢেউয়ের ব্যাকগ্রাউন্ড অপরিবর্তিত।

ট্যাব তালিকার + দিয়ে নতুন ট্যাব খুলুন। সারির × দিয়ে ওই ট্যাব বন্ধ করুন। উপরের × শুধু তালিকা বন্ধ করে। সবশেষ ট্যাব বন্ধ করলে নতুন হোম খুলবে। হিস্ট্রি চালু থাকলে Tools থেকে শেষ বন্ধ করা পেজ ফিরিয়ে আনা যায়। ট্যাব তালিকায় লিংকের query ও fragment লুকানো থাকে।

## Verification

Run ./build.ps1 and ./test-ui.ps1 using the Windows setup in TESTS-0.11.md. Reproduce the video checks with the commands in TESTS-0.10.md. Inspect Releases/0.12/screens for Robolectric previews with sample data.

API 34 simulation covered shortcut presence and click targets, switching and closing tabs, reopening, bookmarking and editing, confirmations, saved links and HLS format choices. Previews were inspected at 320dp and 390dp. No phone was connected. System pickers, permissions, live websites and physical upgrade behavior remain device checks. Compiler annotation and deprecation warnings and simulator resource ID diagnostics remain. This is a debug-signed test build.

Passed 21 Robolectric tests including compact layouts, Tools and Settings separation, tabs, download filters, bookmarks, history, autofill policy, HLS choices, publishing and restore. Passed filename, QR, host, transfer, player source, MP4 and HLS regression checks. APK SHA-256 A24B3593895BE26C251C791D8DA6AD7EFEF772C0B5F3EE2B05CFEC77540EE433.
