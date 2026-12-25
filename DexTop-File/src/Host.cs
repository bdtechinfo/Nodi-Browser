using System;
using System.IO;
using System.Text;
using System.Diagnostics;
using System.Security.Cryptography;
using System.Web.Script.Serialization;
class Host {
 public class Request {
  public int version {get;set;}
  public string action {get;set;}
  public string requestId {get;set;}
  public string url {get;set;}
 }
 static void Main(){
  var json=new JavaScriptSerializer();
  var input=new BinaryReader(Console.OpenStandardInput());
  var output=new BinaryWriter(Console.OpenStandardOutput());
  bool ok=false;
  try{
   int size=input.ReadInt32();
   if(size<1||size>32768)throw new InvalidDataException();
   var msg=json.Deserialize<Request>(Encoding.UTF8.GetString(input.ReadBytes(size)));
   if(msg.version==1&&msg.action=="health"){
    ok=File.Exists(Path.Combine(AppDomain.CurrentDomain.BaseDirectory,"NodiDM.exe"));
   }else{
   Guid id;
   if(msg.version!=1||msg.action!="download"||!Guid.TryParse(msg.requestId,out id))throw new InvalidDataException();
   Uri url=Shared.Parse(msg.url);
   if(!File.Exists(Path.Combine(AppDomain.CurrentDomain.BaseDirectory,"NodiDM.exe")))throw new FileNotFoundException();
   Directory.CreateDirectory(Shared.Inbox);
   string path=Path.Combine(Shared.Inbox,id.ToString("N")+".job");
   File.WriteAllBytes(path+".tmp",ProtectedData.Protect(Encoding.UTF8.GetBytes(url.AbsoluteUri),null,DataProtectionScope.CurrentUser));
   File.Move(path+".tmp",path);
   Process.Start(new ProcessStartInfo(Path.Combine(AppDomain.CurrentDomain.BaseDirectory,"NodiDM.exe")){UseShellExecute=false});
   ok=true;
   }
  }catch(Exception){}
  byte[] payload=Encoding.UTF8.GetBytes(json.Serialize(new {ok=ok,version=Shared.Version}));
  output.Write(payload.Length);
  output.Write(payload);
  output.Flush();
 }
}
