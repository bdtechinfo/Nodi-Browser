package io.nodi.browser;

final class UiText {
 static boolean bengali(Browser b){
  return "bn".equals(b.getResources().getConfiguration().getLocales().get(0).getLanguage());
 }
 static String local(Browser b,String text){
  if(text==null||!bengali(b))return text;
  switch(text){
   case "Browser":return "ব্রাউজার";
   case "Downloads":return "ডাউনলোড";
   case "Settings":return "সেটিংস";
   case "Back":return "ফিরুন";
   case "BROWSING":return "ব্রাউজিং";
   case "Default browser":return "ডিফল্ট ব্রাউজার";
   case "Choose in Android settings":return "অ্যান্ড্রয়েড সেটিংসে বেছে নিন";
   case "Fast back & forward":return "দ্রুত পেছনে ও সামনে যান";
   case "Keep eligible pages in memory":return "সমর্থিত পৃষ্ঠা মেমরিতে রাখুন";
   case "Tab restore window":return "ট্যাব ফেরানোর সময়সীমা";
   case "Load page images":return "পৃষ্ঠার ছবি লোড করুন";
   case "Search engine":return "সার্চ ইঞ্জিন";
   case "APPEARANCE":return "ডিজাইন";
   case "Home theme":return "হোম থিম";
   case "Page text size":return "পৃষ্ঠার লেখার মাপ";
   case "Reduce motion":return "মোশন কমান";
   case "Minimize browser animations":return "ব্রাউজারের অ্যানিমেশন কমান";
   case "Auto-hide bottom bar":return "নিচের বার নিজে থেকে লুকান";
   case "PRIVACY & DATA":return "গোপনীয়তা ও ডেটা";
   case "Save browsing history":return "ইতিহাস সংরক্ষণ করুন";
   case "Record new visits and recently closed pages":return "নতুন ভিজিট ও সদ্য বন্ধ পৃষ্ঠা মনে রাখুন";
   case "Ad & tracker filter":return "বিজ্ঞাপন ও ট্র্যাকার ফিল্টার";
   case "Applies to new requests":return "নতুন অনুরোধে প্রযোজ্য";
   case "Form autofill":return "স্বয়ংক্রিয় ফর্ম পূরণ";
   case "Use the Android provider":return "অ্যান্ড্রয়েডের সেবা ব্যবহার করুন";
   case "Passwords & autofill":return "পাসওয়ার্ড ও অটোফিল";
   case "Android service settings":return "অ্যান্ড্রয়েড সেবা সেটিংস";
   case "System VPN settings":return "সিস্টেম VPN সেটিংস";
   case "Open Android network settings":return "অ্যান্ড্রয়েড নেটওয়ার্ক সেটিংস খুলুন";
   case "Bookmark backup":return "বুকমার্ক ব্যাকআপ";
   case "Import or export":return "আমদানি বা রপ্তানি";
   case "Clear browsing data":return "ব্রাউজিং ডেটা মুছুন";
   case "VIDEO PLAYER":return "ভিডিও প্লেয়ার";
   case "Download button":return "ডাউনলোড বাটন";
   case "Auto-hide · 3s":return "৩ সেকেন্ড পর লুকান";
   case "Always show":return "সবসময় দেখান";
   case "Hidden":return "লুকানো";
   case "Ask every time":return "প্রতিবার জিজ্ঞেস করুন";
   case "Original files (.zip)":return "মূল ফাইলগুলো (.zip)";
   case "Single video (.ts)":return "একটি ভিডিও ফাইল (.ts)";
   case "HLS format":return "HLS ফরম্যাট";
   case "FILES & QUEUE":return "ফাইল ও সারি";
   case "Save folder":return "সেভ ফোল্ডার";
   case "Parallel downloads":return "একসঙ্গে ডাউনলোড";
   case "Speed per file":return "ফাইলপ্রতি গতি";
   case "Unlimited":return "সীমাহীন";
   case "Completion notification":return "শেষ হলে জানান";
   case "NETWORK & POWER":return "নেটওয়ার্ক ও পাওয়ার";
   case "Auto reconnect":return "আবার সংযোগ করুন";
   case "Retry interrupted transfers":return "থেমে যাওয়া ডাউনলোড আবার চেষ্টা করুন";
   case "Wi-Fi only":return "শুধু Wi-Fi";
   case "Only when charging":return "শুধু চার্জ দেওয়ার সময়";
   case "1 hour":return "১ ঘণ্টা";
   case "6 hours":return "৬ ঘণ্টা";
   case "24 hours":return "২৪ ঘণ্টা";
   case "3 days":return "৩ দিন";
   case "7 days":return "৭ দিন";
   case "Always ask":return "সবসময় জিজ্ঞেস করুন";
   case "Never restore":return "কখনো ফেরাবেন না";
   case "Cancel":return "বাতিল";
   case "ACCOUNT & CLOUD":return "অ্যাকাউন্ট ও ক্লাউড";
   case "Account & Cloud":return "অ্যাকাউন্ট ও ক্লাউড";
   case "ACCOUNT":return "অ্যাকাউন্ট";
   case "CLOUD BACKUP":return "ক্লাউড ব্যাকআপ";
   case "SESSION":return "সেশন";
   case "Sign in or create account":return "সাইন ইন বা নতুন অ্যাকাউন্ট";
   case "Continue with Google":return "Google দিয়ে লগইন করুন";
   case "Sign up with Google":return "Google দিয়ে অ্যাকাউন্ট তৈরি করুন";
   case "Back up bookmarks, history & settings":return "বুকমার্ক, ইতিহাস ও সেটিংস ব্যাকআপ রাখুন";
   case "UPDATES":return "আপডেট";
   case "Automatic update checks":return "স্বয়ংক্রিয় আপডেট যাচাই";
   case "Check GitHub releases in background":return "ব্যাকগ্রাউন্ডে GitHub রিলিজ যাচাই করুন";
   case "Check for updates":return "আপডেট যাচাই করুন";
   case "Install downloaded update":return "ডাউনলোড করা আপডেট ইনস্টল করুন";
   case "Direct downloads from other apps":return "অন্য অ্যাপ থেকে সরাসরি ডাউনলোড";
   case "Allow NodiDM video links":return "NodiDM ভিডিও লিংক অনুমোদন করুন";
   default:return text;
  }
 }
}
