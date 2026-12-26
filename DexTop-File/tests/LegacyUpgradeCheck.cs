using System;
using System.IO;
using System.IO.Compression;
using System.Security.Cryptography;
using System.Diagnostics;
using System.Web.Script.Serialization;
class LegacyUpgrade {
 static string Hash(byte[] b){using(var h=SHA256.Create())return "sha256:"+BitConverter.ToString(h.ComputeHash(b)).Replace("-","").ToLowerInvariant();}
 static void Main(string[] a){
  var work=a[0]; var zipPath=Path.Combine(work,"NodiDM-Windows-0.37.zip");
  var bytes=File.ReadAllBytes(zipPath); var sig=File.ReadAllBytes(zipPath+".sig");
  var name=Path.GetFileName(zipPath); var prefix="https://github.com/bdtechinfo/Nodi-Browser/releases/download/v0.37/";
  var json=new JavaScriptSerializer().Serialize(new {tag_name="v0.37",assets=new[]{
    new{name=name,browser_download_url=prefix+name,size=bytes.Length,digest=Hash(bytes)},
    new{name=name+".sig",browser_download_url=prefix+name+".sig",size=sig.Length,digest=Hash(sig)}
  }});
  var update=Updater.Parse(json); if(update==null||update.Version!="0.37")throw new Exception("Legacy parser failed");
  Updater.Verify(bytes,sig);
  var bad=(byte[])bytes.Clone(); bad[0]^=1; bool rejected=false; try{Updater.Verify(bad,sig);}catch(IOException){rejected=true;}if(!rejected)throw new Exception("tampered ZIP accepted");
  bad=(byte[])sig.Clone(); bad[0]^=1; rejected=false;try{Updater.Verify(bytes,bad);}catch(IOException){rejected=true;}if(!rejected)throw new Exception("tampered sig accepted");
  var stage=Path.Combine(work,"stage"); Directory.CreateDirectory(stage);
  File.Copy(zipPath,Path.Combine(stage,"release.zip")); File.Copy(zipPath+".sig",Path.Combine(stage,"release.sig"));
  Updater.Extract(stage,update.Version);
  var target=Path.Combine(work,"legacy-install"); Directory.CreateDirectory(target);
  string[] names={"NodiDM.exe","NodiDM-Host.exe"};
  using(var zip=ZipFile.OpenRead(a[1]))foreach(var n in names){zip.GetEntry("build/"+n).ExtractToFile(Path.Combine(target,n));}
  var original=new string[2]; for(int i=0;i<2;i++){var p=Path.Combine(target,names[i]);if(FileVersionInfo.GetVersionInfo(p).FileVersion!="0.31.0.0")throw new Exception("Old version mismatch");original[i]=Hash(File.ReadAllBytes(p));}
  File.WriteAllText(Path.Combine(target,"keep.txt"),"synthetic-user-data");
  rejected=false; try{Updater.Replace(stage,target,()=>{throw new IOException("simulated restart failure");});}catch(IOException){rejected=true;}if(!rejected)throw new Exception("rollback not triggered");
  for(int i=0;i<2;i++)if(Hash(File.ReadAllBytes(Path.Combine(target,names[i])))!=original[i])throw new Exception("rollback mismatch");
  Updater.Replace(stage,target,()=>{});
  foreach(var n in names){var p=Path.Combine(target,n);if(FileVersionInfo.GetVersionInfo(p).FileVersion!="0.37.0.0"||Hash(File.ReadAllBytes(p))!=Hash(File.ReadAllBytes(Path.Combine(stage,n))))throw new Exception("new version mismatch");}
  if(File.ReadAllText(Path.Combine(target,"keep.txt"))!="synthetic-user-data")throw new Exception("data changed");
  Console.WriteLine("v0.31 original updater: release parse, production RSA signature, tamper rejection, both EXEs upgrade 0.31 -> 0.37, rollback and sentinel preservation PASS");
 }
}
