# NodiDM Windows 0.37

Windows .NET Framework 4.8 · PowerShell 7

- build/NodiDM.exe চালিয়ে HTTPS ভিডিও ফাইলের লিংক দিন। ফাইল Downloads/NodiDM-এ সেভ হয়।
- Firefox সংযোগের জন্য একই ফোল্ডারে দুইটি EXE রাখুন। স্থায়ী জায়গায় ফোল্ডারটি রেখে PowerShell 7 থেকে ./Register-Firefox.ps1 চালান। এটি বর্তমান ব্যবহারকারীর Firefox Native Messaging নিবন্ধন করে।
- Firefox-এর about:debugging → This Firefox → Load Temporary Add-on থেকে Firefox_Extensions/src/manifest.json নির্বাচন করুন। পপআপে Connect Windows NodiDM চাপুন ও অনুমতি দিন। ভিডিও আইকনে চাপলে হোস্ট কিউতে লিংক পাঠাবে।
- পুনরায় বিল্ড করতে ./build.ps1 চালান। সংস্করণ Shared.cs-এ সেট করা আছে। বার্তার protocol version 1 আলাদা।
- বর্তমান বিল্ডে সরাসরি HTTPS ভিডিও, কিউ পুনরুদ্ধার, বিরতি ও শক্তিশালী ETag থাকলে Resume, ফাইল ও ফোল্ডার খোলা, সার্চ, গতি সীমা, তিনটি সমান্তরাল কাজ এবং About আছে। HLS/DASH, রিডাইরেক্ট, অ্যাকাউন্ট, আন্তঃডিভাইস সংযোগ ও সাবস্ক্রিপশন পরবর্তী কাজ। Windows EXE-তে Authenticode সাইনিং করা হয়নি।
- Firefox Android-এর সাধারণ ইনস্টলের জন্য Mozilla অনুমোদিত প্যাকেজ প্রয়োজন। এই বিল্ডের ZIP পরীক্ষার জন্য।

## আপডেট

চালুর সময় ও অ্যাপ খোলা থাকলে প্রতি দুই ঘণ্টায় GitHub-এর সর্বশেষ স্থিতিশীল রিলিজ দেখা হয়। Updates চাপলে সঙ্গে সঙ্গে পরীক্ষা হয়। ডাউনলোড শেষ হলে অনুমোদন দিয়ে অ্যাপ ও Firefox হোস্ট একসঙ্গে আপডেট করুন। ZIP ও স্বাক্ষরের SHA-256, প্রকাশনার স্বাক্ষর এবং দুটি EXE-এর সংস্করণ যাচাই হয়। লেখার অনুমতি আছে এমন ফোল্ডারে রাখুন।

রিলিজ তৈরির সময় মালিকের পিসিতে Sign-Update.ps1 দিয়ে Windows ZIP-এর স্বাক্ষর তৈরি করুন। ব্যক্তিগত কী বর্তমান Windows অ্যাকাউন্টের DPAPI সুরক্ষায় History/NodiDM-Signing-এ থাকে। অন্য পিসিতে প্রকাশের আগে সুরক্ষিতভাবে একই কী স্থানান্তর করতে হবে। স্বাক্ষর ফাইলটি ZIP-এর পাশে GitHub-এ দিন।


Release 0.37: Windows and Android use platform-specific release selection. The paired stable tag provides a signed Windows ZIP and signed APK for legacy clients. Run Package-Release.ps1 with -OutputZip pointing to a new NodiDM-Windows-0.37.zip after building; it enforces build/ executable paths and verifies the signature. See ../TESTS-0.37.md.