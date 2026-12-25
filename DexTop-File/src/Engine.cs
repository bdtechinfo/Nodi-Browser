using System;
using System.IO;
using System.Net;
using System.Text.RegularExpressions;
using System.Threading;
using System.Threading.Tasks;
using System.Diagnostics;

static class Categories {
 public static string ForFile(string fileName){
  string ext=(Path.GetExtension(fileName)??"").ToLowerInvariant();
  if(ext==".mp4"||ext==".webm"||ext==".mkv"||ext==".m4v"||ext==".mov"||ext==".avi"||ext==".3gp"||ext==".flv"||ext==".ts")return "Videos";
  if(ext==".mp3"||ext==".m4a"||ext==".wav"||ext==".flac"||ext==".ogg"||ext==".aac")return "Audio";
  if(ext==".zip"||ext==".rar"||ext==".7z"||ext==".tar"||ext==".gz")return "Archives";
  if(ext==".pdf"||ext==".doc"||ext==".docx"||ext==".xls"||ext==".xlsx"||ext==".ppt"||ext==".pptx"||ext==".txt")return "Documents";
  if(ext==".exe"||ext==".msi"||ext==".apk"||ext==".iso")return "Programs";
  if(ext==".png"||ext==".jpg"||ext==".jpeg"||ext==".webp"||ext==".gif"||ext==".svg")return "Images";
  return "Other";
 }
}

sealed class SegmentEngine {
 public const int MaxWorkers=4;
 public const long MinSplitSize=256*1024;
 public static bool AllowLoopbackForTests=false;

 static readonly Regex RangeRe=new Regex(@"^bytes\s+(\d+)-(\d+)/(\d+)$",RegexOptions.Compiled);

 static void CheckHost(Uri u){
  if(!AllowLoopbackForTests)Shared.CheckAddress(u);
 }

 static HttpWebRequest MakeReq(Uri u,long start,long end,string ifRange){
  var req=(HttpWebRequest)WebRequest.Create(u);
  req.AllowAutoRedirect=false;
  req.Timeout=15000;
  req.ReadWriteTimeout=20000;
  req.UserAgent="NodiDM/"+Shared.Version;
  req.Accept="*/*";
  if(start>=0&&end>=start)req.AddRange(start,end);
  else if(start>0)req.AddRange(start);
  if(!String.IsNullOrEmpty(ifRange))req.Headers["If-Range"]=ifRange;
  return req;
 }

 static HttpWebResponse GetFollowingRedirects(Uri startUri,long rangeStart,long rangeEnd,string ifRange,out Uri finalUri){
  Uri cur=startUri;
  for(int hop=0;hop<6;hop++){
   CheckHost(cur);
   var req=MakeReq(cur,rangeStart,rangeEnd,ifRange);
   HttpWebResponse resp=null;
   try{
    resp=(HttpWebResponse)req.GetResponse();
   }catch(WebException ex){
    var err=ex.Response as HttpWebResponse;
    if(err!=null){
     int sc=(int)err.StatusCode;
     if(sc==301||sc==302||sc==303||sc==307||sc==308){
      string loc=err.Headers["Location"];err.Dispose();
      if(String.IsNullOrEmpty(loc))throw new IOException("Invalid redirect.");
      Uri next;
      if(!Uri.TryCreate(cur,loc,out next)||(!AllowLoopbackForTests&&next.Scheme!="https"))throw new IOException("Unsafe redirect.");
      cur=next;continue;
     }
     if(sc==416){finalUri=cur;return err;}
     err.Dispose();
    }
    throw;
   }
   int code=(int)resp.StatusCode;
   if(code==301||code==302||code==303||code==307||code==308){
    string loc=resp.Headers["Location"];resp.Dispose();
    if(String.IsNullOrEmpty(loc))throw new IOException("Invalid redirect.");
    Uri next;
    if(!Uri.TryCreate(cur,loc,out next)||(!AllowLoopbackForTests&&next.Scheme!="https"))throw new IOException("Unsafe redirect.");
    cur=next;continue;
   }
   finalUri=cur;
   return resp;
  }
  throw new IOException("Too many redirects.");
 }

 static string StrongValidator(HttpWebResponse resp){
  string etag=resp.Headers["ETag"];
  if(!String.IsNullOrEmpty(etag)&&!etag.StartsWith("W/"))return etag;
  string lm=resp.Headers["Last-Modified"];
  return String.IsNullOrEmpty(lm)?null:lm;
 }

 public static void Execute(Download d){
  ServicePointManager.DefaultConnectionLimit=Math.Max(ServicePointManager.DefaultConnectionLimit,16);
  // Probe range support with bytes=0-0
  Uri finalUri;
  long total=-1;
  string validator=null;
  bool canSplit=false;

  using(var probe=GetFollowingRedirects(d.Url,0,0,null,out finalUri)){
   if(probe.StatusCode==HttpStatusCode.PartialContent){
    string cr=probe.Headers["Content-Range"]??"";
    var m=RangeRe.Match(cr);
    if(m.Success&&long.Parse(m.Groups[1].Value)==0&&long.Parse(m.Groups[2].Value)==0){
     total=long.Parse(m.Groups[3].Value);
     validator=StrongValidator(probe);
     canSplit=total>=MinSplitSize&&!String.IsNullOrEmpty(validator);
    }
   }else if(probe.StatusCode==HttpStatusCode.OK){
    total=probe.ContentLength;
    validator=StrongValidator(probe);
    canSplit=false;
   }else if((int)probe.StatusCode==416){
    // Possibly 0-byte file; fall through to single-stream
    canSplit=false;
   }
  }

  // If resuming with changed validator, discard unsafe partial
  if(!String.IsNullOrEmpty(d.Validator)&&validator!=null&&d.Validator!=validator){
   if(File.Exists(d.Partial))File.Delete(d.Partial);
   d.SegDone=null;d.Done=0;
  }

  if(!canSplit){
   DownloadSingle(d,finalUri);
   return;
  }

  d.Total=total;
  d.Validator=validator;
  int workers=MaxWorkers;
  long chunk=total/workers;
  long[] starts=new long[workers],ends=new long[workers];
  for(int i=0;i<workers;i++){
   starts[i]=i*chunk;
   ends[i]=(i==workers-1)?(total-1):((i+1)*chunk-1);
  }
  if(d.SegDone==null||d.SegDone.Length!=workers){
   d.SegDone=new long[workers];
   using(var fs=new FileStream(d.Partial,FileMode.Create,FileAccess.Write,FileShare.ReadWrite)){
    fs.SetLength(total);
   }
  }else if(!File.Exists(d.Partial)||new FileInfo(d.Partial).Length!=total){
   d.SegDone=new long[workers];
   using(var fs=new FileStream(d.Partial,FileMode.Create,FileAccess.Write,FileShare.ReadWrite)){
    fs.SetLength(total);
   }
  }

  long sum=0;for(int i=0;i<workers;i++)sum+=d.SegDone[i];
  d.Done=sum;
  d.Save();

  bool fallbackSingle=false;
  Exception firstErr=null;
  var watch=Stopwatch.StartNew();
  long lastBytes=d.Done;
  object rateLock=new object();

  Task[] tasks=new Task[workers];
  for(int idx=0;idx<workers;idx++){
   int w=idx;
   tasks[w]=Task.Run(()=>{
    for(int attempt=0;attempt<3&&!d.Paused&&!d.Cancelled&&!fallbackSingle;attempt++){
     long segStart=starts[w]+d.SegDone[w];
     long segEnd=ends[w];
     if(segStart>segEnd)return;
     try{
      Uri u;
      using(var resp=GetFollowingRedirects(finalUri,segStart,segEnd,d.Validator,out u)){
       if(resp.StatusCode==HttpStatusCode.OK||(int)resp.StatusCode==416){
        fallbackSingle=true;return;
       }
       if(resp.StatusCode!=HttpStatusCode.PartialContent)throw new IOException("HTTP "+(int)resp.StatusCode);
       string cr=resp.Headers["Content-Range"]??"";
       var m=RangeRe.Match(cr);
       if(!m.Success||long.Parse(m.Groups[1].Value)!=segStart||long.Parse(m.Groups[2].Value)!=segEnd||long.Parse(m.Groups[3].Value)!=total){
        fallbackSingle=true;return;
       }
       string v=StrongValidator(resp);
       if(!String.IsNullOrEmpty(v)&&v!=d.Validator){fallbackSingle=true;return;}
       using(var input=resp.GetResponseStream())
       using(var output=new FileStream(d.Partial,FileMode.Open,FileAccess.Write,FileShare.ReadWrite)){
        output.Seek(segStart,SeekOrigin.Begin);
        var buf=new byte[65536];
        long expected=segEnd-segStart+1;
        long got=0;
        while(!d.Paused&&!d.Cancelled&&!fallbackSingle&&got<expected){
         int toRead=(int)Math.Min(buf.Length,expected-got);
         int n=input.Read(buf,0,toRead);
         if(n==0)break;
         output.Write(buf,0,n);
         got+=n;
         d.SegDone[w]+=n;
         long totalDone=Interlocked.Add(ref d.Done,n);
         lock(rateLock){
          if(d.SpeedLimit>0){
           long rem=(totalDone-lastBytes)*1000/d.SpeedLimit-watch.ElapsedMilliseconds;
           if(rem>0&&!d.Paused)Thread.Sleep((int)Math.Min(80,rem));
          }
          if(watch.ElapsedMilliseconds>=800){
           d.Rate=Math.Max(0,(totalDone-lastBytes)*1000/watch.ElapsedMilliseconds);
           lastBytes=totalDone;watch.Restart();
          }
         }
        }
        output.Flush();
       }
       if(d.Paused||d.Cancelled||fallbackSingle)return;
       if(starts[w]+d.SegDone[w]>segEnd)return;
       throw new IOException("Short segment read.");
      }
     }catch(Exception ex){
      if(d.Paused||d.Cancelled||fallbackSingle)return;
      if(attempt==2){firstErr=ex;return;}
      d.Status="Retrying";
      Thread.Sleep(500*(attempt+1));
      if(!d.Paused&&!d.Cancelled)d.Status="Downloading";
     }
    }
   });
  }
  Task.WaitAll(tasks);

  if(d.Paused||d.Cancelled){d.Save();return;}
  if(fallbackSingle){
   if(File.Exists(d.Partial))File.Delete(d.Partial);
   d.SegDone=null;d.Done=0;
   DownloadSingle(d,finalUri);
   return;
  }
  if(firstErr!=null)throw firstErr;
  if(d.Done!=total||new FileInfo(d.Partial).Length!=total)throw new IOException("Incomplete segmented download.");
  if(File.Exists(d.FileName))File.Delete(d.FileName);
  File.Move(d.Partial,d.FileName);
 }

 static void DownloadSingle(Download d,Uri targetUri){
  Uri u;
  using(var resp=GetFollowingRedirects(targetUri,-1,-1,null,out u)){
   if(resp.StatusCode!=HttpStatusCode.OK)throw new IOException("HTTP "+(int)resp.StatusCode);
   if(resp.ContentType!=null&&(resp.ContentType.StartsWith("text/html",StringComparison.OrdinalIgnoreCase)||resp.ContentType.StartsWith("application/xhtml",StringComparison.OrdinalIgnoreCase)))
    throw new IOException("Web page returned.");
   d.Total=resp.ContentLength;
   d.Validator=StrongValidator(resp);
   d.Done=0;d.SegDone=null;
   d.Save();
   var watch=Stopwatch.StartNew();
   long prev=0;
   using(var input=resp.GetResponseStream())
   using(var output=new FileStream(d.Partial,FileMode.Create,FileAccess.Write,FileShare.Read)){
    var buf=new byte[65536];
    while(!d.Paused&&!d.Cancelled){
     int n=input.Read(buf,0,buf.Length);
     if(n==0)break;
     if(d.Total>=0&&d.Done+n>d.Total)throw new IOException("Unexpected size.");
     output.Write(buf,0,n);
     d.Done+=n;
     if(d.SpeedLimit>0){
      long rem=(d.Done-prev)*1000/d.SpeedLimit-watch.ElapsedMilliseconds;
      while(rem>0&&!d.Paused){Thread.Sleep((int)Math.Min(100,rem));rem=(d.Done-prev)*1000/d.SpeedLimit-watch.ElapsedMilliseconds;}
     }
     if(watch.ElapsedMilliseconds>=800){
      d.Rate=Math.Max(0,(d.Done-prev)*1000/watch.ElapsedMilliseconds);
      prev=d.Done;watch.Restart();
     }
    }
    output.Flush();
   }
   if(d.Paused||d.Cancelled)return;
   if(d.Total>=0&&d.Done!=d.Total)throw new IOException("Incomplete download.");
   if(File.Exists(d.FileName))File.Delete(d.FileName);
   File.Move(d.Partial,d.FileName);
  }
 }
}
