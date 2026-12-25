# NodiDM · Firefox, Chrome ও Edge

Firefox 142+ ডেস্কটপ ও Android-এর জন্য একই উৎস। Chrome ও Edge-এর Windows প্যাকেজে MV3 service worker ব্যবহার হয়। `python Firefox_Extensions/package.py` চালালে তিনটি ZIP ও একটি পরীক্ষামূলক unsigned XPI তৈরি হয়।

- Windows-এ NodiDM চালু করুন। Firefox-এ `about:debugging` → This Firefox → Load Temporary Add-on → `manifest.json`। Chrome ও Edge-এ Developer mode → Load unpacked → ZIP থেকে খোলা ফোল্ডার।
- ভিডিওর বাটনে চাপ দিয়ে তালিকা থেকে একটি ফাইল বেছে নিন। ০.৪০-এ পাওয়া গেলে রেজোলিউশন, ফরম্যাট, সাইজ ও ভিডিওর সময় দেখা যায়। HLS সাইজ আনুমানিক। পিসিতে সরাসরি HTTPS মিডিয়া লিংক স্থানীয় 127.0.0.1:17891 ঠিকানায় যায়। অ্যাপ বন্ধ থাকলে পপআপে PC Offline দেখায়। ব্যক্তিগত ট্যাব বাদ থাকে।
- Android-এ Firefox-এর জন্য Mozilla-স্বাক্ষরিত XPI প্রয়োজন। বাইরের অ্যাপ খুলতে অনুমতি দিন। প্রথম ডাউনলোডে Nodi Browser-এর অনুমতি দিন। Settings → Downloads থেকে নিয়ন্ত্রণ করা যায়।
- Android-এ সরাসরি ফাইল, সমর্থিত HLS ও DASH লিংক ব্যবহার করা যায়। Windows এক্সটেনশনে সরাসরি মিডিয়া ফাইল ব্যবহার করুন। DRM, ব্যক্তিগত লগইন ও কুকি স্থানান্তর সমর্থিত নয়।
- ডাউনলোডের সংযোগের সংস্করণ 1। অ্যাপের প্রকাশনা নম্বরের সঙ্গে এটি বাঁধা নেই। [পরীক্ষা](../TESTS-0.40.md)
