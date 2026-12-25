using System.Net;
using System;
using System.IO;
using System.Text.RegularExpressions;
using System.Reflection;
[assembly: AssemblyVersion("0.38.0.0")]
[assembly: AssemblyFileVersion("0.38.0.0")]
[assembly: AssemblyInformationalVersion("0.38")]
static class Shared {
 public const string Version="0.38";
 public static readonly string Inbox=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"NodiDM","Inbox");
 public static void CheckAddress(Uri uri){
  foreach(IPAddress address in Dns.GetHostAddresses(uri.Host)){
   IPAddress ip=address.IsIPv4MappedToIPv6?address.MapToIPv4():address;
   byte[] bytes=ip.GetAddressBytes();
   if(IPAddress.IsLoopback(ip)||ip.IsIPv6LinkLocal||ip.IsIPv6SiteLocal||ip.IsIPv6Multicast
      ||(bytes.Length==16&&(bytes[0]&254)==252)
      ||(bytes.Length==4&&(bytes[0]==0||bytes[0]==10||bytes[0]==127||bytes[0]>=224||
      (bytes[0]==192&&bytes[1]==168)||(bytes[0]==172&&bytes[1]>=16&&bytes[1]<=31)||
      (bytes[0]==169&&bytes[1]==254))))throw new IOException("Local addresses are blocked.");
  }
 }
 public static bool IsDirectFile(Uri uri){
  return Regex.IsMatch(uri.AbsolutePath,@"\.(mp4|webm|mkv|m4v|mov|avi|3gp|flv|mpeg|mpg|ts|ogv|ogg|mp3|m4a|wav|flac|zip|rar|7z|pdf|apk|exe|msi|iso|png|jpg|jpeg|webp)$",RegexOptions.IgnoreCase);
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
