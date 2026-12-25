# NodiDM Windows 0.30

Windows .NET Framework 4.8 · PowerShell 7

- build/NodiDM.exe চালিয়ে HTTPS ভিডিও ফাইলের লিংক দিন। ফাইল Downloads/NodiDM-এ সেভ হয়।
- Firefox সংযোগের জন্য একই ফোল্ডারে দুইটি EXE রাখুন। স্থায়ী জায়গায় ফোল্ডারটি রেখে PowerShell 7 থেকে ./Register-Firefox.ps1 চালান। এটি বর্তমান ব্যবহারকারীর Firefox Native Messaging নিবন্ধন করে।
- Firefox-এর about:debugging → This Firefox → Load Temporary Add-on থেকে Firefox_Extensions/src/manifest.json নির্বাচন করুন। পপআপে Connect Windows NodiDM চাপুন ও অনুমতি দিন। ভিডিও আইকনে চাপলে হোস্ট কিউতে লিংক পাঠাবে।
- পুনরায় বিল্ড করতে ./build.ps1 চালান। সংস্করণ Shared.cs-এ সেট করা আছে। বার্তার protocol version 1 আলাদা।
- প্রথম বিল্ডে সরাসরি HTTPS ভিডিও, কিউ পুনরুদ্ধার, বিরতি ও শক্তিশালী ETag থাকলে Resume, ফাইল ও ফোল্ডার খোলা, সার্চ, গতি সীমা, তিনটি সমান্তরাল কাজ এবং About আছে। HLS/DASH, রিডাইরেক্ট, অ্যাকাউন্ট, আন্তঃডিভাইস সংযোগ ও সাবস্ক্রিপশন পরবর্তী কাজ। Windows EXE-তে Authenticode সাইনিং করা হয়নি।
- Firefox Android-এর সাধারণ ইনস্টলের জন্য Mozilla অনুমোদিত প্যাকেজ প্রয়োজন। এই বিল্ডের ZIP পরীক্ষার জন্য।
