using System;
using System.IO;
using System.IO.Compression;
using System.Net;
using System.Text.RegularExpressions;
using System.Diagnostics;
using System.Security.Cryptography;
using System.Web.Script.Serialization;
using System.Windows.Forms;
using System.Threading;
using System.Reflection;

static class Updater {
 const string Repo="bdtechinfo/Nodi-Browser";
 const string Api="https://api.github.com/repos/"+Repo+"/releases?per_page=100&page=";
 static readonly string[] Names={"NodiDM.exe","NodiDM-Host.exe"};
 public class Asset {
  public string name {get;set;}
  public string browser_download_url {get;set;}
  public string digest {get;set;}
  public int size {get;set;}
 }
 public class Release {
  public string tag_name {get;set;}
  public bool draft {get;set;}
  public bool prerelease {get;set;}
  public Asset[] assets {get;set;}
 }
 public class Update {
  public string Version;
  public Asset Zip,Signature;
 }
 internal static Func<string,int,byte[]> Reader=Read;
 static readonly TimeSpan CacheTtl=TimeSpan.FromMinutes(15);
 static DateTime _cachedAt=DateTime.MinValue;
 static bool _hasCache;
 static Update _cachedUpdate;
 static byte[] Read(string address,int limit){
  Shared.ConfigureNetwork();
  for(int hop=0;hop<5;hop++){
   var uri=new Uri(address);
   if(uri.Scheme!="https"||!uri.IsDefaultPort||uri.UserInfo.Length!=0||
    !Array.Exists(new[]{"api.github.com","github.com","release-assets.githubusercontent.com","objects.githubusercontent.com"},x=>x==uri.Host))
    throw new IOException("Unexpected update server.");
   var request=(HttpWebRequest)WebRequest.Create(uri);
   request.UserAgent="NodiDM/"+Shared.Version;
   if(uri.Host=="api.github.com")request.Accept="application/vnd.github+json";
   request.AllowAutoRedirect=false;
   request.Timeout=15000;
   request.ReadWriteTimeout=20000;
   HttpWebResponse response;
   try{
    response=(HttpWebResponse)request.GetResponse();
   }catch(WebException ex){
    var err=ex.Response as HttpWebResponse;
    if(err!=null){
     using(err){
      int code=(int)err.StatusCode;
      if(code==403||code==429){
       string remaining=err.Headers["X-RateLimit-Remaining"];
       if(code==429||remaining=="0"||uri.Host=="api.github.com")
        throw new IOException("GitHub rate limit reached. Please try again later.");
      }
     }
    }
    throw;
   }
   using(response){
    if((int)response.StatusCode>=300&&(int)response.StatusCode<400){
     string loc=response.Headers["Location"];
     if(String.IsNullOrEmpty(loc))throw new IOException("Invalid redirect.");
     address=new Uri(uri,loc).AbsoluteUri;
     continue;
    }
    if(response.StatusCode!=HttpStatusCode.OK||response.ContentLength>limit)throw new IOException("Invalid response.");
    using(var stream=response.GetResponseStream())
    using(var data=new MemoryStream()){
     var buffer=new byte[32768];
     int count;
     while((count=stream.Read(buffer,0,buffer.Length))>0){
      if(data.Length+count>limit)throw new IOException("Update too large.");
      data.Write(buffer,0,count);
     }
     return data.ToArray();
    }
   }
  }
  throw new IOException("Too many redirects.");
 }
 public static Update Parse(string json){
  var release=new JavaScriptSerializer().Deserialize<Release>(json);
  if(release==null||release.draft||release.prerelease||!Regex.IsMatch(release.tag_name??"",@"^(?:windows-)?v[0-9]{1,6}\.[0-9]{1,6}$"))return null;
  string version=release.tag_name.Substring(release.tag_name.IndexOf('v')+1);
  if(new Version(version)<=new Version(Shared.Version))return null;
  var update=new Update{Version=version};
  string filename="NodiDM-Windows-"+version+".zip";
  string prefix="https://github.com/"+Repo+"/releases/download/"+release.tag_name+"/";
  if(release.assets!=null)foreach(var asset in release.assets){
   if(asset==null)continue;
   if(asset.browser_download_url!=prefix+asset.name||asset.size<1||asset.size>32*1024*1024||
    !Regex.IsMatch(asset.digest??"",@"^sha256:[a-f0-9]{64}$"))continue;
   if(asset.name==filename)update.Zip=asset;
   if(asset.name==filename+".sig"&&asset.size==384)update.Signature=asset;
  }
  if(update.Zip==null||update.Signature==null)throw new IOException("Signed Windows package unavailable.");
  return update;
 }
 public static Release Select(Release[] releases,Release best){
  foreach(var release in releases){
   if(release==null||release.draft||release.prerelease||!Regex.IsMatch(release.tag_name??"",@"^(?:windows-)?v[0-9]{1,6}\.[0-9]{1,6}$"))continue;
   string version=release.tag_name.Substring(release.tag_name.IndexOf('v')+1);
   if(new Version(version)<=new Version(Shared.Version))continue;
   if(release.assets==null||!Array.Exists(release.assets,a=>a!=null&&a.name=="NodiDM-Windows-"+version+".zip"))continue;
   if(best==null||new Version(version)>new Version(best.tag_name.Substring(best.tag_name.IndexOf('v')+1)))best=release;
  }
  return best;
 }
 public static Update Latest(){
  if(_hasCache&&DateTime.UtcNow-_cachedAt<CacheTtl)return _cachedUpdate;
  var parser=new JavaScriptSerializer{MaxJsonLength=4*1024*1024};
  Release best=null;
  for(int page=1;page<=5;page++){
   var releases=parser.Deserialize<Release[]>(System.Text.Encoding.UTF8.GetString(Reader(Api+page,4*1024*1024)));
   if(releases==null)throw new IOException("Invalid releases.");
   best=Select(releases,best);
   if(releases.Length<100){
    _cachedUpdate=best==null?null:Parse(parser.Serialize(best));
    _cachedAt=DateTime.UtcNow;_hasCache=true;
    return _cachedUpdate;
   }
  }
  if(best!=null){
   _cachedUpdate=Parse(parser.Serialize(best));
   _cachedAt=DateTime.UtcNow;_hasCache=true;
   return _cachedUpdate;
  }
  throw new IOException("Too many releases.");
 }

 internal static byte[] Fetch(Asset asset){
  var bytes=Reader(asset.browser_download_url,asset.size);
  using(var hash=SHA256.Create()){
   string digest="sha256:"+BitConverter.ToString(hash.ComputeHash(bytes)).Replace("-","").ToLowerInvariant();
   if(bytes.Length!=asset.size||digest!=asset.digest)throw new IOException("Update checksum mismatch.");
  }
  return bytes;
 }
 public static void Verify(byte[] archive,byte[] signature){
  using(var rsa=new RSACryptoServiceProvider(new CspParameters{ProviderType=24})){
   rsa.PersistKeyInCsp=false;
   using(var reader=new StreamReader(Assembly.GetExecutingAssembly().GetManifestResourceStream("UpdatePublic.xml")))
    rsa.FromXmlString(reader.ReadToEnd());
   if(!rsa.VerifyData(archive,CryptoConfig.MapNameToOID("SHA256"),signature))throw new IOException("Invalid release signature.");
  }
 }
 public static string Stage(Update update){
  byte[] archive=Fetch(update.Zip),signature=Fetch(update.Signature);
  Verify(archive,signature);
  string dir=Path.Combine(Path.GetDirectoryName(Shared.Inbox),"Updates",Guid.NewGuid().ToString("N"));
  Directory.CreateDirectory(dir);
  File.WriteAllBytes(Path.Combine(dir,"release.zip"),archive);
  File.WriteAllBytes(Path.Combine(dir,"release.sig"),signature);
  return dir;
 }
 public static void Extract(string dir,string version){
  var archive=File.ReadAllBytes(Path.Combine(dir,"release.zip"));
  Verify(archive,File.ReadAllBytes(Path.Combine(dir,"release.sig")));
  using(var zip=new ZipArchive(new MemoryStream(archive),ZipArchiveMode.Read)){
   foreach(string name in Names){
    var entry=zip.GetEntry("build/"+name);
    if(entry==null||entry.Length<1||entry.Length>16*1024*1024)throw new IOException("Invalid Windows package.");
    string output=Path.Combine(dir,name);
    using(var source=entry.Open())
    using(var target=new FileStream(output,FileMode.CreateNew))source.CopyTo(target);
    if(FileVersionInfo.GetVersionInfo(output).FileVersion!=version+".0.0")throw new IOException("Version mismatch.");
   }
  }
 }
 public static void Launch(string dir,string version){
  string helper=Path.Combine(dir,"Apply.exe");
  File.Copy(Application.ExecutablePath,helper);
  string target=(Path.GetDirectoryName(Application.ExecutablePath)??"").TrimEnd('\\','/');
  Process.Start(new ProcessStartInfo(helper,"--apply "+Process.GetCurrentProcess().Id+" "+version+" \""+target+"\""){UseShellExecute=false});
 }
 public static void Apply(string[] args){
  string dir=AppDomain.CurrentDomain.BaseDirectory;
  string target=args[3];
  if(!Path.IsPathRooted(target)||!File.Exists(Path.Combine(target,Names[0]))||
     FileVersionInfo.GetVersionInfo(Path.Combine(target,Names[0])).FileVersion!=Shared.Version+".0.0")return;
  string app=Path.Combine(target,Names[0]);
  try{
   if(new Version(args[2])<=new Version(Shared.Version))throw new IOException("Invalid version.");
   Extract(dir,args[2]);
   try{
    using(var process=Process.GetProcessById(int.Parse(args[1])))
     if(!process.WaitForExit(20000))throw new IOException("NodiDM is still running.");
   }catch(ArgumentException){}
   Replace(dir,target,()=>Process.Start(new ProcessStartInfo(app){UseShellExecute=false}));
  }catch(Exception error){
   MessageBox.Show("Update failed. "+error.Message,"NodiDM");
   if(File.Exists(app))Process.Start(new ProcessStartInfo(app){UseShellExecute=false});
  }
 }
 internal static void Replace(string dir,string target,Action restart){
  int replaced=0;
  try{
   foreach(string name in Names){
    string destination=Path.Combine(target,name);
    string incoming=destination+"."+Guid.NewGuid().ToString("N")+".incoming";
    File.Copy(Path.Combine(dir,name),incoming,false);
    if(File.Exists(destination))File.Replace(incoming,destination,destination+".previous");
    else File.Move(incoming,destination);
    replaced++;
   }
   Shared.RefreshExistingShortcuts(Path.Combine(target,Names[0]),true);
   restart();
  }catch{
   for(int i=replaced-1;i>=0;i--){
    string previous=Path.Combine(target,Names[i]+".previous");
    string destination=Path.Combine(target,Names[i]);
    if(File.Exists(previous))File.Replace(previous,destination,null);
    else File.Delete(destination);
   }
   throw;
  }
 }
}
