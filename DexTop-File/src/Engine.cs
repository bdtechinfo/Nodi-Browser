using System;
using System.IO;
using System.Net;
using System.Collections.Generic;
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
 public const int MaxWorkers=8;
 public const int MaxDynamicSlots=16;
 public const long MinSplitSize=256*1024;
 public const long MinStealBytes=128*1024;
 const int ReadBufSize=65536;
 const int FlushThreshold=262144; // 256 KB write-coalescing buffer
 public static bool AllowLoopbackForTests=false;

 static readonly Regex RangeRe=new Regex(@"^bytes\s+(\d+)-(\d+)/(\d+)$",RegexOptions.Compiled);

 sealed class SegSlot {
  public long Start;
  public long End;
  public long Done;
  public bool Active;
  public string State="Waiting";
 }

 static void CheckHost(Uri u){
  if(!AllowLoopbackForTests)Shared.CheckAddress(u);
 }

 static HttpWebRequest MakeReq(Uri u,long start,long end,string ifRange,string referer){
  var req=(HttpWebRequest)WebRequest.Create(u);
  req.AllowAutoRedirect=false;
  req.Timeout=15000;
  req.ReadWriteTimeout=25000;
  req.UserAgent="Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36 NodiDM/"+Shared.Version;
  req.Accept="*/*";
  req.KeepAlive=true;
  if(req.ServicePoint!=null){
   req.ServicePoint.UseNagleAlgorithm=false;
   req.ServicePoint.Expect100Continue=false;
   if(req.ServicePoint.ConnectionLimit<64)req.ServicePoint.ConnectionLimit=64;
   req.ServicePoint.ReceiveBufferSize=262144;
  }
  if(!String.IsNullOrEmpty(referer))req.Referer=referer;
  if(start>=0&&end>=start)req.AddRange(start,end);
  else if(start>0)req.AddRange(start);
  if(!String.IsNullOrEmpty(ifRange))req.Headers["If-Range"]=ifRange;
  return req;
 }

 public static HttpWebResponse GetFollowingRedirects(Uri startUri,long rangeStart,long rangeEnd,string ifRange,string referer,out Uri finalUri){
  Shared.ConfigureNetwork();
  Uri cur=startUri;
  for(int hop=0;hop<6;hop++){
   CheckHost(cur);
   var req=MakeReq(cur,rangeStart,rangeEnd,ifRange,referer);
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
      if(!Uri.TryCreate(cur,loc,out next)||next.UserInfo.Length!=0||(!AllowLoopbackForTests&&(next.Scheme!="https"||!next.IsDefaultPort)))throw new IOException("Unsafe redirect.");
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
    if(!Uri.TryCreate(cur,loc,out next)||next.UserInfo.Length!=0||(!AllowLoopbackForTests&&(next.Scheme!="https"||!next.IsDefaultPort)))throw new IOException("Unsafe redirect.");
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

 static void SyncSlotTelemetry(Download d,List<SegSlot> slots,object segLock){
  lock(segLock){
   int n=slots.Count;
   var starts=new long[n];
   var ends=new long[n];
   var done=new long[n];
   var states=new string[n];
   for(int i=0;i<n;i++){
    starts[i]=slots[i].Start;
    ends[i]=Volatile.Read(ref slots[i].End);
    done[i]=Interlocked.Read(ref slots[i].Done);
    states[i]=slots[i].State;
   }
   d.SetSegmentSnapshot(starts,ends,done,states);
  }
 }

 public static void Execute(Download d){
  Shared.ConfigureNetwork();
  d.Status="Connecting...";
  Uri finalUri;
  long total=-1;
  string validator=null;
  bool rangeSupported=false;
  string probedName=null;

  using(var probe=GetFollowingRedirects(d.Url,0,0,null,d.Referer,out finalUri)){
   probedName=ParseContentDisposition(probe.Headers["Content-Disposition"]);
   if(probe.StatusCode==HttpStatusCode.PartialContent){
    string cr=probe.Headers["Content-Range"]??"";
    var m=RangeRe.Match(cr);
    if(m.Success&&long.Parse(m.Groups[1].Value)==0&&long.Parse(m.Groups[2].Value)==0){
     total=long.Parse(m.Groups[3].Value);
     validator=StrongValidator(probe);
     rangeSupported=true;
    }
   }else if(probe.StatusCode==HttpStatusCode.OK){
    total=probe.ContentLength;
    validator=StrongValidator(probe);
    rangeSupported=false;
   }else if((int)probe.StatusCode==416){
    rangeSupported=false;
   }
  }

  d.CanResume=rangeSupported&&(!String.IsNullOrEmpty(validator)||total>0);
  if(!String.IsNullOrEmpty(probedName)&&d.Done==0&&d.AllowAutoRename){
   d.TryAdoptServerFileName(probedName);
  }

  // Validator safety check on resume: discard stale partial if remote validator changed
  bool hadPartial=d.SegDone!=null||File.Exists(d.Partial);
  if(hadPartial){
   bool changed=(!String.IsNullOrEmpty(d.Validator)&&(validator==null||d.Validator!=validator))
                ||(String.IsNullOrEmpty(d.Validator)&&d.Done>0);
   if(changed){
    if(File.Exists(d.Partial))File.Delete(d.Partial);
    d.SegDone=null;d.SegStarts=null;d.SegEnds=null;d.Done=0;
   }
  }

  bool canSplit=rangeSupported&&total>=MinSplitSize;
  if(!canSplit){
   d.Status="Downloading";
   DownloadSingle(d,finalUri);
   return;
  }

  d.Total=total;
  d.Validator=validator;
  d.Status="Downloading";

  int desiredWorkers=total>=1024*1024?MaxWorkers:4;
  object segLock=new object();
  var slots=new List<SegSlot>(MaxDynamicSlots);

  bool validResume=d.SegDone!=null&&d.SegDone.Length>=2&&File.Exists(d.Partial)&&new FileInfo(d.Partial).Length==total;
  if(validResume){
   int n=d.SegDone.Length;
   long chunk=total/n;
   for(int i=0;i<n;i++){
    long st=(d.SegStarts!=null&&d.SegStarts.Length==n)?d.SegStarts[i]:(i*chunk);
    long en=(d.SegEnds!=null&&d.SegEnds.Length==n&&d.SegEnds[i]>=st)?d.SegEnds[i]:((i==n-1)?(total-1):((i+1)*chunk-1));
    long dn=Math.Max(0,Math.Min(d.SegDone[i],en-st+1));
    slots.Add(new SegSlot{Start=st,End=en,Done=dn,State=(st+dn>en)?"Completed":"Waiting"});
   }
  }else{
   int n=desiredWorkers;
   long chunk=total/n;
   for(int i=0;i<n;i++){
    long st=i*chunk;
    long en=(i==n-1)?(total-1):((i+1)*chunk-1);
    slots.Add(new SegSlot{Start=st,End=en,Done=0,State="Waiting"});
   }
   using(var fs=new FileStream(d.Partial,FileMode.Create,FileAccess.Write,FileShare.ReadWrite,FlushThreshold,FileOptions.None)){
    fs.SetLength(total);
   }
  }

  long initialSum=0;
  for(int i=0;i<slots.Count;i++)initialSum+=slots[i].Done;
  d.Done=initialSum;
  SyncSlotTelemetry(d,slots,segLock);
  d.Save();

  volatileFlag fallback=new volatileFlag();
  Exception firstErr=null;
  var rateWatch=Stopwatch.StartNew();
  long rateBaseBytes=d.Done;
  long throttleBaseBytes=d.Done;
  var throttleWatch=Stopwatch.StartNew();
  object rateLock=new object();

  Func<int> acquireNextSlot=()=>{
   lock(segLock){
    for(int i=0;i<slots.Count;i++){
     var s=slots[i];
     if(!s.Active&&s.Start+Interlocked.Read(ref s.Done)<=Volatile.Read(ref s.End)){
      s.Active=true;
      s.State="Connecting...";
      return i;
     }
    }
    // Dynamic work-stealing: split largest active segment with >=1 MB remaining
    if(slots.Count>=MaxDynamicSlots)return -1;
    int victim=-1;
    long bestRem=MinStealBytes*2;
    for(int i=0;i<slots.Count;i++){
     var s=slots[i];
     if(!s.Active)continue;
     long vEnd=Volatile.Read(ref s.End);
     long vPos=s.Start+Interlocked.Read(ref s.Done);
     long rem=vEnd-vPos+1;
     if(rem>bestRem){bestRem=rem;victim=i;}
    }
    if(victim<0)return -1;
    var vs=slots[victim];
    long oldEnd=Volatile.Read(ref vs.End);
    long safeFront=vs.Start+Interlocked.Read(ref vs.Done)+ReadBufSize;
    if(oldEnd-safeFront+1<MinStealBytes*2)return -1;
    long splitAt=safeFront+(oldEnd-safeFront+1)/2;
    Volatile.Write(ref vs.End,splitAt-1);
    var stolen=new SegSlot{Start=splitAt,End=oldEnd,Done=0,Active=true,State="Connecting..."};
    slots.Add(stolen);
    return slots.Count-1;
   }
  };

  int workerCount=Math.Max(desiredWorkers,Math.Min(MaxWorkers,slots.Count));
  Task[] tasks=new Task[workerCount];
  for(int idx=0;idx<workerCount;idx++){
   tasks[idx]=Task.Run(()=>{
    while(!d.Paused&&!d.Cancelled&&!fallback.Value&&firstErr==null){
     int slotIdx=acquireNextSlot();
     if(slotIdx<0)break;
     SegSlot slot;
     lock(segLock){slot=slots[slotIdx];}
     SyncSlotTelemetry(d,slots,segLock);

     for(int attempt=0;attempt<3&&!d.Paused&&!d.Cancelled&&!fallback.Value;attempt++){
      long segStart,reqEnd;
      lock(segLock){
       segStart=slot.Start+Interlocked.Read(ref slot.Done);
       reqEnd=Volatile.Read(ref slot.End);
       if(segStart>reqEnd){slot.State="Completed";slot.Active=false;break;}
       slot.State=attempt==0?"Connecting...":"Retrying...";
      }
      SyncSlotTelemetry(d,slots,segLock);
      try{
       Uri u;
       using(var resp=GetFollowingRedirects(finalUri,segStart,reqEnd,d.Validator,d.Referer,out u)){
        if(resp.StatusCode==HttpStatusCode.OK||(int)resp.StatusCode==416){
         fallback.Value=true;lock(segLock){slot.Active=false;}return;
        }
        if(resp.StatusCode!=HttpStatusCode.PartialContent)throw new IOException("HTTP "+(int)resp.StatusCode);
        string cr=resp.Headers["Content-Range"]??"";
        var m=RangeRe.Match(cr);
        if(!m.Success||long.Parse(m.Groups[1].Value)!=segStart||long.Parse(m.Groups[2].Value)!=reqEnd||long.Parse(m.Groups[3].Value)!=total){
         fallback.Value=true;lock(segLock){slot.Active=false;}return;
        }
        string v=StrongValidator(resp);
        if(!String.IsNullOrEmpty(d.Validator)&&!String.IsNullOrEmpty(v)&&v!=d.Validator){
         fallback.Value=true;lock(segLock){slot.Active=false;}return;
        }

        lock(segLock){slot.State="Receiving data...";}
        SyncSlotTelemetry(d,slots,segLock);

        using(var input=resp.GetResponseStream())
        using(var output=new FileStream(d.Partial,FileMode.Open,FileAccess.Write,FileShare.ReadWrite,FlushThreshold,FileOptions.None)){
         output.Seek(segStart,SeekOrigin.Begin);
         var readBuf=new byte[ReadBufSize];
         var writeBuf=new byte[FlushThreshold];
         int buffered=0;
         long got=0;
         while(!d.Paused&&!d.Cancelled&&!fallback.Value){
          long liveEnd=Volatile.Read(ref slot.End);
          long remAllow=liveEnd-(segStart+got)+1;
          if(remAllow<=0)break;
          int toRead=(int)Math.Min(readBuf.Length,remAllow);
          int n=input.Read(readBuf,0,toRead);
          if(n==0)break;

          long postEnd=Volatile.Read(ref slot.End);
          long clampAllow=postEnd-(segStart+got)+1;
          if(clampAllow<=0)break;
          if(n>clampAllow)n=(int)clampAllow;

          if(buffered+n>writeBuf.Length){
           output.Write(writeBuf,0,buffered);
           buffered=0;
          }
          Buffer.BlockCopy(readBuf,0,writeBuf,buffered,n);
          buffered+=n;

          got+=n;
          long slotDone=Interlocked.Add(ref slot.Done,n);
          d.UpdateSlotDone(slotIdx,slotDone);
          long totalDone=Interlocked.Add(ref d.Done,n);

          int limitBps=d.SpeedLimit;
          if(limitBps>0){
           int sleepMs=0;
           lock(rateLock){
            long elapsed=Math.Max(1,throttleWatch.ElapsedMilliseconds);
            long rem=(totalDone-throttleBaseBytes)*1000/limitBps-elapsed;
            if(rem>15){
             sleepMs=(int)Math.Min(60,rem);
            }else if(elapsed>=1000){
             throttleBaseBytes=totalDone;
             throttleWatch.Restart();
            }
           }
           if(sleepMs>0&&!d.Paused)Thread.Sleep(sleepMs);
          }

          if(rateWatch.ElapsedMilliseconds>=400){
           if(Monitor.TryEnter(rateLock)){
            try{
             long ms=rateWatch.ElapsedMilliseconds;
             if(ms>=400){
              long instant=Math.Max(0,(totalDone-rateBaseBytes)*1000/ms);
              d.Rate=d.Rate>0?(d.Rate*3+instant*7)/10:instant;
              rateBaseBytes=totalDone;
              rateWatch.Restart();
             }
            }finally{Monitor.Exit(rateLock);}
           }
          }
         }
         if(buffered>0)output.Write(writeBuf,0,buffered);
         output.Flush();
        }
        if(d.Paused||d.Cancelled||fallback.Value){
         lock(segLock){slot.State=d.Paused?"Paused":"Stopped";slot.Active=false;}
         SyncSlotTelemetry(d,slots,segLock);
         return;
        }
        if(slot.Start+Interlocked.Read(ref slot.Done)>Volatile.Read(ref slot.End)){
         lock(segLock){slot.State="Completed";slot.Active=false;}
         SyncSlotTelemetry(d,slots,segLock);
         break; // Finished this slot; loop to steal next slow slot if any!
        }
        throw new IOException("Short segment read.");
       }
      }catch(Exception ex){
       if(d.Paused||d.Cancelled||fallback.Value){lock(segLock){slot.Active=false;}return;}
       if(attempt==2){
        lock(segLock){slot.State="Error";slot.Active=false;}
        SyncSlotTelemetry(d,slots,segLock);
        firstErr=ex;return;
       }
       d.Status="Retrying";
       lock(segLock){slot.State="Retrying...";}
       SyncSlotTelemetry(d,slots,segLock);
       Thread.Sleep(400*(attempt+1));
       if(!d.Paused&&!d.Cancelled)d.Status="Downloading";
      }
     }
    }
   });
  }
  Task.WaitAll(tasks);
  SyncSlotTelemetry(d,slots,segLock);

  if(d.Paused||d.Cancelled){d.Save();return;}
  if(fallback.Value){
   if(File.Exists(d.Partial))File.Delete(d.Partial);
   d.SegDone=null;d.SegStarts=null;d.SegEnds=null;d.SegStatus=null;d.Done=0;
   DownloadSingle(d,finalUri);
   return;
  }
  if(firstErr!=null)throw firstErr;
  if(d.Done!=total||new FileInfo(d.Partial).Length!=total)throw new IOException("Incomplete segmented download.");
  if(File.Exists(d.FileName))File.Delete(d.FileName);
  File.Move(d.Partial,d.FileName);
 }

 sealed class volatileFlag { public volatile bool Value; }

 static void DownloadSingle(Download d,Uri targetUri){
  Uri u;
  using(var resp=GetFollowingRedirects(targetUri,-1,-1,null,d.Referer,out u)){
   if(resp.StatusCode!=HttpStatusCode.OK)throw new IOException("HTTP "+(int)resp.StatusCode);
   if(resp.ContentType!=null&&(resp.ContentType.StartsWith("text/html",StringComparison.OrdinalIgnoreCase)||resp.ContentType.StartsWith("application/xhtml",StringComparison.OrdinalIgnoreCase)))
    throw new IOException("Web page returned.");
   d.Total=resp.ContentLength;
   d.Validator=StrongValidator(resp);
   d.CanResume=false;
   d.Done=0;d.SegDone=null;d.SegStarts=null;d.SegEnds=null;
   d.SegStatus=new[]{"Receiving data..."};
   d.Save();
   var watch=Stopwatch.StartNew();
   long prev=0;
   using(var input=resp.GetResponseStream())
   using(var output=new FileStream(d.Partial,FileMode.Create,FileAccess.Write,FileShare.Read,FlushThreshold,FileOptions.None)){
    var readBuf=new byte[ReadBufSize];
    var writeBuf=new byte[FlushThreshold];
    int buffered=0;
    while(!d.Paused&&!d.Cancelled){
     int n=input.Read(readBuf,0,readBuf.Length);
     if(n==0)break;
     if(d.Total>=0&&d.Done+n>d.Total)throw new IOException("Unexpected size.");
     if(buffered+n>writeBuf.Length){
      output.Write(writeBuf,0,buffered);
      buffered=0;
     }
     Buffer.BlockCopy(readBuf,0,writeBuf,buffered,n);
     buffered+=n;
     d.Done+=n;
     if(d.SpeedLimit>0){
      long rem=(d.Done-prev)*1000/d.SpeedLimit-watch.ElapsedMilliseconds;
      while(rem>15&&!d.Paused){Thread.Sleep((int)Math.Min(60,rem));rem=(d.Done-prev)*1000/d.SpeedLimit-watch.ElapsedMilliseconds;}
     }
     if(watch.ElapsedMilliseconds>=400){
      long instant=Math.Max(0,(d.Done-prev)*1000/watch.ElapsedMilliseconds);
      d.Rate=d.Rate>0?(d.Rate*3+instant*7)/10:instant;
      prev=d.Done;watch.Restart();
     }
    }
    if(buffered>0)output.Write(writeBuf,0,buffered);
    output.Flush();
   }
   if(d.Paused||d.Cancelled){if(d.SegStatus!=null)d.SegStatus[0]="Paused";return;}
   if(d.Total>=0&&d.Done!=d.Total)throw new IOException("Incomplete download.");
   if(d.SegStatus!=null)d.SegStatus[0]="Completed";
   if(File.Exists(d.FileName))File.Delete(d.FileName);
   File.Move(d.Partial,d.FileName);
  }
 }

 static string ParseContentDisposition(string header){
  if(String.IsNullOrEmpty(header))return null;
  var mStar=Regex.Match(header,@"filename\*\s*=\s*UTF-8'[^']*'([^;\r\n]+)",RegexOptions.IgnoreCase);
  if(mStar.Success){
   try{return Path.GetFileName(Uri.UnescapeDataString(mStar.Groups[1].Value.Trim()));}catch{}
  }
  var m=Regex.Match(header,@"filename\s*=\s*(?:""([^""]+)""|([^;\r\n]+))",RegexOptions.IgnoreCase);
  if(m.Success){
   string raw=(m.Groups[1].Success?m.Groups[1].Value:m.Groups[2].Value).Trim();
   try{return Path.GetFileName(raw);}catch{}
  }
  return null;
 }
}
