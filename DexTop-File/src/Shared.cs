using System.Net;
using System;
using System.IO;
using System.Text.RegularExpressions;
using System.Reflection;
[assembly: AssemblyVersion("0.44.0.0")]
[assembly: AssemblyFileVersion("0.44.0.0")]
[assembly: AssemblyInformationalVersion("0.44")]
static class Shared {
 public const string Version="0.44";
 public const string PrivacyUrl="https://www.jaberit.com/p/privacy-policy-complete-user-guide-nodi.html";
 public static readonly string Inbox=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"NodiDM","Inbox");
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
