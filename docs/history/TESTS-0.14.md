# Nodi Browser 0.14 • Android 10+

Settings → Browser → Tab restore window থেকে ১ ঘণ্টা, ৬ ঘণ্টা, ২৪ ঘণ্টা, ৩ দিন, ৭ দিন, Always ask বা Never restore বেছে নিন। ডিফল্ট ৩ দিন। সময় গোনা হয় অ্যাপ শেষবার পেছনে যাওয়ার পর থেকে। চলমান অ্যাপে ফেরার সময় বর্তমান ট্যাব খোলা থাকে। নতুন করে চালুর সময় মেয়াদ শেষ হলে পুরোনো সেশন বাদ যাবে।

Restore tabs দিলে আগের সক্রিয় পেজ খুলবে। অন্য ট্যাব বাছলে সেগুলো লোড হবে। Start fresh শুধু আগের ট্যাবের সেশন বাদ দেয়। হিস্ট্রি, বুকমার্ক, সেটিংস ও ডাউনলোড থাকে। খালি হোম ও প্রাইভেট ট্যাব রিস্টোর তালিকায় আসে না। ০.১৩-এ বন্ধ করা রিস্টোর সেটিং আপডেটের পরেও বন্ধ থাকে। পুরোনো সেশনে সময় না থাকলে প্রথমবার জিজ্ঞেস করে।

আইকন ও স্প্ল্যাশের ধূসর পটভূমিতে হোমের মতো হালকা ঢেউ রয়েছে। Android 12+ এর সংক্ষিপ্ত সিস্টেম স্ক্রিনে ধূসর রং থাকে, তারপর অ্যাপের ঢেউ দেখা যায়। অ্যাপ চালুর ঢেউটি ৭৬০ মিলিসেকেন্ডের। Reduce motion বা Android অ্যানিমেশন বন্ধ থাকলে অ্যাপের নিজস্ব অ্যানিমেশন এড়িয়ে যায়। প্রিভিউ সিমুলেটরের ড্রয়িং থেকে তৈরি। লঞ্চারের মাস্ক, সিস্টেম স্প্ল্যাশ ও অ্যানিমেশন স্কেল ফোনভেদে বদলাতে পারে।

## Verification

Run ./build.ps1 and ./test-ui.ps1 using TESTS-0.11.md for Windows setup. Use TESTS-0.10.md for media checks. Session tests cover expiry boundaries, consent, no loading of old tabs before the decision, legacy timestamps, empty sessions, background resume, external links and preference changes. API 34 simulation. No physical phone attached. AndroidX metadata and deprecation warnings, simulator resource ID diagnostics and the FFmpeg playlist rename warning remain. Test build signed with the original debug key.

Passed 31 Robolectric tests including compact layouts, Tools and Settings separation, tabs, download filters, bookmarks, history, autofill policy, HLS choices, publishing and restore. Passed filename, QR, host, transfer, player source, MP4 and HLS regression checks. APK SHA-256 43D7446C4AA6A24CF1FAE572FA1009B9D6CAD966CBB2F1AF9B41FE54BC22A585.
