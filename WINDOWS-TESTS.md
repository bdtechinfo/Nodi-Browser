# Windows যাচাই · ০.৪০

PowerShell 7-এ প্রকল্পের মূল ফোল্ডার থেকে চালান। JDK 17, Android SDK 35, build-tools 35.0.0 ও Node.js প্রয়োজন। test-ui.ps1 ডিফল্ট Android SDK ফোল্ডার ব্যবহার করে।

~~~powershell
./build.ps1 -Unsigned
./test-ui.ps1 -Unsigned
node Project/tests/player-sources.cjs
$ffmpeg = (Resolve-Path Project/out/media-tools/node_modules/@ffmpeg-installer/win32-x64/ffmpeg.exe).Path
./test-video.ps1 -Extended -Ffmpeg $ffmpeg
~~~

FFmpeg PATH-এ থাকলে শেষ দুই লাইনের বদলে ./test-video.ps1 -Extended চালানো যায়। স্থানীয় টুলগুলো Project/out/media-tools ও Project/out/robo-তে রাখা হয়েছে। Robolectric-এর lib ও sdk না থাকলে Python 3 এবং curl দিয়ে একবার প্রস্তুত করুন।

~~~powershell
New-Item -ItemType Directory -Force Project/out/robo | Out-Null
Push-Location Project/out/robo
try { python ../../tests/android-deps.py } finally { Pop-Location }
~~~

## প্রকাশিত কপি যাচাই

~~~powershell
Push-Location Releases/0.40
try {
  foreach ($entry in Get-Content SHA256SUMS.txt) {
    $expected, $name = $entry -split '  ', 2
    if ((Get-FileHash -LiteralPath $name).Hash -ne $expected) { throw $name }
  }
} finally { Pop-Location }
~~~

০.৪০ পরীক্ষায় ৪৯টি Android সিমুলেশন, ৩৬০০টি ফাইলনাম কেস, ১৬টি ভিডিও ফরম্যাট, প্লেয়ার এবং ৭টি Windows ৮-সেগমেন্ট ইঞ্জিন পরীক্ষা পাস করেছে। [পূর্ণ ফলাফল](TESTS-0.40.md)। পরীক্ষার ভিডিও নীরব। ফোনে ইনস্টল, শব্দসহ প্লেব্যাক, নেটওয়ার্ক বদল, Autofill এবং Back/Forward পরীক্ষা বাকি।
