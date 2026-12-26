using System;
using System.IO;
using System.Web.Script.Serialization;
class SelectionCheck {
static Updater.Release Win(string v) {
string name="NodiDM-Windows-"+v+".zip";
string url="https://github.com/bdtechinfo/Nodi-Browser/releases/download/v"+v+"/";
string hash="sha256:"+new string('a',64);
return new Updater.Release { tag_name="v"+v, assets=new[] {
new Updater.Asset { name=name, browser_download_url=url+name, size=100, digest=hash },
new Updater.Asset { name=name+".sig", browser_download_url=url+name+".sig", size=384, digest=hash }
}};
}
static void Main() {
var android=new Updater.Release {tag_name="v9.3", assets=new[] {new Updater.Asset {name="Nodi-Browser-9.3.apk"}}};
var preview=Win("9.4"); preview.prerelease=true;
var independent=Win("9.7");
independent.tag_name="windows-v9.7";
foreach(var item in independent.assets)item.browser_download_url=item.browser_download_url.Replace("/v9.7/","/windows-v9.7/");
if(Updater.Select(new[]{independent},null)!=independent||Updater.Parse(new JavaScriptSerializer().Serialize(independent)).Version!="9.7")throw new Exception("Independent Windows tag");
var first=Updater.Select(new[] {Win("9.1"),android,preview},null);
var best=Updater.Select(new[] {Win("9.2")},first);
if(best==null||best.tag_name!="v9.2")throw new Exception("Platform selection");
if(Updater.Select(new[] {Win(Shared.Version)},null)!=null)throw new Exception("Downgrade");
var json=new JavaScriptSerializer();
if(Updater.Parse(json.Serialize(best)).Version!="9.2")throw new Exception("Valid package");
best.assets[1].digest=null;
bool failed=false;
try { Updater.Parse(json.Serialize(best)); } catch(IOException) { failed=true; }
if(!failed)throw new Exception("Invalid signature metadata accepted");
Console.WriteLine("Selection and validation checks passed");
}
}