# Nodi Browser 0.15 • Android 10+

Downloads → Select all দিয়ে বর্তমান তালিকার সব আইটেম বাছুন। লং প্রেস করলে একটি আইটেম দিয়ে বাছাই শুরু হয়। ট্যাপ করে প্রয়োজনমতো টিক বদলান। সার্চ বা বিভাগ বদলালে নির্বাচন বাতিল হয়। ট্র্যাশ আইকন চাপলে নিশ্চিত করার সুযোগ পাবেন।

ডিফল্টভাবে সম্পূর্ণ ফাইল ফোনে থাকবে। Also delete saved files বাছলে তবেই সেগুলো মুছবে। অসম্পূর্ণ কাজ বাতিল হলে আংশিক ফাইল মুছে যাবে। সেভ চলাকালে আইটেমটি রাখা হয়। ফোনের স্টোরেজে ফাইল মুছতে না পারলে রেকর্ড রাখা হয়।

ভিডিও তালিকায় উৎসভেদে আইকন ও তথ্য, সেভ পপআপে উৎস, মাপ, নাম এবং গন্তব্য আছে। আনুমানিক মাপ ডাউনলোডের নিশ্চিত মাপ হিসেবে দেখানো হয় না। ফাঁকা নাম দিয়ে সেভ করা যায় না।

অ্যাপের স্প্ল্যাশে একবার ঢেউ দিয়ে ১.৬ সেকেন্ডে হোমে যাওয়া হয়। Android অ্যানিমেশন স্কেল ও Reduce motion প্রযোজ্য।

## Verification

Run ./build.ps1 and ./test-ui.ps1 using the setup in TESTS-0.11.md. Use TESTS-0.10.md for video checks. API 34 simulation covers filtered selection, deselection, cancellation, retention of saved files, opt-in deletion through a test provider, active and saving tasks, and empty filenames. Previews use sample data. No physical device was attached. Check actual storage behavior, Android upgrade and live sites on device. This is a debug build. Annotation and deprecation warnings, simulator resource ID diagnostics and FFmpeg temporary playlist rename warning remain.

Passed 35 Robolectric tests including compact layouts, Tools and Settings separation, tabs, download filters, bookmarks, history, autofill policy, HLS choices, publishing and restore. Passed filename, QR, host, transfer, player source, MP4 and HLS regression checks. APK SHA-256 6FFF08E4865F66F4EB100E2FBFD55E50E1D4AEA83F149195AACE65FC214E47DC.
