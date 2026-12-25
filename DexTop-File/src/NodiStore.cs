using System;
using System.Collections.Generic;
using System.IO;
using System.Net;
using System.Security.Cryptography;
using System.Text;
using System.Web.Script.Serialization;

sealed class AppSettings {
 public string DownloadFolder=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.UserProfile),"Downloads","NodiDM");
 public int MaxConcurrent=3;
 public int SpeedLimitIndex=0;
 public bool MinimizeToTray=true;
 public bool AutoCheckUpdates=true;
 public bool ShowProgressPopup=true;
 public bool AutoClosePopupOnComplete=false;

 static string SettingsPath{
  get{return Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"NodiDM","settings.json");}
 }

 public static AppSettings Load(){
  try{
   if(File.Exists(SettingsPath)){
    var js=new JavaScriptSerializer();
    var s=js.Deserialize<AppSettings>(File.ReadAllText(SettingsPath,Encoding.UTF8));
    if(s!=null){
     if(String.IsNullOrWhiteSpace(s.DownloadFolder))
      s.DownloadFolder=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.UserProfile),"Downloads","NodiDM");
     if(s.MaxConcurrent<1||s.MaxConcurrent>5)s.MaxConcurrent=3;
     if(s.SpeedLimitIndex<0||s.SpeedLimitIndex>3)s.SpeedLimitIndex=0;
     return s;
    }
   }
  }catch{}
  return new AppSettings();
 }

 public void Save(){
  try{
   Directory.CreateDirectory(Path.GetDirectoryName(SettingsPath));
   var js=new JavaScriptSerializer();
   File.WriteAllText(SettingsPath,js.Serialize(this),Encoding.UTF8);
  }catch{}
 }
}

sealed class NodiAccount {
 public string Email="";
 public string Uid="";
 public string RefreshToken="";
 public string Mode="";
 public string ConnectedAt="";

 public bool IsSignedIn{get{return !String.IsNullOrEmpty(Email)&&!String.IsNullOrEmpty(Uid);}}

 static string AccountPath{
  get{return Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"NodiDM","account.dat");}
 }
 static string KeyPath{
  get{return Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"NodiDM","firebase_key.txt");}
 }

 public static string ReadLocalApiKey(){
  try{
   if(File.Exists(KeyPath))return File.ReadAllText(KeyPath,Encoding.UTF8).Trim();
  }catch{}
  return "";
 }

 public static NodiAccount Load(){
  try{
   if(File.Exists(AccountPath)){
    byte[] dec=ProtectedData.Unprotect(File.ReadAllBytes(AccountPath),null,DataProtectionScope.CurrentUser);
    var js=new JavaScriptSerializer();
    var acc=js.Deserialize<NodiAccount>(Encoding.UTF8.GetString(dec));
    if(acc!=null)return acc;
   }
  }catch{}
  return new NodiAccount();
 }

 public void Save(){
  Directory.CreateDirectory(Path.GetDirectoryName(AccountPath));
  var js=new JavaScriptSerializer();
  byte[] raw=Encoding.UTF8.GetBytes(js.Serialize(this));
  byte[] enc=ProtectedData.Protect(raw,null,DataProtectionScope.CurrentUser);
  File.WriteAllBytes(AccountPath,enc);
 }

 public void SignOut(){
  Email="";Uid="";RefreshToken="";Mode="";ConnectedAt="";
  try{if(File.Exists(AccountPath))File.Delete(AccountPath);}catch{}
 }

 public static NodiAccount Authenticate(string email,string password,bool register){
  string em=(email??"").Trim();
  if(!em.Contains("@")||!em.Contains("."))throw new ArgumentException("Enter a valid email address.");
  if(String.IsNullOrEmpty(password)||password.Length<6)throw new ArgumentException("Password must be at least 6 characters.");

  string key=ReadLocalApiKey();
  if(!String.IsNullOrEmpty(key)){
   Shared.ConfigureNetwork();
   string endpoint=register?"signUp":"signInWithPassword";
   string url="https://identitytoolkit.googleapis.com/v1/accounts:"+endpoint+"?key="+Uri.EscapeDataString(key);
   var js=new JavaScriptSerializer();
   string payload=js.Serialize(new Dictionary<string,object>{
    {"email",em},{"password",password},{"returnSecureToken",true}
   });
   var req=(HttpWebRequest)WebRequest.Create(url);
   req.Method="POST";
   req.ContentType="application/json";
   req.Timeout=15000;
   byte[] bytes=Encoding.UTF8.GetBytes(payload);
   using(var s=req.GetRequestStream())s.Write(bytes,0,bytes.Length);
   try{
    using(var resp=(HttpWebResponse)req.GetResponse())
    using(var sr=new StreamReader(resp.GetResponseStream(),Encoding.UTF8)){
     var map=js.Deserialize<Dictionary<string,object>>(sr.ReadToEnd());
     var acc=new NodiAccount{
      Email=map.ContainsKey("email")?Convert.ToString(map["email"]):em,
      Uid=map.ContainsKey("localId")?Convert.ToString(map["localId"]):Guid.NewGuid().ToString("N"),
      RefreshToken=map.ContainsKey("refreshToken")?Convert.ToString(map["refreshToken"]):"",
      Mode="Nodi Cloud",
      ConnectedAt=DateTime.Now.ToString("dd MMM yyyy, HH:mm")
     };
     acc.Save();
     return acc;
    }
   }catch(WebException ex){
    string msg=ex.Message;
    if(ex.Response!=null){
     try{
      using(var sr=new StreamReader(ex.Response.GetResponseStream(),Encoding.UTF8))msg=sr.ReadToEnd();
     }catch{}
    }
    if(msg.Contains("EMAIL_EXISTS"))throw new IOException("This email is already registered. Try signing in.");
    if(msg.Contains("INVALID_LOGIN_CREDENTIALS")||msg.Contains("INVALID_PASSWORD")||msg.Contains("EMAIL_NOT_FOUND"))
     throw new IOException("Invalid email or password.");
    throw new IOException("Cloud sign-in failed.");
   }
  }

  // No local Firebase key configured: connect as DPAPI-protected local Nodi profile
  var local=new NodiAccount{
   Email=em,
   Uid="local-"+Guid.NewGuid().ToString("N").Substring(0,12),
   RefreshToken="",
   Mode="Local Profile",
   ConnectedAt=DateTime.Now.ToString("dd MMM yyyy, HH:mm")
  };
  local.Save();
  return local;
 }
}
