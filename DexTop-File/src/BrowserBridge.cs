using System;
using System.IO;
using System.Net;
using System.Net.Sockets;
using System.Text;
using System.Text.RegularExpressions;
using System.Threading;
using System.Threading.Tasks;
using System.Diagnostics;
using System.Collections.Generic;
using System.Web.Script.Serialization;

sealed class BridgeDownloadRequest {
 public string Url;
 public string FileName;
 public string FormatId;
 public string Referer;
 public bool ShowDialog=true;
}

sealed class BrowserBridge : IDisposable {
 TcpListener listener;
 public int Port {get;private set;}
 readonly SemaphoreSlim slots=new SemaphoreSlim(8);
 readonly Func<BridgeDownloadRequest,bool> enqueue;
 volatile bool closed;

 public BrowserBridge(Func<BridgeDownloadRequest,bool> queue){enqueue=queue;}
 public BrowserBridge(Func<string,bool> queue){enqueue=req=>queue(req.Url);}

 public void Start(){
  Shared.ConfigureNetwork();
  foreach(int port in new[]{17891,17892,17893}){
   listener=new TcpListener(IPAddress.Loopback,port);
   try{
    listener.ExclusiveAddressUse=true;
    listener.Start(16);Port=port;break;
   }catch(SocketException ex){
    listener.Stop();
    if(port==17893||(ex.SocketErrorCode!=SocketError.AddressAlreadyInUse&&ex.SocketErrorCode!=SocketError.AccessDenied))throw;
   }
  }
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
    catch(Exception){}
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
  if(origin!=null){
   header+="Access-Control-Allow-Origin: "+origin+"\r\n"
    +"Access-Control-Allow-Private-Network: true\r\n"
    +"Access-Control-Allow-Methods: POST, GET, OPTIONS\r\n"
    +"Access-Control-Allow-Headers: Content-Type, X-Nodi-Bridge, Access-Control-Request-Private-Network\r\n"
    +"Access-Control-Expose-Headers: X-Nodi-Bridge\r\n"
    +"Vary: Origin\r\n";
  }
  byte[] bytes=Encoding.ASCII.GetBytes(header+"\r\n");
  stream.Write(bytes,0,bytes.Length);
  stream.Write(data,0,data.Length);
 }

 static string CleanExt(string contentType,string path){
  string ext=Path.GetExtension(path??"").ToLowerInvariant();
  if(Regex.IsMatch(ext,@"^\.(mp4|m4v|webm|mkv|mov|avi|3gp|flv|mpeg|mpg|ogv|ogg|mp3|m4a|ts|zip|apk|exe|pdf)$"))
   return ext.Substring(1);
  string ct=(contentType??"").Split(';')[0].Trim().ToLowerInvariant();
  if(ct=="video/webm")return "webm";
  if(ct=="video/x-matroska")return "mkv";
  if(ct=="video/quicktime")return "mov";
  if(ct=="video/ogg")return "ogv";
  if(ct=="audio/mpeg")return "mp3";
  if(ct=="audio/mp4"||ct=="audio/x-m4a")return "m4a";
  if(ct=="video/mp2t")return "ts";
  return "mp4";
 }

 static string CleanReferer(object raw){
  string s=raw as string;
  if(String.IsNullOrEmpty(s))return null;
  try{
   Uri u=Shared.Parse(s);
   return u.GetLeftPart(UriPartial.Path);
  }catch{return null;}
 }

 void Serve(TcpClient client){
  client.ReceiveTimeout=15000;
  client.SendTimeout=8000;
  using(var stream=client.GetStream()){
   string[] lines=Headers(stream).Split(new[]{"\r\n"},StringSplitOptions.RemoveEmptyEntries);
   if(lines.Length==0)return;
   var fields=new Dictionary<string,string>(StringComparer.OrdinalIgnoreCase);
   for(int i=1;i<lines.Length;i++){
    int pos=lines[i].IndexOf(':');
    if(pos>0)fields[lines[i].Substring(0,pos).Trim()]=lines[i].Substring(pos+1).Trim();
   }
   string origin;
   fields.TryGetValue("Origin",out origin);
   string host;
   fields.TryGetValue("Host",out host);
   if((host!="127.0.0.1:"+Port&&host!="localhost:"+Port)||
      (origin!=null&&!Regex.IsMatch(origin,@"^(moz-extension://[0-9a-f-]{36}|chrome-extension://[a-p]{32})$"))){
    Reply(stream,null,403,new {error="Browser extension required."});return;
   }
   string[] request=lines[0].Split(' ');
   if(request.Length!=3||!Array.Exists(new[]{"/api/health","/api/probe","/api/download"},x=>x==request[1]))return;
   if(request[0]=="OPTIONS"&&origin!=null){Reply(stream,origin,200,new {ok=true});return;}
   string bridgeHdr;
   if(!fields.TryGetValue("X-Nodi-Bridge",out bridgeHdr)||bridgeHdr!="1"){
    Reply(stream,origin,403,new {error="NodiDM extension required."});return;
   }
   if(request[0]=="GET"&&request[1]=="/api/health"){
    Reply(stream,origin,200,new {service="NodiDM",protocol=1,version=Shared.Version});return;
   }
   string lenStr,ctHdr;
   int size;
   if(request[0]!="POST"||request[1]=="/api/health"||!fields.TryGetValue("Content-Length",out lenStr)||
      !int.TryParse(lenStr,out size)||size<1||size>32768||fields.ContainsKey("Transfer-Encoding")||
      !fields.TryGetValue("Content-Type",out ctHdr)||!ctHdr.StartsWith("application/json",StringComparison.OrdinalIgnoreCase))return;
   var body=new byte[size];
   int read=0;
   while(read<size){
    int count=stream.Read(body,read,size-read);
    if(count==0)return;
    read+=count;
   }
   Dictionary<string,object> data;
   try{data=new JavaScriptSerializer{RecursionLimit=6}.Deserialize<Dictionary<string,object>>(Encoding.UTF8.GetString(body));}
   catch(ArgumentException){Reply(stream,origin,400,new {error="Invalid request."});return;}
   if(data==null||!data.ContainsKey("url")){Reply(stream,origin,422,new {error="Missing media URL."});return;}
   Uri url;
   try{url=Shared.Parse(data["url"] as string);}
   catch(ArgumentException){Reply(stream,origin,422,new {error="Use a public HTTPS media URL."});return;}

   string referer=null;
   if(data.ContainsKey("referer"))referer=CleanReferer(data["referer"]);
   if(referer==null&&data.ContainsKey("pageUrl"))referer=CleanReferer(data["pageUrl"]);

   if(request[1]=="/api/probe"){
    HandleProbe(stream,origin,url,referer);
    return;
   }

   try{Shared.CheckAddress(url);}
   catch(Exception){Reply(stream,origin,422,new {error="Media address unavailable."});return;}

   string fileName=data.ContainsKey("filename")?(data["filename"] as string):"";
   string formatId=data.ContainsKey("formatId")?(data["formatId"] as string):"";
   bool showDlg=!data.ContainsKey("showDialog")||!(data["showDialog"] is bool)||(bool)data["showDialog"];

   var reqObj=new BridgeDownloadRequest{
    Url=url.AbsoluteUri,
    FileName=fileName??"",
    FormatId=formatId??"",
    Referer=referer,
    ShowDialog=showDlg
   };
   bool accepted=enqueue(reqObj);
   Reply(stream,origin,accepted?200:409,new {ok=accepted});
  }
 }

 static readonly Regex RangeTotalRe=new Regex(@"/(\d+)$",RegexOptions.Compiled);

 static void HandleProbe(Stream stream,string origin,Uri url,string referer){
  try{
   Shared.CheckAddress(url);
   string extPath=Path.GetExtension(url.AbsolutePath).ToLowerInvariant();
   bool looksStream=extPath==".m3u8"||extPath==".mpd"||(url.Host=="www.youtube.com"&&url.AbsolutePath=="/watch");

   // 1) Try direct byte-0 HTTP probe (follows HTTPS redirects and handles non-.mp4 CDN paths!)
   if(!looksStream){
    try{
     Uri finalUri;
     using(var resp=SegmentEngine.GetFollowingRedirects(url,0,0,null,referer,out finalUri)){
      string ct=(resp.ContentType??"").Split(';')[0].Trim().ToLowerInvariant();
      bool isHtml=ct.StartsWith("text/html")||ct.StartsWith("application/xhtml")||ct.StartsWith("text/plain");
      if(!isHtml&&ct.IndexOf("mpegurl")<0&&ct!="application/dash+xml"&&(resp.StatusCode==HttpStatusCode.PartialContent||resp.StatusCode==HttpStatusCode.OK)){
       long bytes=0;
       if(resp.StatusCode==HttpStatusCode.PartialContent){
        var m=RangeTotalRe.Match(resp.Headers["Content-Range"]??"");
        if(m.Success)long.TryParse(m.Groups[1].Value,out bytes);
       }else if(resp.ContentLength>0){
        bytes=resp.ContentLength;
       }
       string ext=CleanExt(ct,finalUri.AbsolutePath);
       string title=Path.GetFileNameWithoutExtension(Uri.UnescapeDataString(finalUri.AbsolutePath));
       if(String.IsNullOrEmpty(title))title=url.Host+"-media";
       Reply(stream,origin,200,new {
        title=title,
        formats=new[]{new {id="direct",quality="Original",ext=ext,size=Math.Max(0,bytes),url=finalUri.AbsoluteUri}}
       });
       return;
      }
     }
    }catch(WebException ex){
     if(ex.Response!=null)ex.Response.Dispose();
     if(Shared.IsDirectFile(url)){
      Reply(stream,origin,422,new {error="Could not read the media size."});
      return;
     }
    }
   }

   // 2) Fallback: if yt-dlp.exe is installed, probe available qualities for watch/stream URLs
   string ytdlp=Download.FindTool("yt-dlp.exe");
   if(ytdlp!=null){
    var probed=ProbeWithYtDlp(ytdlp,url,referer);
    if(probed!=null){
     Reply(stream,origin,200,probed);
     return;
    }
   }

   Reply(stream,origin,422,new {error="Could not read the media size."});
  }catch(Exception){
   Reply(stream,origin,422,new {error="Media address unavailable."});
  }
 }

 static object ProbeWithYtDlp(string ytdlp,Uri url,string referer){
  try{
   var args=new StringBuilder("--ignore-config -J --no-playlist --no-warnings ");
   if(!String.IsNullOrEmpty(referer))args.Append("--referer \"").Append(referer.Replace("\"","").TrimEnd('\\')).Append("\" ");
   args.Append("-- \"").Append(url.AbsoluteUri).Append("\"");
   var psi=new ProcessStartInfo(ytdlp,args.ToString()){
    UseShellExecute=false,CreateNoWindow=true,RedirectStandardOutput=true,RedirectStandardError=true,
    StandardOutputEncoding=Encoding.UTF8
   };
   using(var proc=Process.Start(psi)){
    proc.ErrorDataReceived+=(s,e)=>{};
    proc.BeginErrorReadLine();
    var readTask=Task.Run(()=>proc.StandardOutput.ReadToEnd());
    if(!proc.WaitForExit(12000)){
     try{proc.Kill();}catch{}
     return null;
    }
    string json=readTask.Wait(2000)?readTask.Result:null;
    if(proc.ExitCode!=0||String.IsNullOrEmpty(json))return null;
    var js=new JavaScriptSerializer{MaxJsonLength=8*1024*1024};
    var root=js.Deserialize<Dictionary<string,object>>(json);
    if(root==null)return null;
    string title=root.ContainsKey("title")?Convert.ToString(root["title"]):"Video";
    var list=new List<object>();
    var seen=new HashSet<int>();
    bool canMerge=Download.FindTool("ffmpeg.exe")!=null;
    object duration=root.ContainsKey("duration")?root["duration"]:null;
    var rawFormats=root.ContainsKey("formats")?(root["formats"] as System.Collections.ArrayList):null;
    if(rawFormats!=null){
     for(int i=rawFormats.Count-1;i>=0&&list.Count<12;i--){
      var f=rawFormats[i] as Dictionary<string,object>;
      if(f==null||(f.ContainsKey("has_drm")&&Convert.ToString(f["has_drm"])=="True"))continue;
      string vcodec=f.ContainsKey("vcodec")?Convert.ToString(f["vcodec"]):"";
      if(String.IsNullOrEmpty(vcodec)||vcodec=="none")continue;
      bool needsAudio=f.ContainsKey("acodec")&&Convert.ToString(f["acodec"])=="none";
      if(needsAudio&&!canMerge)continue;
      int h=0;
      if(f.ContainsKey("height")&&f["height"]!=null)int.TryParse(Convert.ToString(f["height"]),out h);
      if(h<=0||seen.Contains(h))continue;
      string track=f.ContainsKey("format_id")?Convert.ToString(f["format_id"]):"";
      if(!Regex.IsMatch(track,@"^[A-Za-z0-9_.-]{1,64}$"))continue;
      seen.Add(h);
      long sz=0;
      if(f.ContainsKey("filesize")&&f["filesize"]!=null)long.TryParse(Convert.ToString(f["filesize"]),out sz);
      else if(f.ContainsKey("filesize_approx")&&f["filesize_approx"]!=null)long.TryParse(Convert.ToString(f["filesize_approx"]),out sz);

      string ext=f.ContainsKey("ext")?Convert.ToString(f["ext"]):"mp4";
      list.Add(new {id=needsAudio?track+"+bestaudio/best[height<="+h+"]":track,
       quality=h+"p",ext=needsAudio?"mp4":ext,size=sz,estimated=needsAudio||!f.ContainsKey("filesize")||f["filesize"]==null});
     }
    }
    if(list.Count==0)return null;
    return new {title=title,duration=duration,formats=list.ToArray()};
   }
  }catch{return null;}
 }

 public void Dispose(){closed=true;if(listener!=null)listener.Stop();}
}
