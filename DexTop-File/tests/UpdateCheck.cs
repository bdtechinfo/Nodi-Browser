using System;
using System.IO;
using System.Web.Script.Serialization;
class UpdateCheck {
 static void Main(string[] args){
  var path=Path.GetFullPath(args[0]);
  var data=File.ReadAllBytes(path);
  var signature=File.ReadAllBytes(path+".sig");
  Updater.Verify(data,signature);
  data[0]^=1;
  bool rejected=false;
  try{Updater.Verify(data,signature);}catch(IOException){rejected=true;}
  if(!rejected)throw new Exception("Tampered archive accepted");
  var folder=Path.Combine(Path.GetDirectoryName(path),"..","..","Project","out","bench",Guid.NewGuid().ToString("N"));
  Directory.CreateDirectory(folder);
  File.Copy(path,Path.Combine(folder,"release.zip"));
  File.Copy(path+".sig",Path.Combine(folder,"release.sig"));
  Updater.Extract(folder,Shared.Version);
  if(!File.Exists(Path.Combine(folder,"NodiDM.exe"))||!File.Exists(Path.Combine(folder,"NodiDM-Host.exe")))throw new Exception("Missing application");
  string target=Path.Combine(folder,"install");
  Directory.CreateDirectory(target);
  foreach(var exe in new[]{"NodiDM.exe","NodiDM-Host.exe"})File.WriteAllText(Path.Combine(target,exe),"old");
  try{Updater.Replace(folder,target,()=>{throw new IOException("Simulated restart failure");});}
  catch(IOException){}
  foreach(var exe in new[]{"NodiDM.exe","NodiDM-Host.exe"})if(File.ReadAllText(Path.Combine(target,exe))!="old")throw new Exception("Rollback");
  Updater.Replace(folder,target,()=>{});
  foreach(var exe in new[]{"NodiDM.exe","NodiDM-Host.exe"})if(new FileInfo(Path.Combine(target,exe)).Length<1000)throw new Exception("Replacement");
  Console.WriteLine("Two-file replacement and rollback verified.");
  var json=new JavaScriptSerializer();
  if(Updater.Parse(json.Serialize(new {tag_name="v"+Shared.Version}))!=null)throw new Exception("Same version");
  if(Updater.Parse(json.Serialize(new {tag_name="v0.99",prerelease=true}))!=null)throw new Exception("Prerelease");
  if(Updater.Parse(json.Serialize(new {tag_name="v0.10"}))!=null)throw new Exception("Downgrade");
  string prefix="https://github.com/bdtechinfo/Nodi-Browser/releases/download/v9.99/";
  string name="NodiDM-Windows-9.99.zip";
  string hash="sha256:"+new string('a',64);
  var update=Updater.Parse(json.Serialize(new {tag_name="v9.99",assets=new[]{
   new {name=name,size=100,digest=hash,browser_download_url=prefix+name},
   new {name=name+".sig",size=384,digest=hash,browser_download_url=prefix+name+".sig"}
  }}));
  if(update.Version!="9.99")throw new Exception("New release");
  Console.WriteLine("Verified signature, tamper rejection, both EXEs and version checks.");
 }
}
