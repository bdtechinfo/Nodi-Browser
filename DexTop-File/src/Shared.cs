using System.Net;
using System;
using System.IO;
using System.Text.RegularExpressions;
using System.Reflection;
using System.Runtime.InteropServices;
[assembly: AssemblyVersion("0.55.0.0")]
[assembly: AssemblyFileVersion("0.55.0.0")]
[assembly: AssemblyInformationalVersion("0.55")]
static class Shared {
 [DllImport("shell32.dll",CharSet=CharSet.Unicode)]
 static extern void SHChangeNotify(int wEventId,uint uFlags,string dwItem1,string dwItem2);
 const int SHCNE_UPDATEITEM=0x00002000;
 const int SHCNE_ASSOCCHANGED=0x08000000;
 const uint SHCNF_PATHW=0x0005;
 const uint SHCNF_IDLIST=0x0000;
 const uint SHCNF_FLUSHNOWAIT=0x3000;

 public const string Version="0.55";
 public const string PrivacyUrl="https://www.jaberit.com/p/privacy-policy-complete-user-guide-nodi.html";
 public static readonly string Inbox=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"NodiDM","Inbox");

 public static void NotifyShellIconsChanged(params string[] paths){
  try{
   if(paths!=null){
    foreach(string p in paths){
     if(!String.IsNullOrEmpty(p)&&(File.Exists(p)||Directory.Exists(p)))
      SHChangeNotify(SHCNE_UPDATEITEM,SHCNF_PATHW|SHCNF_FLUSHNOWAIT,p,null);
    }
   }
   SHChangeNotify(SHCNE_ASSOCCHANGED,SHCNF_IDLIST|SHCNF_FLUSHNOWAIT,null,null);
   try{
    string sys=Environment.GetFolderPath(Environment.SpecialFolder.System);
    string ie4=Path.Combine(sys,"ie4uinit.exe");
    if(File.Exists(ie4))
     System.Diagnostics.Process.Start(new System.Diagnostics.ProcessStartInfo(ie4,"-show"){UseShellExecute=false,CreateNoWindow=true});
   }catch{}
  }catch{}
 }

 public static void RefreshExistingShortcuts(string currentExe,bool force=false){
  if(String.IsNullOrEmpty(currentExe)||!File.Exists(currentExe))return;
  string stampFile=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"NodiDM","icon-sync.txt");
  string desiredStamp=Version+"|"+Path.GetFullPath(currentExe);
  if(!force){
   try{
    if(File.Exists(stampFile)&&String.Equals(File.ReadAllText(stampFile).Trim(),desiredStamp,StringComparison.OrdinalIgnoreCase))
     return;
   }catch{}
  }
  string workDir=Path.GetDirectoryName(currentExe)??"";
  string uninstExe=Path.Combine(workDir,"Uninstall-NodiDM.exe");
  var updated=new System.Collections.Generic.List<string>();
  bool exeTouched=false;

  Type shellType=null;object shell=null;
  try{shellType=Type.GetTypeFromProgID("WScript.Shell");if(shellType!=null)shell=Activator.CreateInstance(shellType);}catch{}

  Action<string,string,string,string> fixLnk=(lnkPath,targetExe,desc,args)=>{
   if(String.IsNullOrEmpty(lnkPath)||!File.Exists(lnkPath)||shell==null)return;
   try{
    object sc=shellType.InvokeMember("CreateShortcut",BindingFlags.InvokeMethod,null,shell,new object[]{lnkPath});
    Type scType=sc.GetType();
    string oldTarget=(scType.InvokeMember("TargetPath",BindingFlags.GetProperty,null,sc,null) as string)??"";
    string oldIcon=(scType.InvokeMember("IconLocation",BindingFlags.GetProperty,null,sc,null) as string)??"";
    if(!oldTarget.EndsWith("\\NodiDM.exe",StringComparison.OrdinalIgnoreCase)&&!oldTarget.EndsWith("\\Uninstall-NodiDM.exe",StringComparison.OrdinalIgnoreCase))return;
    string wantIcon=targetExe+",0";
    if(!force&&String.Equals(oldTarget,targetExe,StringComparison.OrdinalIgnoreCase)&&String.Equals(oldIcon,wantIcon,StringComparison.OrdinalIgnoreCase))return;
    scType.InvokeMember("TargetPath",BindingFlags.SetProperty,null,sc,new object[]{targetExe});
    scType.InvokeMember("WorkingDirectory",BindingFlags.SetProperty,null,sc,new object[]{workDir});
    scType.InvokeMember("IconLocation",BindingFlags.SetProperty,null,sc,new object[]{wantIcon});
    if(!String.IsNullOrEmpty(desc))scType.InvokeMember("Description",BindingFlags.SetProperty,null,sc,new object[]{desc});
    if(args!=null)scType.InvokeMember("Arguments",BindingFlags.SetProperty,null,sc,new object[]{args});
    scType.InvokeMember("Save",BindingFlags.InvokeMethod,null,sc,null);
    File.SetLastWriteTimeUtc(lnkPath,DateTime.UtcNow);
    updated.Add(lnkPath);
   }catch{}
  };

  foreach(var sf in new[]{Environment.SpecialFolder.DesktopDirectory,Environment.SpecialFolder.CommonDesktopDirectory}){
   try{
    string d=Environment.GetFolderPath(sf);
    if(!String.IsNullOrEmpty(d))fixLnk(Path.Combine(d,"NodiDM.lnk"),currentExe,"NodiDM 8-Segment Download Manager","");
   }catch{}
  }
  foreach(var sf in new[]{Environment.SpecialFolder.Programs,Environment.SpecialFolder.CommonPrograms}){
   try{
    string r=Environment.GetFolderPath(sf);
    if(!String.IsNullOrEmpty(r)){
     string sm=Path.Combine(r,"NodiDM");
     fixLnk(Path.Combine(sm,"NodiDM.lnk"),currentExe,"NodiDM 8-Segment Download Manager","");
     if(File.Exists(uninstExe))fixLnk(Path.Combine(sm,"Uninstall NodiDM.lnk"),uninstExe,"Uninstall NodiDM","--uninstall");
    }
   }catch{}
  }
  if(force||updated.Count>0){
   try{File.SetLastWriteTimeUtc(currentExe,DateTime.UtcNow);exeTouched=true;}catch{}
   if(exeTouched)updated.Insert(0,currentExe);
   NotifyShellIconsChanged(updated.ToArray());
  }
  try{
   string stDir=Path.GetDirectoryName(stampFile);
   if(!String.IsNullOrEmpty(stDir))Directory.CreateDirectory(stDir);
   File.WriteAllText(stampFile,desiredStamp);
  }catch{}
 }
 public static void ConfigureNetwork(){
  try{
   ServicePointManager.SecurityProtocol|=SecurityProtocolType.Tls12;
   ServicePointManager.DefaultConnectionLimit=Math.Max(ServicePointManager.DefaultConnectionLimit,64);
   ServicePointManager.UseNagleAlgorithm=false;
   ServicePointManager.Expect100Continue=false;
  }catch{}
 }
 public static void CheckAddress(Uri uri){
  foreach(IPAddress address in Dns.GetHostAddresses(uri.Host)){
   IPAddress ip=address.IsIPv4MappedToIPv6?address.MapToIPv4():address;
   byte[] bytes=ip.GetAddressBytes();
   if(IPAddress.IsLoopback(ip)||ip.Equals(IPAddress.IPv6None)||ip.Equals(IPAddress.Any)
      ||ip.IsIPv6LinkLocal||ip.IsIPv6SiteLocal||ip.IsIPv6Multicast
      ||(bytes.Length==16&&((bytes[0]&254)==252||(bytes[0]==0x20&&bytes[1]==0x02)||(bytes[0]==0x20&&bytes[1]==0x01&&bytes[2]==0x00&&bytes[3]==0x00)||(bytes[0]==0x00&&bytes[1]==0x64&&bytes[2]==0xff&&bytes[3]==0x9b)))
      ||(bytes.Length==4&&(bytes[0]==0||bytes[0]==10||bytes[0]==127||bytes[0]>=224||
      (bytes[0]==100&&(bytes[1]&0xC0)==64)||
      (bytes[0]==192&&bytes[1]==168)||(bytes[0]==172&&bytes[1]>=16&&bytes[1]<=31)||
      (bytes[0]==169&&bytes[1]==254))))throw new IOException("Local addresses are blocked.");
  }
 }
 public static bool IsDirectFile(Uri uri){
  return Regex.IsMatch(uri.AbsolutePath,@"\.(mp4|webm|mkv|m4v|mov|avi|3gp|flv|mpeg|mpg|ts|ogv|ogg|mp3|m4a|wav|flac|zip|rar|7z|tar|gz|pdf|doc|docx|xls|xlsx|ppt|pptx|txt|apk|exe|msi|iso|png|jpg|jpeg|webp|gif|svg)$",RegexOptions.IgnoreCase);
 }
 public static Uri Parse(string text){
  Uri uri;
  if(text==null||text.Length>8192||!Uri.TryCreate(text.Trim(),UriKind.Absolute,out uri)
    ||uri.Scheme!="https"||!uri.IsDefaultPort||uri.UserInfo.Length!=0||uri.HostNameType!=UriHostNameType.Dns
    ||!uri.Host.Contains(".")||uri.Host.EndsWith(".local")||uri.Host.EndsWith(".localhost"))
   throw new ArgumentException("Use a valid public HTTPS link.");
  return uri;
 }
}
