using System;
using System.IO;
using System.Net;
using System.Net.Sockets;
using System.Text;
using System.Text.RegularExpressions;
using System.Threading;
using System.Threading.Tasks;
using System.Collections.Generic;
using System.Web.Script.Serialization;

sealed class BrowserBridge : IDisposable {
 readonly TcpListener listener=new TcpListener(IPAddress.Loopback,17891);
 readonly SemaphoreSlim slots=new SemaphoreSlim(4);
 readonly Func<string,bool> enqueue;
 volatile bool closed;
 public BrowserBridge(Func<string,bool> queue){enqueue=queue;}
 public void Start(){
  listener.ExclusiveAddressUse=true;
  listener.Start(8);
  Task.Run((Action)Listen);
 }
 void Listen(){
  while(!closed){
   TcpClient client;
   try{client=listener.AcceptTcpClient();}
   catch(SocketException){break;}
   catch(ObjectDisposedException){break;}
   if(!slots.Wait(0)){client.Close();continue;}
   Task.Run(()=>{
    try{using(client)Serve(client);}
    catch(IOException){} catch(FormatException){} catch(OverflowException){} catch(SocketException){} catch(ArgumentException){} catch(InvalidOperationException){}
    finally{slots.Release();}
   });
  }
 }
 static string Headers(Stream stream){
  var text=new StringBuilder();
  while(text.Length<16384){
   int b=stream.ReadByte();
   if(b<0)throw new IOException();
   text.Append((char)b);
   if(text.Length>=4&&text.ToString(text.Length-4,4)=="\r\n\r\n")return text.ToString();
  }
  throw new IOException();
 }
 static void Reply(Stream stream,string origin,int status,object value){
  var data=Encoding.UTF8.GetBytes(new JavaScriptSerializer().Serialize(value));
  string header="HTTP/1.1 "+status+" "+(status==200?"OK":"Rejected")+"\r\nConnection: close\r\nContent-Type: application/json\r\nX-Nodi-Bridge: 1\r\nContent-Length: "+data.Length+"\r\n";
  if(origin!=null)header+="Access-Control-Allow-Origin: "+origin+"\r\nAccess-Control-Allow-Methods: POST, GET, OPTIONS\r\nAccess-Control-Allow-Headers: Content-Type, X-Nodi-Bridge\r\nAccess-Control-Expose-Headers: X-Nodi-Bridge\r\nVary: Origin\r\n";
  byte[] bytes=Encoding.ASCII.GetBytes(header+"\r\n");
  stream.Write(bytes,0,bytes.Length);
  stream.Write(data,0,data.Length);
 }
 void Serve(TcpClient client){
  client.ReceiveTimeout=4000;
  client.SendTimeout=4000;
  using(var stream=client.GetStream()){
   string[] lines=Headers(stream).Split(new[]{"\r\n"},StringSplitOptions.RemoveEmptyEntries);
   var fields=new Dictionary<string,string>(StringComparer.OrdinalIgnoreCase);
   foreach(string line in lines){
    int pos=line.IndexOf(':');
    if(pos>0)fields.Add(line.Substring(0,pos),line.Substring(pos+1).Trim());
   }
   string origin;
   fields.TryGetValue("Origin",out origin);
   if(fields["Host"]!="127.0.0.1:17891"||origin!=null&&!Regex.IsMatch(origin,@"^(moz-extension://[0-9a-f-]{36}|chrome-extension://[a-p]{32})$")){
    Reply(stream,null,403,new {error="Browser extension required."});return;
   }
   string[] request=lines[0].Split(' ');
   if(request.Length!=3||!Array.Exists(new[]{"/api/health","/api/probe","/api/download"},x=>x==request[1]))return;
   if(request[0]=="OPTIONS"&&origin!=null){Reply(stream,origin,200,new {ok=true});return;}
   if(!fields.ContainsKey("X-Nodi-Bridge")||fields["X-Nodi-Bridge"]!="1"){
    Reply(stream,origin,403,new {error="NodiDM extension required."});return;
   }
   if(request[0]=="GET"&&request[1]=="/api/health"){
    Reply(stream,origin,200,new {service="NodiDM",protocol=1,version=Shared.Version});return;
   }
   int size;
   if(request[0]!="POST"||request[1]=="/api/health"||!fields.ContainsKey("Content-Length")||
      !int.TryParse(fields["Content-Length"],out size)||size<1||size>32768||fields.ContainsKey("Transfer-Encoding")||
      !fields.ContainsKey("Content-Type")||!fields["Content-Type"].StartsWith("application/json",StringComparison.OrdinalIgnoreCase))return;
   var body=new byte[size];
   int read=0;
   while(read<size){
    int count=stream.Read(body,read,size-read);
    if(count==0)return;
    read+=count;
   }
   Dictionary<string,object> data;
   try{data=new JavaScriptSerializer{RecursionLimit=4}.Deserialize<Dictionary<string,object>>(Encoding.UTF8.GetString(body));}
   catch(ArgumentException){Reply(stream,origin,400,new {error="Invalid request."});return;}
   if(data==null||!data.ContainsKey("url")){Reply(stream,origin,422,new {error="Missing media URL."});return;}
   Uri url;
   try{url=Shared.Parse(data["url"] as string);}
   catch(ArgumentException){Reply(stream,origin,422,new {error="Use a public HTTPS media URL."});return;}
   var extension=Path.GetExtension(url.AbsolutePath).ToLowerInvariant();
   if(!Regex.IsMatch(extension,@"^\.(mp4|m4v|webm|mkv|mov|avi|3gp|flv|mpeg|mpg|ogv|ogg|mp3|m4a|ts)$")){
    Reply(stream,origin,422,new {error="Select a direct video or audio file."});return;
   }
   if(request[1]=="/api/probe"){
    Shared.CheckAddress(url);
    var req=(HttpWebRequest)WebRequest.Create(url);
    req.Method="HEAD";
    req.AllowAutoRedirect=false;
    req.Timeout=5000;
    using(var response=(HttpWebResponse)req.GetResponse()){
     long bytes=Math.Max(0,response.ContentLength);
     Reply(stream,origin,200,new {title=Path.GetFileNameWithoutExtension(url.AbsolutePath),formats=new[]{new {id="direct",quality="Original",ext=extension.Substring(1),size=bytes,url=url.AbsoluteUri}}});
    }
    return;
   }
   Shared.CheckAddress(url);
   bool accepted=enqueue(url.AbsoluteUri);
   Reply(stream,origin,accepted?200:409,new {ok=accepted});
  }
 }
 public void Dispose(){closed=true;listener.Stop();}
}
