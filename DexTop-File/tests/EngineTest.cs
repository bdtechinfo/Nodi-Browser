using System;
using System.IO;
using System.Net;
using System.Security.Cryptography;
using System.Threading;
using System.Threading.Tasks;

static class EngineTest {
 static string Sha256(byte[] data){
  using(var sha=SHA256.Create())return BitConverter.ToString(sha.ComputeHash(data)).Replace("-","");
 }
 static string Sha256File(string path){return Sha256(File.ReadAllBytes(path));}

 static void Main(){
  SegmentEngine.AllowLoopbackForTests=true;
  var rng=new Random(42);
  byte[] payload=new byte[4*1024*1024+137];
  rng.NextBytes(payload);
  string expectedHash=Sha256(payload);

  int port=48192;
  string prefix="http://127.0.0.1:"+port+"/";
  string etag="\"v1-strong\"";
  bool ignoreRange=false,force416Once=false,omitValidator=false,slowFirstSeg=false;

  var listener=new HttpListener();
  listener.Prefixes.Add(prefix);
  listener.Start();
  var cts=new CancellationTokenSource();
  var server=Task.Run(()=>{
   while(!cts.IsCancellationRequested){
    HttpListenerContext ctx;
    try{ctx=listener.GetContext();}catch{break;}
    Task.Run(()=>{
     try{
      string path=ctx.Request.Url.AbsolutePath;
      if(path=="/zero.bin"){
       ctx.Response.StatusCode=200;ctx.Response.ContentLength64=0;ctx.Response.Close();return;
      }
      string range=ctx.Request.Headers["Range"];
      if(force416Once&&range!=null&&range!="bytes=0-0"){
       force416Once=false;ctx.Response.StatusCode=416;ctx.Response.Close();return;
      }
      if(!omitValidator)ctx.Response.Headers["ETag"]=etag;
      ctx.Response.ContentType="video/mp4";
      if(!ignoreRange&&range!=null&&range.StartsWith("bytes=")){
       var parts=range.Substring(6).Split('-');
       long s=long.Parse(parts[0]);
       long e=parts.Length>1&&parts[1].Length>0?long.Parse(parts[1]):payload.Length-1;
       if(e>=payload.Length)e=payload.Length-1;
       int len=(int)(e-s+1);
       ctx.Response.StatusCode=206;
       ctx.Response.Headers["Content-Range"]="bytes "+s+"-"+e+"/"+payload.Length;
       ctx.Response.ContentLength64=len;
       if(slowFirstSeg&&s==0&&len>65536){
        int pos=0;
        while(pos<len){
         int chunk=Math.Min(32768,len-pos);
         ctx.Response.OutputStream.Write(payload,(int)s+pos,chunk);
         ctx.Response.OutputStream.Flush();
         pos+=chunk;
         Thread.Sleep(25);
        }
       }else{
        ctx.Response.OutputStream.Write(payload,(int)s,len);
       }
      }else{
       ctx.Response.StatusCode=200;
       ctx.Response.ContentLength64=payload.Length;
       ctx.Response.OutputStream.Write(payload,0,payload.Length);
      }
      ctx.Response.Close();
     }catch{}
    });
   }
  });

  string tmpDir=Path.Combine(Path.GetTempPath(),"nodidm-test-"+Guid.NewGuid().ToString("N"));
  Directory.CreateDirectory(tmpDir);
  try{
   // 1. 4-segment 206 parallel download + Unicode filename
   var d1=new Download{Url=new Uri(prefix+"video.mp4"),FileName=Path.Combine(tmpDir,"নদী-test-206.mp4")};
   SegmentEngine.Execute(d1);
   if(Sha256File(d1.FileName)!=expectedHash)throw new Exception("Test 1 (206 segmented) hash mismatch");
   Console.WriteLine("PASS 1: 4-segment 206 parallel download + Unicode path + SHA-256 match");

   // 2. Ignored ranges (200 instead of 206)
   ignoreRange=true;
   var d2=new Download{Url=new Uri(prefix+"video.mp4"),FileName=Path.Combine(tmpDir,"test-200.mp4")};
   SegmentEngine.Execute(d2);
   if(Sha256File(d2.FileName)!=expectedHash)throw new Exception("Test 2 (ignored range 200) hash mismatch");
   ignoreRange=false;
   Console.WriteLine("PASS 2: Ignored range (200) fallback + SHA-256 match");

   // 3. Changed validator on resume -> discards partial and restarts cleanly
   var d3=new Download{Url=new Uri(prefix+"video.mp4"),FileName=Path.Combine(tmpDir,"test-etag.mp4"),Validator="\"old-etag\"",SegDone=new long[]{100,0,0,0}};
   File.WriteAllBytes(d3.Partial,new byte[1024]);
   SegmentEngine.Execute(d3);
   if(Sha256File(d3.FileName)!=expectedHash)throw new Exception("Test 3 (changed validator) hash mismatch");
   Console.WriteLine("PASS 3: Changed validator discards unsafe partial + restarts cleanly");

   // 4. 416 Range Not Satisfiable -> falls back cleanly
   force416Once=true;
   var d4=new Download{Url=new Uri(prefix+"video.mp4"),FileName=Path.Combine(tmpDir,"test-416.mp4")};
   SegmentEngine.Execute(d4);
   if(Sha256File(d4.FileName)!=expectedHash)throw new Exception("Test 4 (416) hash mismatch");
   Console.WriteLine("PASS 4: HTTP 416 recovery + SHA-256 match");

   // 5. Zero-byte file
   var d5=new Download{Url=new Uri(prefix+"zero.bin"),FileName=Path.Combine(tmpDir,"zero.bin")};
   SegmentEngine.Execute(d5);
   if(!File.Exists(d5.FileName)||new FileInfo(d5.FileName).Length!=0)throw new Exception("Test 5 (zero-byte) failed");
   Console.WriteLine("PASS 5: Zero-byte file handled cleanly");

   // 6. 206 WITHOUT ETag/Last-Modified still runs multi-segment parallel engine!
   omitValidator=true;
   var d6=new Download{Url=new Uri(prefix+"cdn-stream"),FileName=Path.Combine(tmpDir,"no-etag.mp4")};
   SegmentEngine.Execute(d6);
   omitValidator=false;
   if(Sha256File(d6.FileName)!=expectedHash||d6.SegDone==null||d6.SegDone.Length<8)
    throw new Exception("Test 6 (206 without ETag multi-segment) failed");
   Console.WriteLine("PASS 6: 8-segment 206 parallel acceleration without ETag ("+d6.SegDone.Length+" segments) + SHA-256 match");

   // 7. Dynamic work-stealing splits slow connection and preserves exact SHA-256
   slowFirstSeg=true;
   var d7=new Download{Url=new Uri(prefix+"slow-tail.mp4"),FileName=Path.Combine(tmpDir,"stolen.mp4")};
   SegmentEngine.Execute(d7);
   slowFirstSeg=false;
   if(Sha256File(d7.FileName)!=expectedHash||d7.SegDone==null||d7.SegDone.Length<=8)
    throw new Exception("Test 7 (dynamic work-stealing) failed: slots="+(d7.SegDone==null?0:d7.SegDone.Length));
   Console.WriteLine("PASS 7: Dynamic work-stealing split slow segment ("+d7.SegDone.Length+" total slots) + exact SHA-256 match");

   Console.WriteLine("ALL 7 ENGINE ACCEPTANCE TESTS PASSED!");
  }finally{
   cts.Cancel();listener.Stop();
   try{Directory.Delete(tmpDir,true);}catch{}
  }
 }
}
