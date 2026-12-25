# NodiDM Windows 0.40

Windows .NET Framework 4.8 · PowerShell 7

- build/NodiDM.exe চালিয়ে HTTPS ভিডিও ফাইলের লিংক দিন। ফাইল Downloads/NodiDM-এ সেভ হয়।
- NodiDM চালু রাখুন। Firefox, Chrome ও Edge স্থানীয় 127.0.0.1:17891 ঠিকানায় সংযোগ করে। আলাদা নিবন্ধন লাগে না। [ইনস্টল নির্দেশনা](../Firefox_Extensions/README.md)
- সরাসরি HTTPS ফাইল, কিউ, বিরতি, শক্তিশালী ETag থাকলে Resume, গতি সীমা, সার্চ, অ্যাকাউন্ট ও About আছে। অন্য উৎসের জন্য আলাদাভাবে যাচাই করা yt-dlp প্রয়োজন হতে পারে। Windows EXE-তে Authenticode সাইনিং বাকি।

## আপডেট

চালুর সময় ও অ্যাপ খোলা থাকলে প্রতি দুই ঘণ্টায় GitHub-এর সর্বশেষ স্থিতিশীল রিলিজ দেখা হয়। Updates চাপলে সঙ্গে সঙ্গে পরীক্ষা হয়। ডাউনলোড শেষ হলে অনুমোদন দিয়ে অ্যাপ ও Firefox হোস্ট একসঙ্গে আপডেট করুন। ZIP ও স্বাক্ষরের SHA-256, প্রকাশনার স্বাক্ষর এবং দুটি EXE-এর সংস্করণ যাচাই হয়। লেখার অনুমতি আছে এমন ফোল্ডারে রাখুন।

রিলিজ তৈরির সময় মালিকের পিসিতে Sign-Update.ps1 দিয়ে Windows ZIP-এর স্বাক্ষর তৈরি করুন। ব্যক্তিগত কী বর্তমান Windows অ্যাকাউন্টের DPAPI সুরক্ষায় History/NodiDM-Signing-এ থাকে। অন্য পিসিতে প্রকাশের আগে সুরক্ষিতভাবে একই কী স্থানান্তর করতে হবে। স্বাক্ষর ফাইলটি ZIP-এর পাশে GitHub-এ দিন।


Run build.ps1 and Package-Release.ps1 with a new NodiDM-Windows-0.40.zip path. Publish the verified ZIP and signature under windows-v0.40. [Tests](../TESTS-0.40.md)
