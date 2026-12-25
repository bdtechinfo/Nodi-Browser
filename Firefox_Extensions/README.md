# NodiDM Firefox 0.30

Nodi Browser 0.30 বা পরবর্তী সংস্করণে সমর্থিত HTTPS ভিডিওর ওপর ↓ চাপুন। Firefox বাইরের অ্যাপ খোলার অনুমতি চাইতে পারে। Nodi-তে প্রথমবার সরাসরি ডাউনলোড অনুমোদন করুন। Settings → Downloads → Direct downloads from other apps দিয়ে বন্ধ করা যায়। এই অনুমতি অন্য অ্যাপ ও ওয়েবসাইটের NodiDM লিংকের ক্ষেত্রেও প্রযোজ্য।

Firefox 142+। টুলবারে ভিডিও উৎস এবং About। একাধিক উৎস থাকলে সঠিক লিংক বেছে নিন। সরাসরি MP4, WebM, MKV ও অন্যান্য অনুমোদিত ভিডিও এক্সটেনশন এবং ম্যানিফেস্ট লিংক সমর্থিত। সুরক্ষিত, লগইননির্ভর, এক্সটেনশনবিহীন ও অজানা উৎসের সীমাবদ্ধতা আছে। Windows-এর জন্য DexTop-File ফোল্ডারের Native Messaging হোস্ট ব্যবহার করুন।

## স্থানীয় পরীক্ষা

Firefox ডেস্কটপে about:debugging → This Firefox → Load Temporary Add-on থেকে src/manifest.json বেছে নিন। Android-এ ডেভেলপার পরীক্ষার জন্য web-ext run --target=firefox-android ব্যবহার করুন। সাধারণ Firefox Android ইনস্টলের জন্য Mozilla সাইনিং ও বিতরণ প্রয়োজন।

পরীক্ষার জন্য Node.js, jsdom ও web-ext প্রয়োজন। node test.cjs এবং web-ext lint --source-dir src চালান। [পরিকল্পনা](PLAN.md)
