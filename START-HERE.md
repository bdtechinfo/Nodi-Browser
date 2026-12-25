# Nodi Browser · ০.৪০ প্রকল্পের মানচিত্র

প্রথমে [এজেন্ট নির্দেশিকা](AGENTS.md) দেখে main ব্রাঞ্চ সিঙ্ক করুন। সবার আগে [README](README.md) ও [বাকি কাজ](BACKLOG.csv) দেখুন। নতুন কাজের আগে git status দেখে বিদ্যমান পরিবর্তন সংরক্ষণ করুন।

## সক্রিয় ফাইল

| অবস্থান | ব্যবহার |
|---|---|
| Project/AndroidManifest.xml | প্যাকেজ, সংস্করণ, পারমিশন ও অ্যাপের প্রবেশপথ |
| Project/src/Browser.java, BrowserBars.java, TabPanel.java, TabSession.java | ব্রাউজিং, নেভিগেশন, ট্যাব, পুনরুদ্ধার |
| SettingsPanel.java, UiText.java, ListUi.java, Prompt.java, ToolsPanel.java | সেটিংস, ভাষা, তালিকা, ডায়ালগ ও টুলস |
| Project/assets/player.js, VideoPanel.java, MediaLinks.java, MediaInfo.java | ভিডিও শনাক্তকরণ, প্লেয়ার ও মেটাডেটা |
| Transfers.java, Transfer.java, DownloadSelection.java, Filespec.java | কিউ, HTTP, নির্বাচন, নাম ও MediaStore |
| Playlist.java, StreamArchive.java, HlsPicker.java | HLS, TS ও ZIP |
| PrivateWindow.java, PageCache.java, LibraryInfo.java | প্রাইভেট প্রোফাইল, ক্যাশ ও লাইব্রেরি |
| Project/res, Project/lib, Project/assets | রিসোর্স, লাইব্রেরি ও লাইসেন্স |
| Project/tests, Project/tools, Project/handoff | টেস্ট কোড ও পোর্টেবল কপি তৈরির উপকরণ |
| Project/out | স্থানীয় বিল্ড, বর্তমান লগ ও টেস্টে ব্যবহৃত টুল |
| Releases/0.40 | যাচাই করা APK, Windows ZIP, এক্সটেনশন ZIP/XPI, প্রকাশকালীন সোর্স, পরীক্ষার রিপোর্ট ও SHA256SUMS.txt |

টেবিলের Java ফাইলগুলো Project/src-এ। [Project/README](Project/README.md) অ্যাপের সীমা ব্যাখ্যা করে। [Project/replica](Project/replica/) পুরোনো পর্যবেক্ষণ ও রেফারেন্স। বর্তমান পারমিশন দেখুন AndroidManifest.xml-এ।

## রিলিজ ও পুরোনো কাজ

- [পুরোনো পরীক্ষার রিপোর্ট](docs/history/) এবং [০.৪০ রিপোর্ট](TESTS-0.40.md) দেখুন।
- [GitHub Releases](https://github.com/bdtechinfo/Nodi-Browser/releases) থেকে APK ও চেকসাম পাওয়া যাবে। স্থানীয় Releases ও History Git দিয়ে সিঙ্ক হয় না।
- মূল কী ও পাসওয়ার্ড আলাদাভাবে নিরাপদে রাখুন। কেবল অনুমোদিত রিলিজের জন্য মূল কী ব্যবহার করুন।
