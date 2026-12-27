using System;
using System.IO;
using System.Net;
using System.Drawing;
using System.Windows.Forms;
using System.Threading;
using System.Threading.Tasks;
using System.Diagnostics;
using System.Collections.Generic;
using System.Security.Cryptography;
using System.Text;
using System.Text.RegularExpressions;
using System.Drawing.Drawing2D;

class Download {
 public Uri Url;
 public string FileName,Status="Queued",Validator,Category="Other",Referer,FormatId;
 public long Done,Total;
 public long[] SegDone;
 public long[] SegStarts;
 public long[] SegEnds;
 public string[] SegStatus;
 public volatile bool Paused;
 public bool Running;
 public bool Cancelled;
 public bool CanResume=true;
 public bool AllowAutoRename=true;
 public bool ClosePopupOnComplete;
 public bool OpenFileOnComplete;
 public bool OpenFolderOnComplete;
 public volatile int SpeedLimit;
 public long Rate;
 public string Record;
 public DateTime AddedAt=DateTime.Now;
 readonly object stateLock=new object();

 static readonly HashSet<string> DangerousExts=new HashSet<string>(StringComparer.OrdinalIgnoreCase){
  ".exe",".msi",".bat",".cmd",".ps1",".vbs",".js",".jse",".wsf",".wsh",".scr",".pif",".com",".hta",".jar",".lnk",".reg",".dll",".cpl"
 };
 public static bool IsExecutablePath(string path){
  string ext=Path.GetExtension(path??"")??"";
  return DangerousExts.Contains(ext);
 }

 public void SetSegmentSnapshot(long[] starts,long[] ends,long[] done,string[] status){
  lock(stateLock){
   SegStarts=starts;
   SegEnds=ends;
   SegDone=done;
   SegStatus=status;
  }
 }
 public void UpdateSlotDone(int idx,long val){
  var arr=SegDone;
  if(arr!=null&&idx>=0&&idx<arr.Length)Volatile.Write(ref arr[idx],val);
 }
 public void GetSegmentSnapshot(out long[] starts,out long[] ends,out long[] done,out string[] status){
  lock(stateLock){
   starts=SegStarts;
   ends=SegEnds;
   done=SegDone;
   status=SegStatus;
  }
 }

 public void TryAdoptServerFileName(string serverName){
  if(String.IsNullOrWhiteSpace(serverName)||String.IsNullOrEmpty(FileName))return;
  string clean=Path.GetFileName(serverName.Trim());
  foreach(char c in Path.GetInvalidFileNameChars())clean=clean.Replace(c,'_');
  clean=clean.Trim('.',' ');
  if(clean.Length<2||!clean.Contains("."))return;
  string newExt=Path.GetExtension(clean);
  if(newExt.Length>16)return;
  // Never allow Content-Disposition to silently morph a non-executable into an executable/script
  if(DangerousExts.Contains(newExt)&&!DangerousExts.Contains(Path.GetExtension(FileName)??""))return;
  if(clean.Length>120){
   string stem=Path.GetFileNameWithoutExtension(clean);
   int maxStem=Math.Max(8,120-newExt.Length);
   if(stem.Length>maxStem)stem=stem.Substring(0,maxStem);
   clean=stem+newExt;
  }
  string dir=Path.GetDirectoryName(FileName);
  if(String.IsNullOrEmpty(dir))return;
  string candidate=Path.Combine(dir,clean);
  if(String.Equals(candidate,FileName,StringComparison.OrdinalIgnoreCase))return;
  if(!File.Exists(candidate)&&!File.Exists(candidate+".part")){
   FileName=candidate;
   Category=Categories.ForFile(FileName);
  }
 }

 static string OneLine(string s){
  if(String.IsNullOrEmpty(s))return "";
  return s.Replace('\r',' ').Replace('\n',' ').Trim();
 }

 public void Save(){
  if(Record==null)return;
  lock(stateLock){
   string segs=SegDone==null?"":String.Join(",",Array.ConvertAll(SegDone,x=>x.ToString()));
   string bounds="";
   if(SegStarts!=null&&SegEnds!=null&&SegStarts.Length==SegEnds.Length&&SegDone!=null&&SegDone.Length==SegStarts.Length){
    var pairs=new string[SegStarts.Length];
    for(int i=0;i<pairs.Length;i++)pairs[i]=SegStarts[i]+"-"+SegEnds[i];
    bounds=String.Join(",",pairs);
   }
   var data=Encoding.UTF8.GetBytes(String.Join("\n",new[]{
    OneLine(Url.AbsoluteUri),OneLine(FileName),OneLine(Validator),Total.ToString(),OneLine(Status),
    OneLine(Category??"Other"),segs,bounds,OneLine(Referer),OneLine(FormatId)
   }));
   var encrypted=ProtectedData.Protect(data,null,DataProtectionScope.CurrentUser);
   string tmp=Record+"."+Guid.NewGuid().ToString("N")+".tmp";
   File.WriteAllBytes(tmp,encrypted);
   if(File.Exists(Record))File.Replace(tmp,Record,null);
   else File.Move(tmp,Record);
  }
 }

 public static Download Load(string path){
  var data=ProtectedData.Unprotect(File.ReadAllBytes(path),null,DataProtectionScope.CurrentUser);
  var fields=Encoding.UTF8.GetString(data).Split('\n');
  var item=new Download{Url=Shared.Parse(fields[0]),FileName=fields[1],Validator=fields[2],Total=long.Parse(fields[3]),Record=path};
  item.Category=fields.Length>5&&!String.IsNullOrEmpty(fields[5])?fields[5]:Categories.ForFile(item.FileName);
  if(fields.Length>6&&!String.IsNullOrEmpty(fields[6])){
   var parts=fields[6].Split(',');
   item.SegDone=new long[parts.Length];
   for(int i=0;i<parts.Length;i++)long.TryParse(parts[i],out item.SegDone[i]);
  }
  if(fields.Length>7&&!String.IsNullOrEmpty(fields[7])){
   var bp=fields[7].Split(',');
   if(item.SegDone!=null&&bp.Length==item.SegDone.Length){
    item.SegStarts=new long[bp.Length];
    item.SegEnds=new long[bp.Length];
    for(int i=0;i<bp.Length;i++){
     var se=bp[i].Split('-');
     if(se.Length==2){long.TryParse(se[0],out item.SegStarts[i]);long.TryParse(se[1],out item.SegEnds[i]);}
    }
   }
  }
  if(fields.Length>8&&!String.IsNullOrEmpty(fields[8]))item.Referer=fields[8];
  if(fields.Length>9&&!String.IsNullOrEmpty(fields[9]))item.FormatId=fields[9];
  item.Status=File.Exists(item.FileName)?"Completed":"Paused";
  if(File.Exists(item.FileName)){
   var fi=new FileInfo(item.FileName);
   item.Done=fi.Length;
   if(item.Total<=0)item.Total=fi.Length;
   item.AddedAt=fi.LastWriteTime;
  }else{
   item.AddedAt=File.GetLastWriteTime(path);
   if(item.SegDone!=null){long s=0;foreach(long x in item.SegDone)s+=x;item.Done=s;}
   else item.Done=File.Exists(item.Partial)?new FileInfo(item.Partial).Length:0;
  }
  return item;
 }

 public ListViewItem Row;
 public string Partial {get{return FileName+".part";}}
 public int Percent=-1;
 public Process ActiveProc;
 static string LocalBin{get{return Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"NodiDM","bin");}}
 public static string FindTool(string name){
  string[] places={
   Path.Combine(AppDomain.CurrentDomain.BaseDirectory,"bin",name),
   Path.Combine(AppDomain.CurrentDomain.BaseDirectory,name),
   Path.Combine(LocalBin,name)
  };
  foreach(string p in places)if(File.Exists(p))return p;
  return null;
 }

 public void Run(){
  string extPath=Path.GetExtension(Url.AbsolutePath).ToLowerInvariant();
  bool isStreamManifest=extPath==".m3u8"||extPath==".mpd";
  bool hasYtFormat=!String.IsNullOrEmpty(FormatId)&&FormatId!="direct";
  string engine=FindTool("yt-dlp.exe");

  if(!isStreamManifest&&!hasYtFormat){
   if(Shared.IsDirectFile(Url)||engine==null){
    SegmentEngine.Execute(this);
    return;
   }
   try{
    SegmentEngine.Execute(this);
    return;
   }catch(IOException ex){
    if(!ex.Message.Contains("Web page"))throw;
   }
  }
  if(engine==null)throw new IOException("Media engine unavailable. Use a direct file URL.");
  RunYtDlp(engine);
 }

 static readonly Regex SafeFormatRe=new Regex(@"^[A-Za-z0-9_+./<=\[\]-]{1,120}$",RegexOptions.Compiled);
 public static void KillProcessTree(Process proc){
  if(proc==null)return;
  try{
   if(!proc.HasExited){
    try{
     using(var killer=Process.Start(new ProcessStartInfo("taskkill.exe","/PID "+proc.Id+" /T /F"){UseShellExecute=false,CreateNoWindow=true})){
      if(killer!=null)killer.WaitForExit(2000);
     }
    }catch{}
    if(!proc.HasExited)proc.Kill();
   }
  }catch{}
 }

 void RunYtDlp(string ytdlp){
  Shared.CheckAddress(Url);
  CanResume=true;
  SegStatus=new[]{"Streaming via media engine..."};
  string dir=Path.GetDirectoryName(FileName);
  string ffmpeg=FindTool("ffmpeg.exe");
  var args=new StringBuilder("--ignore-config --newline --progress --no-playlist --concurrent-fragments 4 --buffer-size 64K --merge-output-format mp4 --print \"after_move:__NODI_DEST__:%(filepath)s\" ");
  if(ffmpeg!=null)args.Append("--ffmpeg-location \"").Append(Path.GetDirectoryName(ffmpeg).TrimEnd('\\')).Append("\" ");
  if(!String.IsNullOrEmpty(Referer))args.Append("--referer \"").Append(Referer.Replace("\"","").TrimEnd('\\')).Append("\" ");
  if(!String.IsNullOrEmpty(FormatId)&&FormatId!="direct"&&SafeFormatRe.IsMatch(FormatId))
   args.Append("-f \"").Append(FormatId).Append("\" ");
  if(SpeedLimit>0)args.Append("--limit-rate ").Append(SpeedLimit).Append(" ");
  string outTpl=!AllowAutoRename?FileName:Path.Combine(dir,"%(title).90s-%(id)s.%(ext)s");
  args.Append("-o \"").Append(outTpl.TrimEnd('\\')).Append("\" ");
  args.Append("-- \"").Append(Url.AbsoluteUri).Append("\"");
  var psi=new ProcessStartInfo(ytdlp,args.ToString()){
   UseShellExecute=false,CreateNoWindow=true,RedirectStandardOutput=true,RedirectStandardError=true,
   StandardOutputEncoding=Encoding.UTF8,StandardErrorEncoding=Encoding.UTF8
  };
  var pctRe=new Regex(@"\[download\]\s+(\d+(?:\.\d+)?)%(?:\s+of\s+~?\s*(\d+(?:\.\d+)?)(KiB|MiB|GiB))?(?:\s+at\s+(\d+(?:\.\d+)?)(KiB|MiB|GiB)/s)?");
  var destRe=new Regex(@"(?:Destination:\s+|Merging formats into\s+""|\[download\]\s+)(.+?)(?:""|\s+has already been downloaded|$)");
  string lastErr="";
  using(var proc=Process.Start(psi)){
   ActiveProc=proc;
   proc.ErrorDataReceived+=(s,e)=>{if(!String.IsNullOrEmpty(e.Data))lastErr=e.Data;};
   proc.BeginErrorReadLine();
   string line;
   while((line=proc.StandardOutput.ReadLine())!=null){
    if(Paused||Cancelled){KillProcessTree(proc);break;}
    if(line.StartsWith("__NODI_DEST__:")) {
     string finalP=line.Substring(14).Trim().Trim('"');
     if(finalP.Length>3)FileName=finalP;
     continue;
    }
    var pm=pctRe.Match(line);
    if(pm.Success){
     double pct;
     if(double.TryParse(pm.Groups[1].Value,System.Globalization.NumberStyles.Any,System.Globalization.CultureInfo.InvariantCulture,out pct)){
      Percent=(int)Math.Max(0,Math.Min(100,Math.Round(pct)));
      if(pm.Groups[2].Success){
       double sz;
       if(double.TryParse(pm.Groups[2].Value,System.Globalization.NumberStyles.Any,System.Globalization.CultureInfo.InvariantCulture,out sz)){
        long mult=pm.Groups[3].Value=="GiB"?1073741824L:(pm.Groups[3].Value=="MiB"?1048576L:1024L);
        Total=(long)(sz*mult);
        Done=(long)(Total*(pct/100.0));
       }
      }else if(Total<=100){
       Total=100;Done=Percent;
      }
      if(pm.Groups[4].Success){
       double sp;
       if(double.TryParse(pm.Groups[4].Value,System.Globalization.NumberStyles.Any,System.Globalization.CultureInfo.InvariantCulture,out sp)){
        long mult=pm.Groups[5].Value=="GiB"?1073741824L:(pm.Groups[5].Value=="MiB"?1048576L:1024L);
        Rate=(long)(sp*mult);
       }
      }
     }
     continue;
    }
    if(line.Contains("Destination:")||line.Contains("Merging formats into")||line.Contains("has already been downloaded")){
     var dm=destRe.Match(line);
     if(dm.Success){
      string path=dm.Groups[1].Value.Trim().Trim('"');
      if(path.Length>3&&path.Contains("\\"))FileName=path;
     }
    }
   }
   proc.WaitForExit();
   ActiveProc=null;
   if(Paused||Cancelled)return;
   if(proc.ExitCode!=0)throw new IOException(String.IsNullOrEmpty(lastErr)?"yt-dlp failed ("+proc.ExitCode+")":lastErr);
   Percent=100;
   if(File.Exists(FileName)){Total=Done=new FileInfo(FileName).Length;AddedAt=DateTime.Now;}
  }
 }

 internal Uri Receive(HttpWebRequest request){
  Shared.ConfigureNetwork();
  request.AllowAutoRedirect=false;
  request.Timeout=15000;
  request.ReadWriteTimeout=20000;
  request.UserAgent="NodiDM/"+Shared.Version;
  request.Accept="*/*";
  long offset=File.Exists(Partial)?new FileInfo(Partial).Length:0;
  if(offset>0&&(Total<=0||String.IsNullOrEmpty(Validator)))throw new IOException("Resume unavailable. Start a new copy.");
  if(offset>0){
   request.AddRange(offset);
   request.Headers["If-Range"]=Validator;
  }
  HttpWebResponse response=null;
  try{
   response=(HttpWebResponse)request.GetResponse();
  }catch(WebException ex){
   var err=ex.Response as HttpWebResponse;
   if(err!=null){
    int sc=(int)err.StatusCode;
    if(sc==301||sc==302||sc==303||sc==307||sc==308){
     string loc=err.Headers["Location"];
     err.Dispose();
     if(String.IsNullOrEmpty(loc))throw new IOException("Invalid redirect.");
     Uri next;
     if(!Uri.TryCreate(request.RequestUri,loc,out next)||next.Scheme!="https")throw new IOException("Unsafe redirect.");
     return next;
    }
    err.Dispose();
   }
   throw;
  }
  using(response){
   int code=(int)response.StatusCode;
   if(code==301||code==302||code==303||code==307||code==308){
    string loc=response.Headers["Location"];
    if(String.IsNullOrEmpty(loc))throw new IOException("Invalid redirect.");
    Uri next;
    if(!Uri.TryCreate(request.RequestUri,loc,out next)||next.Scheme!="https")throw new IOException("Unsafe redirect.");
    return next;
   }
   string tag=response.Headers["ETag"];
   if(offset>0){
    if(response.StatusCode!=HttpStatusCode.PartialContent||tag!=Validator||
       response.Headers["Content-Range"]!="bytes "+offset+"-"+(Total-1)+"/"+Total)
     throw new IOException("File changed. Partial copy kept.");
   }else{
    if(response.StatusCode!=HttpStatusCode.OK)throw new IOException("Unexpected response.");
    Total=response.ContentLength;
    Validator=tag!=null&&!tag.StartsWith("W/")?tag:null;
   }
   if(response.ContentType!=null&&(response.ContentType.StartsWith("text/",StringComparison.OrdinalIgnoreCase)||response.ContentType.StartsWith("application/json",StringComparison.OrdinalIgnoreCase)))
    throw new IOException("Video unavailable.");
   Done=offset;
   Save();
   var watch=Stopwatch.StartNew();
   long previous=Done;
   using(var input=response.GetResponseStream())
   using(var output=new FileStream(Partial,offset==0?FileMode.CreateNew:FileMode.Append,FileAccess.Write,FileShare.Read)){
    var buffer=new byte[65536];
    while(!Paused){
     int bytes=input.Read(buffer,0,buffer.Length);
     if(bytes==0)break;
     if(Total>0&&Done+bytes>Total)throw new IOException("Unexpected size.");
     output.Write(buffer,0,bytes);
     Done+=bytes;
     if(SpeedLimit>0){
      long remaining=(Done-previous)*1000/SpeedLimit-watch.ElapsedMilliseconds;
      while(remaining>0&&!Paused){
       Thread.Sleep((int)Math.Min(100,remaining));
       remaining=(Done-previous)*1000/SpeedLimit-watch.ElapsedMilliseconds;
      }
     }
     if(watch.ElapsedMilliseconds>=1000){
      Rate=(Done-previous)*1000/watch.ElapsedMilliseconds;
      previous=Done;
      watch.Restart();
     }
    }
   }
   if(Paused)return null;
   if(Done==0||Total>=0&&Done!=Total)throw new IOException("Incomplete download.");
   File.Move(Partial,FileName);
   return null;
  }
 }
}

sealed class BufferedListView : ListView {
 public int HoverIndex=-1;
 public BufferedListView(){
  DoubleBuffered=true;
  SetStyle(ControlStyles.OptimizedDoubleBuffer|ControlStyles.AllPaintingInWmPaint,true);
 }
 void InvalidateRow(int index){
  if(index>=0&&index<Items.Count){
   try{Invalidate(GetItemRect(index));}catch{Invalidate();}
  }
 }
 protected override void OnMouseMove(MouseEventArgs e){
  base.OnMouseMove(e);
  var hit=HitTest(e.Location);
  int next=hit.Item!=null?hit.Item.Index:-1;
  if(next!=HoverIndex){
   int old=HoverIndex;HoverIndex=next;
   InvalidateRow(old);InvalidateRow(HoverIndex);
  }
 }
 protected override void OnMouseLeave(EventArgs e){
  base.OnMouseLeave(e);
  if(HoverIndex!=-1){
   int old=HoverIndex;HoverIndex=-1;
   InvalidateRow(old);
  }
 }
}

// Icon-above-label flat toolbar button (soft-dark APK theme)
sealed class ToolIconButton : Control {
 bool hovered,pressed;
 float anim;
 readonly bool accent;
 readonly string iconKind;
 readonly Font labelFont=new Font("Segoe UI",8.5f);
 readonly System.Windows.Forms.Timer animTimer=new System.Windows.Forms.Timer{Interval=16};
 static readonly Color BarBg=Color.FromArgb(36,65,78);
 static readonly Color MintAccent=Color.FromArgb(128,247,213);
 static readonly Color TextLight=Color.FromArgb(230,237,243);
 static readonly Color TextDisabled=Color.FromArgb(152,178,187);
 static readonly Color HoverBg=Color.FromArgb(58,93,106);
 static readonly Color PressBg=Color.FromArgb(42,101,100);

 public ToolIconButton(string text,string icon,Action onClick,bool isAccent=false,int width=54){
  Text=text;iconKind=icon;accent=isAccent;
  Size=new Size(width,46);
  Cursor=Cursors.Hand;
  SetStyle(ControlStyles.AllPaintingInWmPaint|ControlStyles.UserPaint|ControlStyles.OptimizedDoubleBuffer|ControlStyles.ResizeRedraw,true);
  animTimer.Tick+=(s,e)=>{
   float target=hovered?1f:0f;
   anim+=(target-anim)*0.32f;
   if(Math.Abs(target-anim)<0.02f){anim=target;animTimer.Stop();}
   Invalidate();
  };
  Click+=(s,e)=>{if(Enabled)onClick();};
 }
 protected override void Dispose(bool disposing){
  if(disposing){animTimer.Dispose();labelFont.Dispose();}
  base.Dispose(disposing);
 }
 protected override void OnMouseEnter(EventArgs e){hovered=true;if(Enabled)animTimer.Start();base.OnMouseEnter(e);}
 protected override void OnMouseLeave(EventArgs e){hovered=false;pressed=false;if(Enabled&&anim>0.01f)animTimer.Start();base.OnMouseLeave(e);}
 protected override void OnMouseDown(MouseEventArgs e){if(e.Button==MouseButtons.Left){pressed=true;Invalidate();}base.OnMouseDown(e);}
 protected override void OnMouseUp(MouseEventArgs e){pressed=false;Invalidate();base.OnMouseUp(e);}
 protected override void OnEnabledChanged(EventArgs e){Cursor=Enabled?Cursors.Hand:Cursors.Default;if(!Enabled){hovered=false;pressed=false;anim=0f;animTimer.Stop();}Invalidate();base.OnEnabledChanged(e);}
 protected override void OnPaint(PaintEventArgs e){
  e.Graphics.SmoothingMode=SmoothingMode.AntiAlias;
  using(var wb=new SolidBrush(BarBg))e.Graphics.FillRectangle(wb,ClientRectangle);
  if(Enabled&&(anim>0.02f||pressed)){
   int alpha=pressed?255:(int)(255*anim);
   Color bg=pressed?PressBg:Color.FromArgb(alpha,HoverBg);
   using(var path=Nodi.Rounded(Width-3,Height-3,8))
   using(var b=new SolidBrush(bg)){
    e.Graphics.TranslateTransform(1,1);
    e.Graphics.FillPath(b,path);
    e.Graphics.ResetTransform();
   }
  }
  Color fg=!Enabled?TextDisabled:(accent?MintAccent:TextLight);
  int iconSz=16;
  NodiVector.Draw(e.Graphics,iconKind,new RectangleF((Width-iconSz)/2f,6f,iconSz,iconSz),fg);
  var tr=new Rectangle(0,25,Width,18);
  TextRenderer.DrawText(e.Graphics,Text,labelFont,tr,fg,TextFormatFlags.HorizontalCenter|TextFormatFlags.VerticalCenter|TextFormatFlags.SingleLine);
 }
}

enum SoftBtnStyle { Primary, Secondary, Danger }

sealed class SoftButton : Control {
 bool hovered,pressed;
 float anim;
 readonly SoftBtnStyle style;
 readonly Font boldFont=new Font("Segoe UI Semibold",9.5f);
 readonly System.Windows.Forms.Timer animTimer=new System.Windows.Forms.Timer{Interval=16};
 static readonly Color Mint=Color.FromArgb(128,247,213);
 static readonly Color MintHover=Color.FromArgb(161,255,229);
 static readonly Color DarkInk=Color.FromArgb(25,49,62);
 static readonly Color SecBg=Color.FromArgb(57,92,105);
 static readonly Color SecHover=Color.FromArgb(42,101,100);
 static readonly Color DangerBg=Color.FromArgb(74,37,42);
 static readonly Color DangerHover=Color.FromArgb(96,44,50);
 static readonly Color DangerFg=Color.FromArgb(252,165,165);
 static readonly Color DangerBorder=Color.FromArgb(127,54,63);
 static readonly Color BorderCol=Color.FromArgb(71,103,115);
 static readonly Color TextLight=Color.FromArgb(245,246,248);
 static readonly Color TextMuted=Color.FromArgb(173,199,209);

 public SoftButton(string text,bool isPrimary,Action onClick):this(text,isPrimary?SoftBtnStyle.Primary:SoftBtnStyle.Secondary,onClick){}
 public SoftButton(string text,SoftBtnStyle btnStyle,Action onClick){
  Text=text;style=btnStyle;
  Size=new Size(96,32);
  Cursor=Cursors.Hand;
  SetStyle(ControlStyles.AllPaintingInWmPaint|ControlStyles.UserPaint|ControlStyles.OptimizedDoubleBuffer|ControlStyles.ResizeRedraw,true);
  animTimer.Tick+=(s,e)=>{
   float target=hovered?1f:0f;
   anim+=(target-anim)*0.32f;
   if(Math.Abs(target-anim)<0.02f){anim=target;animTimer.Stop();}
   Invalidate();
  };
  Click+=(s,e)=>{if(Enabled)onClick();};
 }
 protected override void Dispose(bool disposing){
  if(disposing){animTimer.Dispose();boldFont.Dispose();}
  base.Dispose(disposing);
 }
 static Color Lerp(Color a,Color b,float t){
  return Color.FromArgb((int)(a.R+(b.R-a.R)*t),(int)(a.G+(b.G-a.G)*t),(int)(a.B+(b.B-a.B)*t));
 }
 protected override void OnMouseEnter(EventArgs e){hovered=true;if(Enabled)animTimer.Start();base.OnMouseEnter(e);}
 protected override void OnMouseLeave(EventArgs e){hovered=false;pressed=false;if(Enabled&&anim>0.01f)animTimer.Start();base.OnMouseLeave(e);}
 protected override void OnMouseDown(MouseEventArgs e){if(e.Button==MouseButtons.Left){pressed=true;Invalidate();}base.OnMouseDown(e);}
 protected override void OnMouseUp(MouseEventArgs e){pressed=false;Invalidate();base.OnMouseUp(e);}
 protected override void OnEnabledChanged(EventArgs e){Cursor=Enabled?Cursors.Hand:Cursors.Default;if(!Enabled){hovered=false;pressed=false;anim=0f;animTimer.Stop();}Invalidate();base.OnEnabledChanged(e);}
 protected override void OnPaint(PaintEventArgs e){
  e.Graphics.SmoothingMode=SmoothingMode.AntiAlias;
  Color bg,fg,bd=BorderCol;
  if(!Enabled){bg=Color.FromArgb(40,44,50);fg=TextMuted;}
  else if(style==SoftBtnStyle.Primary){bg=pressed?Mint:Lerp(Mint,MintHover,anim);fg=DarkInk;}
  else if(style==SoftBtnStyle.Danger){bg=pressed?DangerHover:Lerp(DangerBg,DangerHover,anim);fg=DangerFg;bd=DangerBorder;}
  else{bg=pressed?SecHover:Lerp(SecBg,SecHover,anim);fg=TextLight;}
  using(var path=Nodi.Rounded(Width-1,Height-1,8))
  using(var b=new SolidBrush(bg))
   e.Graphics.FillPath(b,path);
  if(style!=SoftBtnStyle.Primary){
   using(var path=Nodi.Rounded(Width-1,Height-1,8))
   using(var p=new Pen(bd,1f))
    e.Graphics.DrawPath(p,path);
  }
  TextRenderer.DrawText(e.Graphics,Text,style==SoftBtnStyle.Primary?boldFont:Font,ClientRectangle,fg,TextFormatFlags.NoPrefix|TextFormatFlags.HorizontalCenter|TextFormatFlags.VerticalCenter|TextFormatFlags.SingleLine);
 }
}

sealed class SoftInput : Control {
 public readonly TextBox Inner=new TextBox();
 bool focused;
 static readonly Color Bg=Color.FromArgb(25,49,62);
 static readonly Color Border=Color.FromArgb(71,103,115);
 static readonly Color FocusBorder=Color.FromArgb(128,247,213);
 static readonly Color Fg=Color.FromArgb(245,246,248);

 public SoftInput(int width=240,int height=32,bool password=false){
  Size=new Size(width,height);
  BackColor=Bg;
  SetStyle(ControlStyles.AllPaintingInWmPaint|ControlStyles.UserPaint|ControlStyles.OptimizedDoubleBuffer|ControlStyles.ResizeRedraw,true);
  Inner.BorderStyle=BorderStyle.None;
  Inner.BackColor=Bg;
  Inner.ForeColor=Fg;
  Inner.UseSystemPasswordChar=password;
  Inner.GotFocus+=(s,e)=>{focused=true;Invalidate();};
  Inner.LostFocus+=(s,e)=>{focused=false;Invalidate();};
  Controls.Add(Inner);
  LayoutInner();
 }
 public override string Text{get{return Inner.Text;}set{Inner.Text=value??"";}}
 protected override void OnFontChanged(EventArgs e){base.OnFontChanged(e);Inner.Font=Font;LayoutInner();}
 protected override void OnResize(EventArgs e){base.OnResize(e);LayoutInner();}
 void LayoutInner(){
  int padX=10;
  int h=Math.Max(16,Inner.PreferredHeight);
  Inner.SetBounds(padX,Math.Max(3,(Height-h)/2),Math.Max(20,Width-padX*2),h);
 }
 protected override void OnPaint(PaintEventArgs e){
  e.Graphics.SmoothingMode=SmoothingMode.AntiAlias;
  using(var path=Nodi.Rounded(Width-1,Height-1,7)){
   using(var b=new SolidBrush(Bg))e.Graphics.FillPath(b,path);
   using(var p=new Pen(focused?FocusBorder:Border,1f))e.Graphics.DrawPath(p,path);
  }
 }
}

sealed class SoftSelect : ComboBox {
 static readonly Color Bg=Color.FromArgb(237,247,249);
 static readonly Color SelBg=Color.FromArgb(42,101,100);
 static readonly Color Mint=Color.FromArgb(128,247,213);
 static readonly Color Fg=Color.FromArgb(26,55,69);
 public SoftSelect(){
  DropDownStyle=ComboBoxStyle.DropDownList;
  DrawMode=DrawMode.OwnerDrawFixed;
  FlatStyle=FlatStyle.Flat;
  BackColor=Bg;ForeColor=Fg;
  ItemHeight=24;
  DrawItem+=(s,e)=>{
   if(e.Index<0)return;
   bool sel=(e.State&DrawItemState.Selected)!=0;
   using(var b=new SolidBrush(sel?SelBg:Bg))e.Graphics.FillRectangle(b,e.Bounds);
   TextRenderer.DrawText(e.Graphics,Items[e.Index].ToString(),Font,Rectangle.Inflate(e.Bounds,-6,0),sel?Mint:Fg,TextFormatFlags.VerticalCenter|TextFormatFlags.SingleLine);
  };
 }
}

sealed class BridgeBadge : Control {
 public string StatusText="Bridge: Ready";
 public bool Connected=true;
 readonly Font badgeFont=new Font("Segoe UI",8.5f);
 public BridgeBadge(){
  Size=new Size(164,28);
  Cursor=Cursors.Hand;
  SetStyle(ControlStyles.AllPaintingInWmPaint|ControlStyles.UserPaint|ControlStyles.OptimizedDoubleBuffer|ControlStyles.ResizeRedraw,true);
 }
 protected override void Dispose(bool disposing){
  if(disposing)badgeFont.Dispose();
  base.Dispose(disposing);
 }
 protected override void OnPaint(PaintEventArgs e){
  e.Graphics.SmoothingMode=SmoothingMode.AntiAlias;
  using(var wb=new SolidBrush(Color.FromArgb(36,65,78)))e.Graphics.FillRectangle(wb,ClientRectangle);
  using(var path=Nodi.Rounded(Width-1,Height-1,Height-2)){
   using(var b=new SolidBrush(Color.FromArgb(29,55,68)))e.Graphics.FillPath(b,path);
   using(var p=new Pen(Color.FromArgb(81,115,126),1f))e.Graphics.DrawPath(p,path);
  }
  using(var dot=new SolidBrush(Connected?Color.FromArgb(76,222,175):Color.FromArgb(217,119,6)))
   e.Graphics.FillEllipse(dot,11,(Height-8)/2f,8,8);
  TextRenderer.DrawText(e.Graphics,StatusText,badgeFont,new Rectangle(24,0,Width-30,Height),Color.FromArgb(214,220,228),TextFormatFlags.Left|TextFormatFlags.VerticalCenter|TextFormatFlags.EndEllipsis|TextFormatFlags.SingleLine);
 }
}

sealed class CategorySidebar : Control {
 public struct CatEntry {
  public string Key,Label;
  public bool SeparatorBefore;
 }
 public readonly CatEntry[] Entries={
  new CatEntry{Key="All",Label="All Downloads"},
  new CatEntry{Key="Videos",Label="Video"},
  new CatEntry{Key="Audio",Label="Audio"},
  new CatEntry{Key="Documents",Label="Documents"},
  new CatEntry{Key="Archives",Label="Compressed"},
  new CatEntry{Key="Programs",Label="Programs"},
  new CatEntry{Key="Unfinished",Label="Unfinished",SeparatorBefore=true},
  new CatEntry{Key="Finished",Label="Finished"}
 };
 public string SelectedKey="All";
 public Func<string,int> CountOf;
 public event Action<string> CategoryChanged;
 int hoverIdx=-1;
 const int HeaderH=30;
 const int RowH=30;
 readonly Font headerFont=new Font("Segoe UI Semibold",8f);
 readonly Font rowFont=new Font("Segoe UI",9.5f);
 readonly Font countFont=new Font("Segoe UI",8f);
 static readonly Color Bg=Color.FromArgb(43,74,87);
 static readonly Color Border=Color.FromArgb(71,103,115);
 static readonly Color ActiveBg=Color.FromArgb(42,101,100);
 static readonly Color Mint=Color.FromArgb(128,247,213);
 static readonly Color HovBg=Color.FromArgb(56,92,106);
 static readonly Color HeaderFg=Color.FromArgb(189,214,222);
 static readonly Color RowFg=Color.FromArgb(218,224,232);
 static readonly Color PillBg=Color.FromArgb(32,58,71);

 public CategorySidebar(){
  Width=176;
  Cursor=Cursors.Hand;
  SetStyle(ControlStyles.AllPaintingInWmPaint|ControlStyles.UserPaint|ControlStyles.OptimizedDoubleBuffer|ControlStyles.ResizeRedraw,true);
 }
 protected override void Dispose(bool disposing){
  if(disposing){headerFont.Dispose();rowFont.Dispose();countFont.Dispose();}
  base.Dispose(disposing);
 }
 Rectangle RowRect(int i){
  int y=HeaderH;
  for(int k=0;k<i;k++){y+=RowH;if(Entries[k+1].SeparatorBefore)y+=16;}
  return new Rectangle(10,y,Width-20,RowH-2);
 }
 int HitIndex(Point p){
  for(int i=0;i<Entries.Length;i++)if(RowRect(i).Contains(p))return i;
  return -1;
 }
 protected override void OnMouseMove(MouseEventArgs e){
  base.OnMouseMove(e);
  int idx=HitIndex(e.Location);
  if(idx!=hoverIdx){
   int old=hoverIdx;hoverIdx=idx;
   if(old>=0)Invalidate(Rectangle.Inflate(RowRect(old),2,2));
   if(hoverIdx>=0)Invalidate(Rectangle.Inflate(RowRect(hoverIdx),2,2));
  }
 }
 protected override void OnMouseLeave(EventArgs e){
  base.OnMouseLeave(e);
  if(hoverIdx!=-1){
   int old=hoverIdx;hoverIdx=-1;
   if(old>=0)Invalidate(Rectangle.Inflate(RowRect(old),2,2));
  }
 }
 protected override void OnMouseClick(MouseEventArgs e){
  base.OnMouseClick(e);
  int idx=HitIndex(e.Location);
  if(idx>=0&&Entries[idx].Key!=SelectedKey){
   SelectedKey=Entries[idx].Key;
   Invalidate();
   if(CategoryChanged!=null)CategoryChanged(SelectedKey);
  }
 }
 protected override void OnPaint(PaintEventArgs e){
  e.Graphics.SmoothingMode=SmoothingMode.AntiAlias;
  using(var b=new SolidBrush(Bg))e.Graphics.FillRectangle(b,ClientRectangle);
  using(var p=new Pen(Border))e.Graphics.DrawLine(p,Width-1,0,Width-1,Height);
  TextRenderer.DrawText(e.Graphics,"CATEGORIES",headerFont,new Rectangle(16,10,Width-24,20),HeaderFg,TextFormatFlags.Left|TextFormatFlags.VerticalCenter);
  for(int i=0;i<Entries.Length;i++){
   var r=RowRect(i);
   if(Entries[i].SeparatorBefore){
    using(var sep=new Pen(Border))e.Graphics.DrawLine(sep,14,r.Y-8,Width-14,r.Y-8);
   }
   bool sel=Entries[i].Key==SelectedKey;
   bool hov=!sel&&i==hoverIdx;
   if(sel||hov){
    using(var path=Nodi.Rounded(r.Width,r.Height,8))
    using(var b=new SolidBrush(sel?ActiveBg:HovBg)){
     e.Graphics.TranslateTransform(r.X,r.Y);
     e.Graphics.FillPath(b,path);
     e.Graphics.ResetTransform();
    }
   }
   TextRenderer.DrawText(e.Graphics,Entries[i].Label,rowFont,new Rectangle(r.X+12,r.Y,r.Width-48,r.Height),sel?Mint:RowFg,TextFormatFlags.Left|TextFormatFlags.VerticalCenter|TextFormatFlags.SingleLine);
   int cnt=CountOf!=null?CountOf(Entries[i].Key):0;
   var pillR=new Rectangle(r.Right-34,r.Y+(r.Height-18)/2,26,18);
   using(var path=Nodi.Rounded(pillR.Width,pillR.Height,10))
   using(var pb=new SolidBrush(sel?Color.FromArgb(40,159,226,206):PillBg)){
    e.Graphics.TranslateTransform(pillR.X,pillR.Y);
    e.Graphics.FillPath(pb,path);
    e.Graphics.ResetTransform();
   }
   TextRenderer.DrawText(e.Graphics,cnt.ToString(),countFont,pillR,sel?Mint:HeaderFg,TextFormatFlags.HorizontalCenter|TextFormatFlags.VerticalCenter|TextFormatFlags.SingleLine);
  }
 }
}

// IDM-style non-modal minimizeable 3-tab Download Progress Window
sealed class DownloadProgressForm : Form {
 readonly Nodi owner;
 readonly Download d;
 readonly System.Windows.Forms.Timer uiTimer=new System.Windows.Forms.Timer{Interval=250};
 readonly Panel[] tabPages=new Panel[3];
 readonly Button[] tabBtns=new Button[3];
 readonly Label urlVal=new Label(),statusVal=new Label(),sizeVal=new Label(),doneVal=new Label(),rateVal=new Label(),etaVal=new Label(),resumeVal=new Label();
 readonly Panel mainBar=new Panel(),detailsBox=new Panel(),segStrip=new Panel();
 readonly BufferedListView segList=new BufferedListView();
 readonly SoftButton detailsBtn,toggleBtn,cancelBtn;
 readonly CheckBox limitChk,autoCloseChk,openFileChk,openFolderChk;
 readonly SoftInput limitInput;
 readonly Font boldFont=new Font("Segoe UI Semibold",9.2f);
 readonly Font monoFont=new Font("Consolas",9f);
 int activeTab;
 bool expanded;
 bool completionHandled;

 static readonly Color BaseBg=Color.FromArgb(36,65,78);
 static readonly Color CardBg=BaseBg;
 static readonly Color TabActiveBg=Color.FromArgb(42,101,100);
 static readonly Color TabIdleBg=Color.FromArgb(50,84,98);
 static readonly Color BorderCol=Color.FromArgb(76,111,125);
 static readonly Color TextPrimary=Color.FromArgb(245,246,248);
 static readonly Color TextMuted=Color.FromArgb(199,220,228);
 static readonly Color Mint=Color.FromArgb(128,247,213);
 static readonly Color GreenBar=Color.FromArgb(54,211,169);
 static readonly Color Sky=Color.FromArgb(148,213,255);

 const int CollapsedClientH=296;
 const int ExpandedClientH=476;

 public DownloadProgressForm(Nodi parent,Download item,Icon winIcon){
  owner=parent;d=item;
  DoubleBuffered=true;
  AutoScaleMode=AutoScaleMode.Dpi;
  FormBorderStyle=FormBorderStyle.FixedSingle;
  MaximizeBox=false;
  MinimizeBox=true;
  ShowInTaskbar=true;
  StartPosition=FormStartPosition.CenterScreen;
  BackColor=BaseBg;
  ForeColor=TextPrimary;
  Font=new Font("Segoe UI",9f);
  Icon=winIcon;
  ClientSize=new Size(624,CollapsedClientH);
  KeyPreview=true;

  // Top 3-tab strip matching screenshot ("Download status" | "Speed Limiter" | "Options on completion")
  string[] titles={"Download status","Speed Limiter","Options on completion"};
  int tx=14;
  int[] tw={190,172,230};
  for(int i=0;i<3;i++){
   int idx=i;
   var b=new Button{
    Text=titles[i],FlatStyle=FlatStyle.Flat,Location=new Point(tx,12),Size=new Size(tw[i],27),
    Cursor=Cursors.Hand,TabStop=false
   };
   b.FlatAppearance.BorderColor=BorderCol;
   b.FlatAppearance.BorderSize=1;
   b.Click+=(s,e)=>SelectTab(idx);
   tabBtns[i]=b;
   Controls.Add(b);
   tx+=tw[i]+2;
  }

  // Bordered tab container box
  var card=new Panel{Location=new Point(14,38),Size=new Size(596,184),BackColor=CardBg};
  card.Paint+=(s,e)=>{
   using(var p=new Pen(BorderCol))e.Graphics.DrawRectangle(p,0,0,card.Width-1,card.Height-1);
  };
  Controls.Add(card);

  // --- TAB 0: Download status ---
  var p0=new Panel{Location=new Point(2,2),Size=new Size(592,180),BackColor=CardBg};
  urlVal.Location=new Point(12,8);urlVal.Size=new Size(568,19);urlVal.ForeColor=Mint;urlVal.AutoEllipsis=true;urlVal.Text=d.Url.AbsoluteUri;
  var tip=new ToolTip();tip.SetToolTip(urlVal,d.Url.AbsoluteUri);
  p0.Controls.Add(urlVal);

  string[] rowLabels={"Status","File size","Downloaded","Transfer rate","Time left","Resume capability"};
  Label[] rowVals={statusVal,sizeVal,doneVal,rateVal,etaVal,resumeVal};
  for(int r=0;r<rowLabels.Length;r++){
   int ry=30+r*23;
   var k=new Label{Text=rowLabels[r],Location=new Point(12,ry),Size=new Size(135,20),ForeColor=TextMuted};
   var v=rowVals[r];
   v.Location=new Point(154,ry);v.Size=new Size(424,20);
   v.ForeColor=r==0?Mint:TextPrimary;
   v.Font=r==0||r==5?boldFont:Font;
   v.AutoEllipsis=true;
   p0.Controls.Add(k);p0.Controls.Add(v);
  }
  tabPages[0]=p0;card.Controls.Add(p0);

  // --- TAB 1: Speed Limiter ---
  var p1=new Panel{Location=new Point(2,2),Size=new Size(592,180),BackColor=CardBg,Visible=false};
  limitChk=new CheckBox{
   Text="Use speed limiter for this download",Checked=d.SpeedLimit>0,
   Location=new Point(16,18),AutoSize=true,ForeColor=TextPrimary
  };
  var limLbl=new Label{Text="Maximum download speed (KB/sec):",Location=new Point(16,56),AutoSize=true,ForeColor=TextMuted};
  limitInput=new SoftInput(116,30){Location=new Point(254,50),Text=d.SpeedLimit>0?(d.SpeedLimit/1024).ToString():"1024",Font=Font};
  var applyLim=new SoftButton("Apply",true,ApplyCustomLimit){Location=new Point(380,50),Size=new Size(84,30)};
  limitChk.CheckedChanged+=(s,e)=>ApplyCustomLimit();

  var presetLbl=new Label{Text="Quick presets:",Location=new Point(16,102),AutoSize=true,ForeColor=TextMuted};
  int[] presetKb={256,512,1024,4096,0};
  string[] presetNames={"256 KB/s","512 KB/s","1 MB/s","4 MB/s","Unlimited"};
  for(int i=0;i<presetKb.Length;i++){
   int kb=presetKb[i];
   var pb=new SoftButton(presetNames[i],false,()=>{
    if(kb<=0){limitChk.Checked=false;d.SpeedLimit=0;}
    else{limitInput.Text=kb.ToString();limitChk.Checked=true;d.SpeedLimit=kb*1024;}
   }){Location=new Point(16+i*114,126),Size=new Size(106,30)};
   p1.Controls.Add(pb);
  }
  p1.Controls.AddRange(new Control[]{limitChk,limLbl,limitInput,applyLim,presetLbl});
  tabPages[1]=p1;card.Controls.Add(p1);

  // --- TAB 2: Options on completion ---
  var p2=new Panel{Location=new Point(2,2),Size=new Size(592,180),BackColor=CardBg,Visible=false};
  autoCloseChk=new CheckBox{
   Text="Close this progress window automatically when download completes",
   Checked=d.ClosePopupOnComplete,Location=new Point(16,20),AutoSize=true,ForeColor=TextPrimary
  };
  openFileChk=new CheckBox{
   Text="Open / launch downloaded file automatically on completion",
   Checked=d.OpenFileOnComplete,Location=new Point(16,54),AutoSize=true,ForeColor=TextPrimary
  };
  openFolderChk=new CheckBox{
   Text="Open destination folder in Explorer on completion",
   Checked=d.OpenFolderOnComplete,Location=new Point(16,88),AutoSize=true,ForeColor=TextPrimary
  };
  var destNote=new Label{
   Text="Save path: "+d.FileName,Location=new Point(16,130),Size=new Size(560,36),
   ForeColor=TextMuted,AutoEllipsis=true
  };
  autoCloseChk.CheckedChanged+=(s,e)=>d.ClosePopupOnComplete=autoCloseChk.Checked;
  openFileChk.CheckedChanged+=(s,e)=>d.OpenFileOnComplete=openFileChk.Checked;
  openFolderChk.CheckedChanged+=(s,e)=>d.OpenFolderOnComplete=openFolderChk.Checked;
  p2.Controls.AddRange(new Control[]{autoCloseChk,openFileChk,openFolderChk,destNote});
  tabPages[2]=p2;card.Controls.Add(p2);

  // Full-width green/mint progress bar (matching screenshot)
  mainBar.Location=new Point(14,230);
  mainBar.Size=new Size(596,18);
  mainBar.BackColor=Color.FromArgb(220,224,230);
  mainBar.Paint+=(s,e)=>{
   e.Graphics.SmoothingMode=SmoothingMode.None;
   using(var tb=new SolidBrush(Color.FromArgb(28,54,67)))e.Graphics.FillRectangle(tb,mainBar.ClientRectangle);
   double pct=GetPercent();
   int fw=(int)Math.Round((mainBar.Width-2)*pct/100.0);
   if(fw>0){
    using(var fb=new SolidBrush(d.Status=="Completed"?Mint:GreenBar))
     e.Graphics.FillRectangle(fb,1,1,fw,mainBar.Height-2);
   }
   using(var pen=new Pen(BorderCol))e.Graphics.DrawRectangle(pen,0,0,mainBar.Width-1,mainBar.Height-1);
  };
  Controls.Add(mainBar);

  // Bottom buttons: "Show details >>" on left; "Pause/Start" and "Cancel" on right
  detailsBtn=new SoftButton("Show details >>",false,ToggleDetails){Location=new Point(14,256),Size=new Size(134,30)};
  toggleBtn=new SoftButton("Pause",true,OnToggleAction){Location=new Point(412,256),Size=new Size(96,30)};
  cancelBtn=new SoftButton("Cancel",SoftBtnStyle.Secondary,OnCancelAction){Location=new Point(516,256),Size=new Size(94,30)};
  Controls.AddRange(new Control[]{detailsBtn,toggleBtn,cancelBtn});

  // Expandable live segment connections panel ("Show details >>")
  detailsBox.Location=new Point(14,296);
  detailsBox.Size=new Size(596,168);
  detailsBox.BackColor=CardBg;
  detailsBox.Visible=false;

  segStrip.Location=new Point(8,8);
  segStrip.Size=new Size(580,22);
  segStrip.BackColor=Color.FromArgb(29,56,69);
  segStrip.Paint+=(s,e)=>{
   long[] segStarts,segEnds,segDone;string[] _;
   d.GetSegmentSnapshot(out segStarts,out segEnds,out segDone,out _);
   int n=segDone!=null&&segDone.Length>0?segDone.Length:1;
   int gap=2;
   int avail=segStrip.Width-8-gap*(n-1);
   int sw=Math.Max(6,avail/n);
   for(int i=0;i<n;i++){
    var sr=new Rectangle(4+i*(sw+gap),4,i==n-1?Math.Max(6,segStrip.Width-8-i*(sw+gap)):sw,14);
    using(var tb=new SolidBrush(Color.FromArgb(47,80,93)))e.Graphics.FillRectangle(tb,sr);
    long cap=(segStarts!=null&&segEnds!=null&&i<segStarts.Length&&i<segEnds.Length)?Math.Max(1,segEnds[i]-segStarts[i]+1):Math.Max(1,d.Total/Math.Max(1,n));
    long dn=segDone!=null&&i<segDone.Length?segDone[i]:d.Done;
    int fw=(int)Math.Min(sr.Width,sr.Width*dn/cap);
    if(fw>0){
     using(var fb=new SolidBrush(d.Status=="Completed"?GreenBar:Sky))
      e.Graphics.FillRectangle(fb,sr.X,sr.Y,fw,sr.Height);
    }
   }
  };
  detailsBox.Controls.Add(segStrip);

  segList.Location=new Point(8,34);
  segList.Size=new Size(580,126);
  segList.View=View.Details;
  segList.FullRowSelect=true;
  segList.GridLines=false;
  segList.HeaderStyle=ColumnHeaderStyle.Nonclickable;
  segList.BorderStyle=BorderStyle.FixedSingle;
  segList.BackColor=Color.FromArgb(38,68,81);
  segList.ForeColor=TextPrimary;
  segList.Font=monoFont;
  segList.Columns.Add("N",46);
  segList.Columns.Add("Downloaded",160);
  segList.Columns.Add("Info / Status",350);
  detailsBox.Controls.Add(segList);
  Controls.Add(detailsBox);

  SelectTab(0);
  uiTimer.Tick+=(s,e)=>RefreshView();
  RefreshView();

  KeyDown+=(s,e)=>{if(e.KeyCode==Keys.Escape)Close();};
  FormClosed+=(s,e)=>{
   uiTimer.Stop();uiTimer.Dispose();
   boldFont.Dispose();monoFont.Dispose();
  };
 }

 void ApplyCustomLimit(){
  if(!limitChk.Checked){d.SpeedLimit=0;return;}
  int kb;
  if(int.TryParse(limitInput.Text.Trim(),out kb)&&kb>0){
   d.SpeedLimit=Math.Min(102400,kb)*1024;
  }
 }

 void ToggleDetails(){
  expanded=!expanded;
  detailsBox.Visible=expanded;
  detailsBtn.Text=expanded?"<< Hide details":"Show details >>";
  ClientSize=new Size(624,expanded?ExpandedClientH:CollapsedClientH);
 }

 void SelectTab(int index){
  activeTab=index;
  for(int i=0;i<3;i++){
   tabPages[i].Visible=(i==index);
   tabBtns[i].BackColor=(i==index)?TabActiveBg:TabIdleBg;
   tabBtns[i].ForeColor=(i==index)?Mint:TextMuted;
   tabBtns[i].Font=(i==index)?boldFont:Font;
  }
 }

 void OnToggleAction(){
  if(d.Status=="Completed"){
   if(File.Exists(d.FileName))Process.Start(d.FileName);
   return;
  }
  if(d.Running)owner.PauseFromPopup(d);
  else owner.StartFromPopup(d);
  RefreshView();
 }

 void OnCancelAction(){
  if(d.Status=="Completed"){Close();return;}
  owner.CancelFromPopup(d,this);
 }

 double GetPercent(){
  if(d.Status=="Completed")return 100.0;
  if(d.Total>100)return Math.Max(0.0,Math.Min(100.0,100.0*d.Done/Math.Max(1,d.Total)));
  if(d.Percent>=0)return d.Percent;
  return 0.0;
 }

 static string FormatBytesDetailed(long bytes){
  if(bytes<0)return "Unknown";
  if(bytes>=1073741824)return (bytes/1073741824.0).ToString("0.000")+" GB";
  if(bytes>=1048576)return (bytes/1048576.0).ToString("0.000")+" MB";
  return (bytes/1024.0).ToString("0.00")+" KB";
 }

 static string FormatSpeed(long bps){
  if(bps<=0)return "0 KB/sec";
  if(bps>=1048576)return (bps/1048576.0).ToString("0.000")+" MB/sec";
  return (bps/1024.0).ToString("0.0")+" KB/sec";
 }

 static string FormatEta(long remainingBytes,long rateBps){
  if(rateBps<=0||remainingBytes<=0)return "—";
  long sec=Math.Max(1,remainingBytes/rateBps);
  if(sec<60)return sec+" sec";
  if(sec<3600)return (sec/60)+" min "+(sec%60)+" sec";
  return (sec/3600)+" hr "+((sec%3600)/60)+" min";
 }

 public void RefreshView(){
  if(IsDisposed)return;
  string fname=Path.GetFileName(d.FileName);
  double pct=GetPercent();
  if(d.Status=="Completed")Text="100% "+fname;
  else if(d.Running)Text=((int)Math.Floor(pct))+"% "+fname;
  else Text=d.Status+" · "+fname;

  if(urlVal.Text!=d.Url.AbsoluteUri)urlVal.Text=d.Url.AbsoluteUri;
  string liveStatus=d.Running?(d.Rate>0?"Receiving data...":d.Status):(d.Status=="Paused"?"Pause":d.Status);
  statusVal.Text=liveStatus;
  statusVal.ForeColor=d.Status=="Completed"?Mint:(d.Status.StartsWith("Paused")||d.Status=="Pause"?Color.FromArgb(245,185,96):Mint);

  sizeVal.Text=d.Total>100?FormatBytesDetailed(d.Total):(d.Status=="Completed"&&d.Done>0?FormatBytesDetailed(d.Done):"Unknown");
  doneVal.Text=d.Total>100
   ?(FormatBytesDetailed(d.Done)+" ( "+pct.ToString("0.00")+" % )")
   :(d.Done>100?FormatBytesDetailed(d.Done):(pct.ToString("0.0")+" %"));
  rateVal.Text=d.Running?FormatSpeed(d.Rate):"—";
  etaVal.Text=(d.Running&&d.Total>d.Done&&d.Total>100)?FormatEta(d.Total-d.Done,d.Rate):"—";
  resumeVal.Text=d.CanResume?"Yes":"No";
  resumeVal.ForeColor=d.CanResume?Mint:Color.FromArgb(245,185,96);

  if(d.Status=="Completed"){
   toggleBtn.Text="Open File";
   cancelBtn.Text="Close";
   if(!completionHandled){
    completionHandled=true;
    if(d.OpenFileOnComplete&&File.Exists(d.FileName)&&!Download.IsExecutablePath(d.FileName)){
     try{Process.Start(d.FileName);}catch{}
    }else if(d.OpenFileOnComplete&&File.Exists(d.FileName)&&Download.IsExecutablePath(d.FileName)){
     string dir=Path.GetDirectoryName(d.FileName);
     if(Directory.Exists(dir))try{Process.Start(dir);}catch{}
    }
    if(d.OpenFolderOnComplete){
     string dir=Path.GetDirectoryName(d.FileName);
     if(Directory.Exists(dir))try{Process.Start(dir);}catch{}
    }
    if(d.ClosePopupOnComplete){BeginInvoke(new Action(Close));return;}
   }
  }else{
   toggleBtn.Text=d.Running?"Pause":"Start";
   cancelBtn.Text="Cancel";
  }

  mainBar.Invalidate();
  if(expanded){
   segStrip.Invalidate();
   long[] s1,s2,sd;string[] st;
   d.GetSegmentSnapshot(out s1,out s2,out sd,out st);
   int count=(sd!=null&&sd.Length>0)?sd.Length:1;
   segList.BeginUpdate();
   while(segList.Items.Count<count){
    int idx=segList.Items.Count+1;
    segList.Items.Add(new ListViewItem(new[]{idx.ToString(),"0 KB","Waiting"}));
   }
   while(segList.Items.Count>count)segList.Items.RemoveAt(segList.Items.Count-1);
   for(int i=0;i<count;i++){
    long bytes=(sd!=null&&i<sd.Length)?sd[i]:d.Done;
    string info=(st!=null&&i<st.Length&&!String.IsNullOrEmpty(st[i]))?st[i]:liveStatus;
    if(d.Status=="Completed")info="Completed";
    else if(d.Paused&&!d.Running)info="Paused";
    var row=segList.Items[i];
    string bText=FormatBytesDetailed(bytes);
    if(row.SubItems[1].Text!=bText)row.SubItems[1].Text=bText;
    if(row.SubItems[2].Text!=info)row.SubItems[2].Text=info;
   }
   segList.EndUpdate();
  }
  // Stop 250ms polling whenever download is idle/paused/completed/failed; run ONLY while actively transferring!
  if(d.Running){if(!uiTimer.Enabled)uiTimer.Start();}
  else{if(uiTimer.Enabled)uiTimer.Stop();}
 }
}

class Nodi : Form {
 readonly BufferedListView list=new BufferedListView();
 readonly CategorySidebar sidebar=new CategorySidebar();
 readonly List<Download> downloads=new List<Download>();
 readonly Dictionary<Download,DownloadProgressForm> progressForms=new Dictionary<Download,DownloadProgressForm>();
 AppSettings settings=AppSettings.Load();
 NodiAccount account=NodiAccount.Load();
 readonly Color baseBg=Color.FromArgb(36,65,78);
 readonly Color surfaceBg=Color.FromArgb(247,251,252);
 readonly Color dialogBg=Color.FromArgb(47,78,91);
 readonly Color borderCol=Color.FromArgb(71,103,115);
 readonly Color rowDivider=Color.FromArgb(219,232,235);
 readonly Color textPrimary=Color.FromArgb(245,246,248);
 readonly Color textSecondary=Color.FromArgb(195,218,225);
 readonly Color mintAccent=Color.FromArgb(128,247,213);
 readonly Color skyAccent=Color.FromArgb(148,213,255);
 readonly Color greenComplete=Color.FromArgb(9,113,88);
 readonly Color queueInk=Color.FromArgb(26,55,69),queueMuted=Color.FromArgb(66,95,108),queueActive=Color.FromArgb(10,102,156);
 readonly string records=Path.Combine(Shared.Inbox,"..","Queue");
 readonly FileSystemWatcher watcher=new FileSystemWatcher();
 readonly SoftSelect limit=new SoftSelect();
 readonly SoftInput search=new SoftInput(152,26);
 readonly Label emptyHint=new Label();
 readonly Label statusLeft=new Label();
 readonly PictureBox logoBox=new PictureBox();
 readonly BridgeBadge bridgeBadge=new BridgeBadge();
 BrowserBridge localBridge;
 bool bridgeReady;
 bool formShown;

 void StartBridge(){
  if(bridgeReady)return;
  try{
   localBridge=new BrowserBridge((BridgeDownloadRequest req)=>{
    if(IsDisposed||closing||!IsHandleCreated)return false;
    BeginInvoke(new Action(()=>AddFromBridge(req)));
    return true;
   });
   localBridge.Start();
   bridgeReady=true;
  }catch(System.Net.Sockets.SocketException){bridgeReady=false;}
  UpdateBridgeBadge();
 }

 readonly System.Windows.Forms.Timer timer=new System.Windows.Forms.Timer();
 readonly System.Windows.Forms.Timer waveTimer=new System.Windows.Forms.Timer();
 readonly System.Windows.Forms.Timer fadeTimer=new System.Windows.Forms.Timer();
 readonly System.Windows.Forms.Timer updateTimer=new System.Windows.Forms.Timer{Interval=7200000};
 readonly NodiWaveIcon waveIcons=new NodiWaveIcon();
 readonly NotifyIcon trayIcon=new NotifyIcon();
 readonly ContextMenuStrip trayMenu=new ContextMenuStrip();
 readonly ContextMenuStrip rowMenu=new ContextMenuStrip();
 readonly MenuStrip menuStrip=new MenuStrip();
 readonly Font headerFont=new Font("Segoe UI",9f);
 readonly Font badgeFont=new Font("Segoe UI Semibold",7.5f);
 readonly Font statusFont=new Font("Segoe UI Semibold",8.5f);
 readonly Font pctFont=new Font("Segoe UI",8.5f);
 readonly Font statusBarFont=new Font("Segoe UI",8.5f);
 ToolIconButton resumeBtn,pauseBtn,stopAllBtn,openBtn,deleteBtn;
 Bitmap idleLogoBmp;
 int waveFrame;
 bool waveWasActive;
 bool closing,realExit,shownTrayHint;

 public static GraphicsPath Rounded(int w,int h,int r){
  int d=Math.Min(r,Math.Min(w,h));
  var shape=new GraphicsPath();
  shape.AddArc(0,0,d,d,180,90);
  shape.AddArc(w-d,0,d,d,270,90);
  shape.AddArc(w-d,h-d,d,d,0,90);
  shape.AddArc(0,h-d,d,d,90,90);
  shape.CloseFigure();
  return shape;
 }

 // Zero-idle-CPU wave controller: waveTimer runs ONLY while downloads are actively running!
 void SyncWaveState(){
  if(IsDisposed)return;
  bool active=downloads.Exists(d=>d.Running);
  if(active){
   if(!waveTimer.Enabled)waveTimer.Start();
   waveWasActive=true;
  }else{
   if(waveTimer.Enabled)waveTimer.Stop();
   if(waveWasActive){
    waveWasActive=false;
    Icon=waveIcons.GetTaskbarFrame(0,false);
    trayIcon.Icon=waveIcons.GetTrayFrame(0,false);
    if(logoBox.Image!=null&&logoBox.Image!=idleLogoBmp)logoBox.Image.Dispose();
    logoBox.Image=idleLogoBmp;
   }
  }
 }

 bool AskSoft(string title,string message,bool confirm){
  using(var dlg=new Form{Text=title,Size=new Size(420,185),FormBorderStyle=FormBorderStyle.FixedDialog,MaximizeBox=false,MinimizeBox=false,BackColor=dialogBg,ForeColor=textPrimary,StartPosition=FormStartPosition.CenterParent,Font=Font,Icon=waveIcons.GetTaskbarFrame(0,false)}){
   var root=new Panel{Dock=DockStyle.Fill,Padding=new Padding(18)};
   var lbl=new Label{Text=message,Dock=DockStyle.Fill,ForeColor=textPrimary,Font=Font};
   var bar=new FlowLayoutPanel{Dock=DockStyle.Bottom,Height=40,FlowDirection=FlowDirection.RightToLeft,WrapContents=false};
   bool yes=false;
   var ok=new SoftButton(confirm?"Confirm":"OK",true,()=>{yes=true;dlg.Close();}){Width=94,Height=32};
   bar.Controls.Add(ok);
   if(confirm){
    var no=new SoftButton("Cancel",false,()=>dlg.Close()){Width=88,Height=32,Margin=new Padding(0,0,8,0)};
    bar.Controls.Add(no);
   }
   dlg.KeyPreview=true;
   dlg.KeyDown+=(s,e)=>{if(e.KeyCode==Keys.Escape)dlg.Close();if(e.KeyCode==Keys.Enter){yes=true;dlg.Close();}};
   root.Controls.Add(lbl);root.Controls.Add(bar);dlg.Controls.Add(root);
   dlg.ShowDialog(this);
   return yes;
  }
 }

 void ShowAddUrlDialog(){
  using(var dlg=new Form{Text="Add New Download",Size=new Size(480,248),FormBorderStyle=FormBorderStyle.FixedDialog,MaximizeBox=false,MinimizeBox=false,BackColor=dialogBg,ForeColor=textPrimary,StartPosition=FormStartPosition.CenterParent,Font=Font,Icon=waveIcons.GetTaskbarFrame(0,false),KeyPreview=true}){
   var root=new Panel{Dock=DockStyle.Fill,Padding=new Padding(16)};
   var urlLbl=new Label{Text="Download URL (HTTPS)",ForeColor=textSecondary,Location=new Point(16,14),AutoSize=true,Font=statusBarFont};
   var urlBox=new SoftInput(430,32){Location=new Point(16,34),Font=Font};
   try{
    string clip=Clipboard.GetText();
    if(!String.IsNullOrEmpty(clip)&&clip.Trim().StartsWith("https://",StringComparison.OrdinalIgnoreCase))urlBox.Text=clip.Trim();
   }catch{}
   var catLbl=new Label{Text="Category",ForeColor=textSecondary,Location=new Point(16,78),AutoSize=true,Font=statusBarFont};
   var catBox=new SoftSelect{Location=new Point(16,98),Width=210,Font=Font};
   catBox.Items.AddRange(new object[]{"Auto","Videos","Audio","Documents","Archives","Programs","Images","Other"});
   catBox.SelectedIndex=0;
   var bar=new FlowLayoutPanel{Dock=DockStyle.Bottom,Height=40,FlowDirection=FlowDirection.RightToLeft,WrapContents=false};
   Action submit=()=>{
    string chosen=catBox.SelectedIndex>0?catBox.SelectedItem.ToString():null;
    if(Add(urlBox.Text,chosen))dlg.Close();
   };
   var startBtn=new SoftButton("Start Download",SoftBtnStyle.Primary,submit){Width=132,Height=32};
   var cancel=new SoftButton("Cancel",SoftBtnStyle.Secondary,()=>dlg.Close()){Width=88,Height=32,Margin=new Padding(0,0,8,0)};
   bar.Controls.Add(startBtn);bar.Controls.Add(cancel);
   dlg.KeyDown+=(s,e)=>{if(e.KeyCode==Keys.Escape)dlg.Close();if(e.KeyCode==Keys.Enter){e.SuppressKeyPress=true;submit();}};
   root.Controls.AddRange(new Control[]{urlLbl,urlBox,catLbl,catBox,bar});
   dlg.Controls.Add(root);
   dlg.ShowDialog(this);
  }
 }

 void ShowSettingsDialog(){
  using(var dlg=new Form{Text="Settings · NodiDM",Size=new Size(512,462),FormBorderStyle=FormBorderStyle.FixedDialog,MaximizeBox=false,MinimizeBox=false,BackColor=dialogBg,ForeColor=textPrimary,StartPosition=FormStartPosition.CenterParent,Font=Font,Icon=waveIcons.GetTaskbarFrame(0,false),KeyPreview=true}){
   var root=new Panel{Dock=DockStyle.Fill,Padding=new Padding(16)};
   var fLbl=new Label{Text="Default download folder",ForeColor=textSecondary,Location=new Point(16,14),AutoSize=true,Font=statusBarFont};
   var fBox=new SoftInput(362,32){Text=settings.DownloadFolder,Location=new Point(16,34),Font=Font};
   var browseBtn=new SoftButton("Browse",SoftBtnStyle.Secondary,()=>{
    using(var fb=new FolderBrowserDialog{SelectedPath=fBox.Text}){
     if(fb.ShowDialog(dlg)==DialogResult.OK)fBox.Text=fb.SelectedPath;
    }
   }){Location=new Point(386,34),Width=88,Height=32};

   var cLbl=new Label{Text="Max concurrent downloads (1–5)",ForeColor=textSecondary,Location=new Point(16,76),AutoSize=true,Font=statusBarFont};
   var cBox=new SoftSelect{Location=new Point(16,96),Width=220,Font=Font};
   cBox.Items.AddRange(new object[]{"1","2","3","4","5"});
   cBox.SelectedIndex=Math.Max(0,Math.Min(4,settings.MaxConcurrent-1));

   var sLbl=new Label{Text="Default speed limit",ForeColor=textSecondary,Location=new Point(250,76),AutoSize=true,Font=statusBarFont};
   var sBox=new SoftSelect{Location=new Point(250,96),Width=224,Font=Font};
   sBox.Items.AddRange(new object[]{"Unlimited","256 KB/s","1 MB/s","4 MB/s"});
   sBox.SelectedIndex=Math.Max(0,Math.Min(3,settings.SpeedLimitIndex));

   var popupChk=new CheckBox{Text="Show 3-tab download progress window automatically",Checked=settings.ShowProgressPopup,Location=new Point(16,136),AutoSize=true,ForeColor=textPrimary};
   var closePopChk=new CheckBox{Text="Close progress window automatically on completion",Checked=settings.AutoClosePopupOnComplete,Location=new Point(16,162),AutoSize=true,ForeColor=textPrimary};
   var trayChk=new CheckBox{Text="Minimize to system tray when closing window",Checked=settings.MinimizeToTray,Location=new Point(16,188),AutoSize=true,ForeColor=textPrimary};
   var updChk=new CheckBox{Text="Automatically check for updates",Checked=settings.AutoCheckUpdates,Location=new Point(16,214),AutoSize=true,ForeColor=textPrimary};

   var bLbl=new Label{Text="Browser Extension Bridge (8-Segment Accelerated)",ForeColor=mintAccent,Location=new Point(16,248),AutoSize=true,Font=statusFont};
   var bInfo=new Label{Text="Local connection · 127.0.0.1:17891–17893 (Chrome / Edge / Firefox)",ForeColor=textSecondary,Location=new Point(16,270),Size=new Size(458,20),AutoEllipsis=true,Font=statusBarFont};
   var regChrome=new SoftButton("Check Chrome / Edge",SoftBtnStyle.Secondary,()=>{
    try{
     StartBridge();
     AskSoft("Browser Bridge",bridgeReady?"NodiDM is ready on 127.0.0.1:"+localBridge.Port+".":"The local port is busy. Close the other instance and retry.",false);
    }catch(Exception ex){AskSoft("Browser Bridge",ex.Message,false);}
   }){Location=new Point(16,296),Width=152,Height=32};
   var regFx=new SoftButton("Check Firefox",SoftBtnStyle.Secondary,()=>{
    StartBridge();
    AskSoft("Browser Bridge",bridgeReady?"Firefox can connect to NodiDM.":"The local port is busy.",false);
   }){Location=new Point(176,296),Width=142,Height=32};

   var bar=new FlowLayoutPanel{Dock=DockStyle.Bottom,Height=40,FlowDirection=FlowDirection.RightToLeft,WrapContents=false};
   var saveBtn=new SoftButton("Save",SoftBtnStyle.Primary,()=>{
    if(!String.IsNullOrWhiteSpace(fBox.Text)){
     settings.DownloadFolder=fBox.Text.Trim();
     Directory.CreateDirectory(settings.DownloadFolder);
    }
    settings.MaxConcurrent=cBox.SelectedIndex+1;
    settings.SpeedLimitIndex=sBox.SelectedIndex;
    settings.ShowProgressPopup=popupChk.Checked;
    settings.AutoClosePopupOnComplete=closePopChk.Checked;
    settings.MinimizeToTray=trayChk.Checked;
    settings.AutoCheckUpdates=updChk.Checked;
    updateTimer.Enabled=settings.AutoCheckUpdates;
    settings.Save();
    limit.SelectedIndex=settings.SpeedLimitIndex;
    UpdateStatusBar();
    dlg.Close();
   }){Width=96,Height=32};
   var cancelBtn=new SoftButton("Cancel",SoftBtnStyle.Secondary,()=>dlg.Close()){Width=88,Height=32,Margin=new Padding(0,0,8,0)};
   bar.Controls.Add(saveBtn);bar.Controls.Add(cancelBtn);

   dlg.KeyDown+=(s,e)=>{if(e.KeyCode==Keys.Escape)dlg.Close();};
   root.Controls.AddRange(new Control[]{fLbl,fBox,browseBtn,cLbl,cBox,sLbl,sBox,popupChk,closePopChk,trayChk,updChk,bLbl,bInfo,regChrome,regFx,bar});
   dlg.Controls.Add(root);
   dlg.ShowDialog(this);
  }
 }

 void ShowAccountDialog(){
  using(var dlg=new Form{Text="Nodi Account · User Connect",Size=new Size(448,340),FormBorderStyle=FormBorderStyle.FixedDialog,MaximizeBox=false,MinimizeBox=false,BackColor=dialogBg,ForeColor=textPrimary,StartPosition=FormStartPosition.CenterParent,Font=Font,Icon=waveIcons.GetTaskbarFrame(0,false),KeyPreview=true}){
   var root=new Panel{Dock=DockStyle.Fill,Padding=new Padding(16)};
   if(account.IsSignedIn){
    var head=new Label{Text="Connected Account",ForeColor=mintAccent,Font=new Font("Segoe UI Semibold",12f),Location=new Point(16,14),AutoSize=true};
    var info=new Label{
     Text="Email: "+account.Email+"\nMode: "+account.Mode+"\nConnected: "+account.ConnectedAt+"\n\nYour session is encrypted locally with Windows DPAPI.",
     ForeColor=textPrimary,Location=new Point(16,50),Size=new Size(396,120)
    };
    var bar=new FlowLayoutPanel{Dock=DockStyle.Bottom,Height=40,FlowDirection=FlowDirection.RightToLeft,WrapContents=false};
    var closeBtn=new SoftButton("Close",SoftBtnStyle.Secondary,()=>dlg.Close()){Width=88,Height=32};
    var signOutBtn=new SoftButton("Sign Out",SoftBtnStyle.Danger,()=>{
     account.SignOut();
     UpdateBridgeBadge();
     dlg.Close();
    }){Width=100,Height=32,Margin=new Padding(0,0,8,0)};
    bar.Controls.Add(closeBtn);bar.Controls.Add(signOutBtn);
    dlg.FormClosed+=(s,e)=>head.Font.Dispose();
    root.Controls.AddRange(new Control[]{head,info,bar});
   }else{
    var head=new Label{Text="Sign in to Nodi Account",ForeColor=mintAccent,Font=new Font("Segoe UI Semibold",12f),Location=new Point(16,12),AutoSize=true};
    bool hasKey=!String.IsNullOrEmpty(NodiAccount.ReadLocalApiKey());
    var sub=new Label{Text=hasKey?"Sign in or create an account to connect with Nodi Cloud.":"Sign in to connect your Nodi profile (DPAPI-encrypted local session).",ForeColor=textSecondary,Location=new Point(16,38),Size=new Size(396,32),Font=statusBarFont};
    var emLbl=new Label{Text="Email address",ForeColor=textSecondary,Location=new Point(16,78),AutoSize=true,Font=statusBarFont};
    var emBox=new SoftInput(396,32){Location=new Point(16,98),Font=Font};
    var pwLbl=new Label{Text="Password (min 6 characters)",ForeColor=textSecondary,Location=new Point(16,140),AutoSize=true,Font=statusBarFont};
    var pwBox=new SoftInput(396,32,true){Location=new Point(16,160),Font=Font};
    var errLbl=new Label{Text="",ForeColor=Color.FromArgb(242,138,138),Location=new Point(16,200),Size=new Size(396,22),Font=statusBarFont};

    var bar=new FlowLayoutPanel{Dock=DockStyle.Bottom,Height=40,FlowDirection=FlowDirection.RightToLeft,WrapContents=false};
    SoftButton signInBtn=null,createBtn=null;
    Action<bool> doAuth=async register=>{
     if(dlg.IsDisposed)return;
     errLbl.Text="Connecting…";
     if(signInBtn!=null)signInBtn.Enabled=false;
     if(createBtn!=null)createBtn.Enabled=false;
     try{
      var res=await Task.Run(()=>NodiAccount.Authenticate(emBox.Text,pwBox.Text,register));
      account=res;
      UpdateBridgeBadge();
      if(!dlg.IsDisposed)dlg.Close();
     }catch(Exception ex){
      if(!dlg.IsDisposed){
       errLbl.Text=ex.Message;
       if(signInBtn!=null)signInBtn.Enabled=true;
       if(createBtn!=null)createBtn.Enabled=true;
      }
     }
    };
    signInBtn=new SoftButton("Sign In",SoftBtnStyle.Primary,()=>doAuth(false)){Width=96,Height=32};
    createBtn=new SoftButton("Create Account",SoftBtnStyle.Secondary,()=>doAuth(true)){Width=124,Height=32,Margin=new Padding(0,0,8,0)};
    var cancelBtn=new SoftButton("Cancel",SoftBtnStyle.Secondary,()=>dlg.Close()){Width=82,Height=32,Margin=new Padding(0,0,8,0)};
    bar.Controls.Add(signInBtn);bar.Controls.Add(createBtn);bar.Controls.Add(cancelBtn);
    dlg.FormClosed+=(s,e)=>head.Font.Dispose();
    dlg.KeyDown+=(s,e)=>{if(e.KeyCode==Keys.Enter){e.SuppressKeyPress=true;doAuth(false);}};
    root.Controls.AddRange(new Control[]{head,sub,emLbl,emBox,pwLbl,pwBox,errLbl,bar});
   }
   dlg.KeyDown+=(s,e)=>{if(e.KeyCode==Keys.Escape)dlg.Close();};
   dlg.Controls.Add(root);
   dlg.ShowDialog(this);
  }
 }

 void ShowDetailsDialog(Download d){
  if(d==null||IsDisposed||closing)return;
  DownloadProgressForm existing;
  if(progressForms.TryGetValue(d,out existing)&&existing!=null&&!existing.IsDisposed){
   if(existing.WindowState==FormWindowState.Minimized)existing.WindowState=FormWindowState.Normal;
   existing.BringToFront();
   existing.Activate();
   return;
  }
  var win=new DownloadProgressForm(this,d,waveIcons.GetTaskbarFrame(0,false));
  progressForms[d]=win;
  win.FormClosed+=(s,e)=>{progressForms.Remove(d);};
  var area=Screen.FromControl(this).WorkingArea;
  int offset=(progressForms.Count-1)*32;
  win.StartPosition=FormStartPosition.Manual;
  win.Location=new Point(area.Left+Math.Max(0,Math.Min(area.Width-win.Width,(area.Width-win.Width)/2+offset)),
   area.Top+Math.Max(0,Math.Min(area.Height-win.Height,(area.Height-win.Height)/3+offset)));
  win.Show();
 }

 internal void PauseFromPopup(Download d){PauseItem(d);}
 internal void StartFromPopup(Download d){if(d!=null&&!d.Running&&d.Status!="Completed")Start(d);}
 internal void CancelFromPopup(Download d,Form popup){
  if(d==null)return;
  PauseItem(d);
  if(popup!=null&&!popup.IsDisposed)popup.Close();
  RefreshQueue();
 }

 Panel MakeSep(){
  return new Panel{Size=new Size(1,34),BackColor=borderCol,Margin=new Padding(6,9,6,0)};
 }

 void UpdateBridgeBadge(){
  if(account.IsSignedIn){
   bridgeBadge.StatusText=account.Email;
   bridgeBadge.Connected=true;
  }else{
   bridgeBadge.StatusText=bridgeReady?"Bridge: Ready":"Bridge: Offline";
   bridgeBadge.Connected=bridgeReady;
  }
  bridgeBadge.Invalidate();
 }

 void BuildMenuBar(){
  menuStrip.Renderer=new ToolStripProfessionalRenderer(new SoftDarkMenuColors());
  menuStrip.BackColor=baseBg;
  menuStrip.ForeColor=textPrimary;
  menuStrip.Padding=new Padding(8,2,0,2);

  var mTasks=new ToolStripMenuItem("Tasks"){ForeColor=textPrimary};
  mTasks.DropDownItems.Add("Add URL...",null,(s,e)=>ShowAddUrlDialog());
  mTasks.DropDownItems.Add(new ToolStripSeparator());
  mTasks.DropDownItems.Add("Select All    Ctrl+A",null,(s,e)=>SelectVisible());
  mTasks.DropDownItems.Add("Restart selected...",null,(s,e)=>RestartSelected());
  mTasks.DropDownItems.Add("Resume",null,(s,e)=>ResumeSelected());
  mTasks.DropDownItems.Add("Pause",null,(s,e)=>PauseSelected());
  mTasks.DropDownItems.Add("Stop All",null,(s,e)=>PauseAll());
  mTasks.DropDownItems.Add(new ToolStripSeparator());
  mTasks.DropDownItems.Add("Exit",null,(s,e)=>{realExit=true;Close();});

  var mFile=new ToolStripMenuItem("File"){ForeColor=textPrimary};
  mFile.DropDownItems.Add("Open File",null,(s,e)=>{var d=Selected();if(d!=null&&d.Status=="Completed"&&File.Exists(d.FileName))Process.Start(d.FileName);});
  mFile.DropDownItems.Add("Open Folder",null,(s,e)=>Process.Start(settings.DownloadFolder));
  mFile.DropDownItems.Add("Download Progress...",null,(s,e)=>ShowDetailsDialog(Selected()));
  mFile.DropDownItems.Add(new ToolStripSeparator());
  mFile.DropDownItems.Add("Remove",null,(s,e)=>RemoveSelected());

  var mDownloads=new ToolStripMenuItem("Downloads"){ForeColor=textPrimary};
  var mLimit=new ToolStripMenuItem("Speed Limit"){ForeColor=textPrimary};
  string[] lims={"Unlimited","256 KB/s","1 MB/s","4 MB/s"};
  for(int i=0;i<lims.Length;i++){
   int idx=i;
   mLimit.DropDownItems.Add(lims[i],null,(s,e)=>{limit.SelectedIndex=idx;settings.SpeedLimitIndex=idx;settings.Save();});
  }
  mDownloads.DropDownItems.Add(mLimit);
  mDownloads.DropDownItems.Add("Check for Updates...",null,(s,e)=>CheckUpdates(true));
  mDownloads.DropDownItems.Add("Clear Completed",null,(s,e)=>{
   if(!AskSoft("Clear Completed","Remove all completed entries from the list? (Files on disk are kept.)",true))return;
   foreach(var item in downloads.FindAll(d=>d.Status=="Completed"))Remove(item);
  });

  var mAccount=new ToolStripMenuItem("Account"){ForeColor=textPrimary};
  mAccount.DropDownItems.Add("User Login / Connect...",null,(s,e)=>ShowAccountDialog());
  mAccount.DropDownItems.Add("Sync Status",null,(s,e)=>AskSoft("Account Status",account.IsSignedIn?("Connected as "+account.Email+" ("+account.Mode+")"):"Not signed in. Click Account -> User Login / Connect.",false));
  mAccount.DropDownItems.Add("Sign Out",null,(s,e)=>{account.SignOut();UpdateBridgeBadge();});

  var mSettings=new ToolStripMenuItem("Settings"){ForeColor=textPrimary};
  mSettings.DropDownItems.Add("Preferences...",null,(s,e)=>ShowSettingsDialog());
  mSettings.DropDownItems.Add("Browser Extension Bridge",null,(s,e)=>ShowSettingsDialog());

  var mHelp=new ToolStripMenuItem("Help"){ForeColor=textPrimary};
  mHelp.DropDownItems.Add("Privacy Policy && User Guide",null,(s,e)=>Process.Start(Shared.PrivacyUrl));
  mHelp.DropDownItems.Add("About NodiDM",null,(s,e)=>About());

  foreach(var top in new[]{mTasks,mFile,mDownloads,mAccount,mSettings,mHelp}){
   foreach(ToolStripItem sub in top.DropDownItems)sub.ForeColor=textPrimary;
   menuStrip.Items.Add(top);
  }
  MainMenuStrip=menuStrip;
 }

 Nodi(){
  Shared.ConfigureNetwork();
  DoubleBuffered=true;
  AutoScaleMode=AutoScaleMode.Dpi;
  Text="NodiDM  ·  "+Shared.Version;
  BackColor=baseBg;
  ForeColor=textPrimary;
  Font=new Font("Segoe UI",9.5f);
  Icon=waveIcons.GetTaskbarFrame(0,false);
  WindowState=FormWindowState.Normal;
  Size=new Size(920,565);
  Shown+=(s,e)=>{if(WindowState==FormWindowState.Maximized)WindowState=FormWindowState.Normal;};
  MinimumSize=new Size(840,490);
  StartPosition=FormStartPosition.CenterScreen;
  Opacity=0;
  Directory.CreateDirectory(settings.DownloadFolder);
  Directory.CreateDirectory(Shared.Inbox);
  Directory.CreateDirectory(records);

  BuildMenuBar();

  var toolbarHost=new Panel{Dock=DockStyle.Top,Height=54,BackColor=baseBg,Padding=new Padding(8,4,10,4)};
  toolbarHost.Paint+=(s,e)=>{
   using(var p=new Pen(borderCol))e.Graphics.DrawLine(p,0,toolbarHost.Height-1,toolbarHost.Width,toolbarHost.Height-1);
  };
  var leftTools=new FlowLayoutPanel{Dock=DockStyle.Left,AutoSize=true,FlowDirection=FlowDirection.LeftToRight,WrapContents=false,BackColor=baseBg};
  idleLogoBmp=NodiWaveIcon.RenderWaveBitmap(32,0f,false);
  logoBox.Size=new Size(32,32);
  logoBox.SizeMode=PictureBoxSizeMode.Zoom;
  logoBox.Margin=new Padding(2,7,8,0);
  logoBox.Image=idleLogoBmp;
  var addUrlBtn=new ToolIconButton("Add URL","add",ShowAddUrlDialog,true,56);
  resumeBtn=new ToolIconButton("Resume","resume",ResumeSelected,false,52);
  pauseBtn=new ToolIconButton("Pause","pause",PauseSelected,false,46);
  stopAllBtn=new ToolIconButton("Stop All","stopall",PauseAll,false,52);
  openBtn=new ToolIconButton("Open","open",()=>{var d=Selected();if(d!=null&&d.Status=="Completed"&&File.Exists(d.FileName))Process.Start(d.FileName);},false,46);
  var folderBtn=new ToolIconButton("Folder","folder",()=>Process.Start(settings.DownloadFolder),false,48);
  deleteBtn=new ToolIconButton("Delete","remove",RemoveSelected,false,48);
  var accountBtn=new ToolIconButton("Account","account",ShowAccountDialog,false,54);
  var settingsBtn=new ToolIconButton("Settings","settings",ShowSettingsDialog,false,54);
  var updatesBtn=new ToolIconButton("Updates","updates",()=>CheckUpdates(true),false,54);

  leftTools.Controls.Add(logoBox);
  leftTools.Controls.Add(addUrlBtn);
  leftTools.Controls.Add(MakeSep());
  leftTools.Controls.Add(resumeBtn);
  leftTools.Controls.Add(pauseBtn);
  leftTools.Controls.Add(stopAllBtn);
  leftTools.Controls.Add(MakeSep());
  leftTools.Controls.Add(openBtn);
  leftTools.Controls.Add(folderBtn);
  leftTools.Controls.Add(deleteBtn);
  leftTools.Controls.Add(MakeSep());
  leftTools.Controls.Add(accountBtn);
  leftTools.Controls.Add(settingsBtn);
  leftTools.Controls.Add(updatesBtn);

  var rightTools=new Panel{Dock=DockStyle.Right,Width=158,BackColor=baseBg};
  bridgeBadge.Location=new Point(4,9);
  bridgeBadge.Click+=(s,e)=>ShowAccountDialog();
  UpdateBridgeBadge();
  rightTools.Controls.Add(bridgeBadge);

  toolbarHost.Controls.Add(leftTools);
  toolbarHost.Controls.Add(rightTools);

  var statusBar=new Panel{Dock=DockStyle.Bottom,Height=36,BackColor=baseBg,Padding=new Padding(12,0,12,0)};
  statusBar.Paint+=(s,e)=>{
   using(var p=new Pen(borderCol))e.Graphics.DrawLine(p,0,0,statusBar.Width,0);
  };
  statusLeft.Dock=DockStyle.Left;statusLeft.AutoSize=true;statusLeft.ForeColor=textSecondary;statusLeft.TextAlign=ContentAlignment.MiddleLeft;statusLeft.Font=statusBarFont;
  var rightStatus=new FlowLayoutPanel{Dock=DockStyle.Right,AutoSize=true,FlowDirection=FlowDirection.LeftToRight,WrapContents=false,BackColor=Color.Transparent,Padding=new Padding(0,4,0,0)};
  search.Font=statusBarFont;search.Margin=new Padding(0,1,8,0);
  search.Inner.AccessibleName="Search downloads";
  search.Inner.TextChanged+=(s,e)=>Filter();
  limit.Font=statusBarFont;limit.ItemHeight=18;
  limit.Items.AddRange(new object[]{"Unlimited","256 KB/s","1 MB/s","4 MB/s"});
  limit.SelectedIndex=Math.Max(0,Math.Min(3,settings.SpeedLimitIndex));
  limit.Width=112;limit.Margin=new Padding(0);
  limit.SelectedIndexChanged+=(s,e)=>{settings.SpeedLimitIndex=limit.SelectedIndex;settings.Save();UpdateStatusBar();};
  rightStatus.Controls.Add(search);
  rightStatus.Controls.Add(limit);
  statusBar.Controls.Add(statusLeft);
  statusBar.Controls.Add(rightStatus);

  var tips=new ToolTip();
  tips.SetToolTip(search,"Filter downloads by file name");
  tips.SetToolTip(limit,"Speed limit for new downloads");
  tips.SetToolTip(bridgeBadge,"Click to manage Nodi Account & Bridge");

  var body=new Panel{Dock=DockStyle.Fill,BackColor=surfaceBg};
  sidebar.Dock=DockStyle.Left;
  sidebar.CountOf=CountForCategory;
  sidebar.CategoryChanged+=cat=>Filter();

  var listHost=new Panel{Dock=DockStyle.Fill,BackColor=surfaceBg};
  list.Dock=DockStyle.Fill;
  list.BorderStyle=BorderStyle.None;
  list.HeaderStyle=ColumnHeaderStyle.Nonclickable;
  list.OwnerDraw=true;
  list.DrawColumnHeader+=(sender,e)=>{
   using(var b=new SolidBrush(Color.FromArgb(50,84,98)))e.Graphics.FillRectangle(b,e.Bounds);
   using(var p=new Pen(borderCol))e.Graphics.DrawLine(p,e.Bounds.Left,e.Bounds.Bottom-1,e.Bounds.Right,e.Bounds.Bottom-1);
   TextRenderer.DrawText(e.Graphics,e.Header.Text,headerFont,Rectangle.Inflate(e.Bounds,-10,0),textSecondary,TextFormatFlags.VerticalCenter);
  };
  list.DrawItem+=(sender,e)=>{if(list.View!=View.Details)e.DrawDefault=true;};
  list.DrawSubItem+=(sender,e)=>{
   bool selected=e.Item.Selected;
   bool hovered=!selected&&e.ItemIndex==list.HoverIndex;
   Color bg=selected?Color.FromArgb(195,237,225):(hovered?Color.FromArgb(229,243,246):surfaceBg);
   using(var b=new SolidBrush(bg))e.Graphics.FillRectangle(b,e.Bounds);
   using(var p=new Pen(rowDivider))e.Graphics.DrawLine(p,e.Bounds.Left,e.Bounds.Bottom-1,e.Bounds.Right,e.Bounds.Bottom-1);
   var d=e.Item.Tag as Download;
   if(e.ColumnIndex==0){
    string cat=d!=null?(d.Category??"Other"):"Other";
    string tag="FILE";
    Color pillBg=Color.FromArgb(52,56,66),pillFg=Color.FromArgb(200,208,220);
    if(cat=="Videos"){tag="VID";pillBg=Color.FromArgb(38,56,74);pillFg=skyAccent;}
    else if(cat=="Audio"){tag="AUD";pillBg=Color.FromArgb(54,44,74);pillFg=Color.FromArgb(203,190,253);}
    else if(cat=="Documents"){tag="DOC";pillBg=Color.FromArgb(68,54,36);pillFg=Color.FromArgb(255,204,151);}
    else if(cat=="Archives"){tag="ZIP";pillBg=Color.FromArgb(68,48,40);pillFg=Color.FromArgb(251,146,60);}
    else if(cat=="Programs"){tag="APP";pillBg=Color.FromArgb(42,64,58);pillFg=mintAccent;}
    else if(cat=="Images"){tag="IMG";pillBg=Color.FromArgb(68,42,56);pillFg=Color.FromArgb(244,114,182);}
    e.Graphics.SmoothingMode=SmoothingMode.AntiAlias;
    var pr=new Rectangle(e.Bounds.X+10,e.Bounds.Y+(e.Bounds.Height-20)/2,34,20);
    using(var path=Rounded(pr.Width,pr.Height,6))
    using(var pb=new SolidBrush(pillBg)){
     e.Graphics.TranslateTransform(pr.X,pr.Y);
     e.Graphics.FillPath(pb,path);
     e.Graphics.ResetTransform();
    }
    TextRenderer.DrawText(e.Graphics,tag,badgeFont,pr,pillFg,TextFormatFlags.HorizontalCenter|TextFormatFlags.VerticalCenter|TextFormatFlags.SingleLine);
    var tr=new Rectangle(e.Bounds.X+52,e.Bounds.Y,Math.Max(10,e.Bounds.Width-58),e.Bounds.Height);
    TextRenderer.DrawText(e.Graphics,e.SubItem.Text,Font,tr,queueInk,TextFormatFlags.VerticalCenter|TextFormatFlags.EndEllipsis|TextFormatFlags.SingleLine|TextFormatFlags.NoPrefix);
    return;
   }
   if(e.ColumnIndex==2&&d!=null){
    e.Graphics.SmoothingMode=SmoothingMode.AntiAlias;
    string st=d.Status=="Completed"?"Complete":d.Status;
    Color stCol=d.Status=="Completed"?greenComplete:(d.Running?queueActive:(d.Status=="Paused"||d.Status=="Queued"?Color.FromArgb(139,76,3):Color.FromArgb(175,44,56)));
    double pctVal=d.Status=="Completed"?100.0:(d.Total>100?Math.Min(100.0,100.0*d.Done/Math.Max(1,d.Total)):(d.Percent>=0?d.Percent:0.0));
    string pctText=pctVal.ToString("0.0")+"%";
    var topR=new Rectangle(e.Bounds.X+10,e.Bounds.Y+5,Math.Max(10,e.Bounds.Width-20),17);
    var labelBounds=topR;labelBounds.Width=Math.Max(1,topR.Width-TextRenderer.MeasureText(pctText,pctFont).Width-4);
    TextRenderer.DrawText(e.Graphics,st,statusFont,labelBounds,stCol,TextFormatFlags.Left|TextFormatFlags.VerticalCenter|TextFormatFlags.EndEllipsis|TextFormatFlags.SingleLine);
    TextRenderer.DrawText(e.Graphics,pctText,pctFont,topR,queueMuted,TextFormatFlags.Right|TextFormatFlags.VerticalCenter|TextFormatFlags.SingleLine);
    var barR=new Rectangle(e.Bounds.X+10,e.Bounds.Y+25,Math.Max(10,e.Bounds.Width-20),5);
    using(var trackPath=Rounded(barR.Width,barR.Height,6))
    using(var trackBrush=new SolidBrush(Color.FromArgb(207,224,229))){
     e.Graphics.TranslateTransform(barR.X,barR.Y);
     e.Graphics.FillPath(trackBrush,trackPath);
     e.Graphics.ResetTransform();
    }
    int fillW=(int)Math.Round(barR.Width*pctVal/100.0);
    if(fillW>=4){
     using(var fillPath=Rounded(fillW,barR.Height,6))
     using(var fillBrush=new SolidBrush(d.Status=="Completed"?greenComplete:queueActive)){
      e.Graphics.TranslateTransform(barR.X,barR.Y);
      e.Graphics.FillPath(fillBrush,fillPath);
      e.Graphics.ResetTransform();
     }
    }
    return;
   }
   Color col=e.ColumnIndex==1||e.ColumnIndex==5?queueInk:queueMuted;
   TextRenderer.DrawText(e.Graphics,e.SubItem.Text,Font,Rectangle.Inflate(e.Bounds,-10,0),col,TextFormatFlags.VerticalCenter|TextFormatFlags.EndEllipsis|TextFormatFlags.SingleLine);
  };
  list.SmallImageList=new ImageList{ImageSize=new Size(1,40)};
  list.View=View.Details;list.MultiSelect=true;list.HideSelection=false;list.FullRowSelect=true;
  list.BackColor=surfaceBg;list.ForeColor=queueInk;
  list.Columns.Add("File Name",270);
  list.Columns.Add("Size",95);
  list.Columns.Add("Status / Progress",195);
  list.Columns.Add("Time Left",85);
  list.Columns.Add("Transfer Rate",95);
  list.Columns.Add("Date",110);
  list.Resize+=(s,e)=>list.Columns[0].Width=Math.Max(180,list.ClientSize.Width-585);
  list.SelectedIndexChanged+=(s,e)=>{if(!selecting)SyncButtons();};
  list.KeyDown+=(s,e)=>{
   if(e.Control&&e.KeyCode==Keys.A)SelectVisible();
   else if(e.KeyCode==Keys.Delete)RemoveSelected();
   else return;
   e.SuppressKeyPress=true;
  };
  list.DoubleClick+=(s,e)=>{
   var item=Selected();
   if(item==null)return;
   if(item.Status=="Completed"&&File.Exists(item.FileName))Process.Start(item.FileName);
   else ShowDetailsDialog(item);
  };

  rowMenu.Renderer=new ToolStripProfessionalRenderer(new SoftDarkMenuColors());
  rowMenu.ForeColor=textPrimary;
  rowMenu.Items.Add("Select All    Ctrl+A",null,(s,e)=>SelectVisible());
  rowMenu.Items.Add("Restart selected...",null,(s,e)=>RestartSelected());
  rowMenu.Items.Add("Resume / Retry",null,(s,e)=>ResumeSelected());
  rowMenu.Items.Add("Pause",null,(s,e)=>PauseSelected());
  rowMenu.Items.Add(new ToolStripSeparator());
  rowMenu.Items.Add("Open File",null,(s,e)=>{var d=Selected();if(d!=null&&d.Status=="Completed"&&File.Exists(d.FileName))Process.Start(d.FileName);});
  rowMenu.Items.Add("Open Folder",null,(s,e)=>{var d=Selected();string dir=d!=null?Path.GetDirectoryName(d.FileName):settings.DownloadFolder;if(Directory.Exists(dir))Process.Start(dir);});
  rowMenu.Items.Add("Copy URL",null,(s,e)=>{var d=Selected();if(d!=null)try{Clipboard.SetText(d.Url.AbsoluteUri);}catch{}});
  rowMenu.Items.Add("Download Progress...",null,(s,e)=>ShowDetailsDialog(Selected()));
  rowMenu.Items.Add(new ToolStripSeparator());
  rowMenu.Items.Add("Delete",null,(s,e)=>RemoveSelected());
  list.ContextMenuStrip=rowMenu;

  emptyHint.Text="No downloads yet\nClick Add URL above or send a link from Chrome, Edge or Firefox.";
  emptyHint.ForeColor=queueMuted;emptyHint.BackColor=surfaceBg;emptyHint.TextAlign=ContentAlignment.MiddleCenter;
  emptyHint.Dock=DockStyle.Fill;emptyHint.Font=Font;

  listHost.Controls.Add(list);
  listHost.Controls.Add(emptyHint);
  body.Controls.Add(listHost);
  body.Controls.Add(sidebar);

  Controls.Add(body);
  Controls.Add(statusBar);
  Controls.Add(toolbarHost);
  Controls.Add(menuStrip);

  trayMenu.Renderer=new ToolStripProfessionalRenderer(new SoftDarkMenuColors());
  trayMenu.ForeColor=textPrimary;
  trayMenu.Items.Add("Show NodiDM",null,(s,e)=>RestoreFromTray());
  trayMenu.Items.Add("Add URL...",null,(s,e)=>{RestoreFromTray();ShowAddUrlDialog();});
  trayMenu.Items.Add(new ToolStripSeparator());
  trayMenu.Items.Add("Pause All",null,(s,e)=>PauseAll());
  trayMenu.Items.Add("Resume All",null,(s,e)=>ResumeAll());
  trayMenu.Items.Add("Open Downloads Folder",null,(s,e)=>Process.Start(settings.DownloadFolder));
  trayMenu.Items.Add(new ToolStripSeparator());
  trayMenu.Items.Add("Exit",null,(s,e)=>{realExit=true;Close();});

  trayIcon.Icon=waveIcons.GetTrayFrame(0,false);
  trayIcon.Text="NodiDM · Ready";
  trayIcon.ContextMenuStrip=trayMenu;
  trayIcon.Visible=true;
  trayIcon.DoubleClick+=(s,e)=>RestoreFromTray();

  waveTimer.Interval=350;
  waveTimer.Tick+=(s,e)=>{
   if(IsDisposed)return;
   bool active=downloads.Exists(d=>d.Running);
   if(!active){SyncWaveState();return;}
   waveFrame=(waveFrame+1)%NodiWaveIcon.ActiveFrames;
   trayIcon.Icon=waveIcons.GetTrayFrame(waveFrame,true);
   if(Visible&&WindowState!=FormWindowState.Minimized){
    Icon=waveIcons.GetTaskbarFrame(waveFrame,true);
    var old=logoBox.Image;
    logoBox.Image=NodiWaveIcon.RenderWaveBitmap(32,(float)(waveFrame*(Math.PI*2.0/NodiWaveIcon.ActiveFrames)),true);
    if(old!=null&&old!=idleLogoBmp)old.Dispose();
   }
  };

  fadeTimer.Interval=16;
  fadeTimer.Tick+=(s,e)=>{
   if(Opacity<1.0)Opacity=Math.Min(1.0,Opacity+0.16);
   else fadeTimer.Stop();
  };

  foreach(string file in Directory.GetFiles(records,"*.dat")){
   try{Attach(Download.Load(file));}catch(Exception){Text="NodiDM · Some records could not be read";}
  }
  SyncButtons();
  UpdateStatusBar();
  timer.Interval=400;
  timer.Tick+=(s,e)=>RefreshQueue();
  watcher.Path=Shared.Inbox;watcher.Filter="*.job";watcher.SynchronizingObject=this;
  watcher.Created+=(s,e)=>ScanInboxAndRefresh();
  watcher.Renamed+=(s,e)=>ScanInboxAndRefresh();
  watcher.Error+=(s,e)=>ScanInboxAndRefresh();
  updateTimer.Tick+=(s,e)=>{if(settings.AutoCheckUpdates)CheckUpdates(false);};
  Shown+=(s,e)=>{
   formShown=true;
   StartBridge();
   fadeTimer.Start();
   SyncWaveState();
   updateTimer.Enabled=settings.AutoCheckUpdates;
   watcher.EnableRaisingEvents=true;
   ScanInboxAndRefresh();
   Task.Run(()=>Shared.RefreshExistingShortcuts(Application.ExecutablePath));
   if(settings.AutoCheckUpdates)CheckUpdates(false);
  };
  FormClosed+=(s,e)=>{
   foreach(var kv in new List<DownloadProgressForm>(progressForms.Values)){
    try{if(kv!=null&&!kv.IsDisposed)kv.Close();}catch{}
   }
   progressForms.Clear();
   if(localBridge!=null)localBridge.Dispose();
   watcher.Dispose();timer.Dispose();updateTimer.Dispose();waveTimer.Dispose();fadeTimer.Dispose();
   trayIcon.Visible=false;trayIcon.Dispose();trayMenu.Dispose();rowMenu.Dispose();
   headerFont.Dispose();badgeFont.Dispose();statusFont.Dispose();pctFont.Dispose();statusBarFont.Dispose();
   if(logoBox.Image!=null&&logoBox.Image!=idleLogoBmp)logoBox.Image.Dispose();
   logoBox.Image=null;
   if(idleLogoBmp!=null){idleLogoBmp.Dispose();idleLogoBmp=null;}
   waveIcons.Dispose();
  };
  FormClosing+=(s,e)=>{
   if(settings.MinimizeToTray&&!realExit&&!closing&&e.CloseReason==CloseReason.UserClosing){
    e.Cancel=true;
    Hide();
    if(!shownTrayHint){
     shownTrayHint=true;
     trayIcon.ShowBalloonTip(2500,"NodiDM","NodiDM is running in the system tray.",ToolTipIcon.Info);
    }
    return;
   }
   if(downloads.Exists(d=>d.Running)){
    PauseAll();
    e.Cancel=true;Text="NodiDM · Pausing downloads";closing=true;
   }
  };
 }

 void RestoreFromTray(){
  if(!Visible){Opacity=0;Show();fadeTimer.Start();}
  if(WindowState==FormWindowState.Minimized)WindowState=FormWindowState.Normal;
  Activate();
 }

 bool selecting;
 List<Download> Selection(){
  var items=new List<Download>();
  foreach(ListViewItem row in list.SelectedItems)items.Add((Download)row.Tag);
  return items;
 }
 void SelectVisible(){
  selecting=true;list.BeginUpdate();
  try{foreach(ListViewItem row in list.Items)row.Selected=true;}
  finally{list.EndUpdate();selecting=false;SyncButtons();}
 }
 void ResumeSelected(){foreach(var d in Selection())if(!d.Running&&d.Status!="Completed")Start(d);}
 void PauseSelected(){foreach(var d in Selection())PauseItem(d);RefreshQueue();}
 readonly HashSet<Download> restarting=new HashSet<Download>();
 void RestartSelected(){
  var batch=Selection();
  if(batch.Count==0||!AskSoft("Restart downloads","Start "+batch.Count+" selected download(s) from zero? Partial progress will be lost. Completed files will be kept.",true))return;
  foreach(var d in batch){
   if(!downloads.Contains(d)||d.Cancelled)continue;
   if(d.Running){PauseItem(d);restarting.Add(d);}
   else Restart(d);
  }
 }
 void Restart(Download d){
  if(File.Exists(d.FileName)){
   AddInternal(d.Url.AbsoluteUri,d.Category,Path.GetFileName(d.FileName),d.Referer,d.FormatId,true,true);
   return;
  }
  try{
   File.Delete(d.Partial);File.Delete(d.FileName+".ytdl");
   d.SegDone=d.SegStarts=d.SegEnds=null;d.SegStatus=null;
   d.Validator=null;d.Done=d.Total=0;d.Percent=-1;d.Save();Start(d);
  }catch(Exception){d.Status="Restart failed";RefreshQueue();}
 }
 void PauseItem(Download d){
  if(d==null)return;
  restarting.Remove(d);
  if(!d.Running){
   if(d.Status=="Queued"){d.Paused=true;d.Status="Paused";try{d.Save();}catch{d.Status="Queue save failed";}}
   return;
  }
  d.Paused=true;
  Download.KillProcessTree(d.ActiveProc);
 }
 void PauseAll(){foreach(var d in downloads)PauseItem(d);RefreshQueue();}
 void ResumeAll(){foreach(var d in downloads)if(!d.Running&&d.Status!="Completed")Start(d);}

 void RemoveSelected(){
  var batch=Selection();
  if(batch.Count==0||!AskSoft("Delete from list","Remove "+batch.Count+" selected item(s) and their partial files? Completed files will be kept.",true))return;
  foreach(var item in batch){
   if(!downloads.Contains(item))continue;
   item.Cancelled=true;PauseItem(item);
   if(!item.Running)Remove(item);
  }
 }

 int CountForCategory(string key){
  int n=0;
  for(int i=0;i<downloads.Count;i++){
   var d=downloads[i];
   if(key=="All")n++;
   else if(key=="Unfinished"){if(d.Status!="Completed")n++;}
   else if(key=="Finished"){if(d.Status=="Completed")n++;}
   else if((d.Category??"Other")==key)n++;
  }
  return n;
 }
 bool MatchesCategory(Download d){
  string key=sidebar.SelectedKey;
  if(key=="All")return true;
  if(key=="Unfinished")return d.Status!="Completed";
  if(key=="Finished")return d.Status=="Completed";
  return (d.Category??"Other")==key;
 }

 void SyncButtons(){
  var d=Selected();
  var batch=Selection();
  pauseBtn.Enabled=batch.Exists(x=>x.Running||x.Status=="Queued");
  resumeBtn.Enabled=batch.Exists(x=>!x.Running&&x.Status!="Completed"&&x.Status!="Queued");
  stopAllBtn.Enabled=downloads.Exists(x=>x.Running||x.Status=="Queued");
  openBtn.Enabled=batch.Count==1&&d!=null&&d.Status=="Completed"&&File.Exists(d.FileName);
  deleteBtn.Enabled=d!=null;
  emptyHint.Visible=list.Items.Count==0;
  sidebar.Invalidate();
 }

 static string FormatRateShort(long bps){
  if(bps>=1048576)return (bps/1048576.0).ToString("0.00")+" MB/s";
  return (bps/1024.0).ToString("0")+" KB/s";
 }

 void UpdateStatusBar(){
  int active=0;
  long totalRate=0;
  foreach(var d in downloads){
   if(d.Running){active++;totalRate+=d.Rate;}
  }
  string spd=FormatRateShort(totalRate);
  statusLeft.Text=downloads.Count+" items  |  "+active+" active  |  "+spd;
  string trayText=active>0?("NodiDM · "+active+" active · "+spd):"NodiDM · Ready";
  trayIcon.Text=trayText.Length>63?trayText.Substring(0,63):trayText;
 }

 void Filter(){
  var selected=new HashSet<Download>(Selection());
  selecting=true;list.BeginUpdate();
  list.Items.Clear();
  foreach(var item in downloads)
   if(MatchesCategory(item)&&item.Row.Text.IndexOf(search.Text,StringComparison.OrdinalIgnoreCase)>=0){list.Items.Insert(0,item.Row);item.Row.Selected=selected.Contains(item);}
  list.EndUpdate();selecting=false;
  SyncButtons();
  UpdateStatusBar();
 }

 static string FormatSize(long bytes){
  if(bytes<=0)return "—";
  if(bytes>=1073741824)return (bytes/1073741824.0).ToString("0.00")+" GB";
  if(bytes>=1048576)return (bytes/1048576.0).ToString("0.00")+" MB";
  return (bytes/1024.0).ToString("0.0")+" KB";
 }

 void Attach(Download item){
  string sz=item.Total>100?FormatSize(item.Total):(item.Done>100?FormatSize(item.Done):"—");
  item.Row=new ListViewItem(new[]{Path.GetFileName(item.FileName),sz,item.Status,"","",item.AddedAt.ToString("dd MMM, HH:mm")}){Tag=item};
  downloads.Add(item);
  Filter();
 }

 void Remove(Download item){
  try{
   DownloadProgressForm pf;
   if(progressForms.TryGetValue(item,out pf)&&pf!=null&&!pf.IsDisposed)pf.Close();
   progressForms.Remove(item);
   if(File.Exists(item.Partial))File.Delete(item.Partial);
   if(File.Exists(item.FileName+".ytdl"))File.Delete(item.FileName+".ytdl");
   if(File.Exists(item.Record))File.Delete(item.Record);
   downloads.Remove(item);
   Filter();
  }catch(IOException){item.Status="Could not remove partial file";}
 }

 Download Selected(){return list.SelectedItems.Count==0?null:(Download)list.SelectedItems[0].Tag;}

 void AddFromBridge(BridgeDownloadRequest req){
  if(req==null||IsDisposed||closing)return;
  AddInternal(req.Url,null,req.FileName,req.Referer,req.FormatId,req.ShowDialog,false);
 }

 bool Add(string text,string forcedCategory=null){
  return AddInternal(text,forcedCategory,null,null,null,true,true);
 }

 bool AddInternal(string text,string forcedCategory,string suggestedFile,string referer,string formatId,bool allowPopup,bool showModalError){
  try{
   Uri url=Shared.Parse(text);
   var existing=downloads.Find(d=>d.Url==url&&(d.Running||d.Status=="Queued"));
   if(existing!=null){
    if(allowPopup&&existing.Running&&settings.ShowProgressPopup&&formShown)ShowDetailsDialog(existing);
    return true;
   }
   bool customName=!String.IsNullOrWhiteSpace(suggestedFile);
   string name=customName?Path.GetFileName(suggestedFile.Trim()):Path.GetFileName(Uri.UnescapeDataString(url.AbsolutePath));
   if(String.IsNullOrEmpty(name)||!name.Contains("."))name=url.Host+"-media.mp4";
   foreach(char c in Path.GetInvalidFileNameChars())name=name.Replace(c,'_');
   if(name.Length>120)name=Guid.NewGuid().ToString("N")+Path.GetExtension(name);
   string cat=!String.IsNullOrEmpty(forcedCategory)?forcedCategory:Categories.ForFile(name);
   string catDir=Path.Combine(settings.DownloadFolder,cat);
   Directory.CreateDirectory(catDir);
   string file=Path.Combine(catDir,name);
   for(int n=2;File.Exists(file)||File.Exists(file+".part")||downloads.Exists(d=>String.Equals(d.FileName,file,StringComparison.OrdinalIgnoreCase));n++)
    file=Path.Combine(catDir,Path.GetFileNameWithoutExtension(name)+" ("+n+")"+Path.GetExtension(name));
   var item=new Download{
    Url=url,FileName=file,Category=cat,Referer=referer,FormatId=formatId,
    AllowAutoRename=!customName,
    ClosePopupOnComplete=settings.AutoClosePopupOnComplete,
    Record=Path.Combine(records,Guid.NewGuid().ToString("N")+".dat"),
    AddedAt=DateTime.Now
   };
   item.Save();Attach(item);Start(item);

   return true;
  }catch(Exception ex){
   if(showModalError&&Visible)AskSoft("NodiDM",ex.Message,false);
   else try{trayIcon.ShowBalloonTip(2500,"NodiDM",ex.Message,ToolTipIcon.Warning);}catch{}
   return false;
  }
 }

 async void Start(Download item){
  if(item.Running||item.Cancelled||closing)return;
  if(downloads.FindAll(d=>d.Running).Count>=settings.MaxConcurrent){item.Status="Queued";item.Row.SubItems[2].Text=item.Status;SyncButtons();return;}
  if(item.SpeedLimit==0&&limit.SelectedIndex>0)
   item.SpeedLimit=new[]{0,262144,1048576,4194304}[limit.SelectedIndex];
  item.Running=true;timer.Start();item.Paused=false;item.Status="Downloading";
  SyncWaveState();SyncButtons();UpdateStatusBar();
  try{
   DownloadProgressForm openProgress;
   if(progressForms.TryGetValue(item,out openProgress)&&!openProgress.IsDisposed)openProgress.RefreshView();
   else if(settings.ShowProgressPopup&&formShown)try{ShowDetailsDialog(item);}catch(InvalidOperationException){}
   await Task.Run(()=>item.Run());
   item.Status=item.Paused?"Paused":"Completed";
   if(item.Status=="Completed"&&(!Visible||WindowState==FormWindowState.Minimized))
    trayIcon.ShowBalloonTip(3000,"Download Completed",Path.GetFileName(item.FileName),ToolTipIcon.Info);
  }catch(Exception ex){item.Status=item.Paused?"Paused":ex.Message;}
  finally{
   item.Running=false;item.Rate=0;
   SyncWaveState();
   DownloadProgressForm pf;
   if(progressForms.TryGetValue(item,out pf)&&pf!=null&&!pf.IsDisposed)pf.RefreshView();
   if(item.Cancelled)Remove(item);
   else if(restarting.Remove(item)&&!closing)Restart(item);
   else try{item.Save();}catch(Exception){item.Status="Queue save failed";}
   RefreshQueue();
   if(closing&&!downloads.Exists(d=>d.Running)){realExit=true;Close();}
   else if(!closing){
    var next=downloads.Find(d=>d.Status=="Queued"&&!d.Running);
    if(next!=null&&downloads.FindAll(d=>d.Running).Count<settings.MaxConcurrent)Start(next);
   }
  }
 }

 static bool SetSub(ListViewItem row,int idx,string val){
  if(row.SubItems[idx].Text==val)return false;
  row.SubItems[idx].Text=val;return true;
 }

 void RefreshQueue(){RefreshQueueCore(false);}

 void ScanInboxAndRefresh(){RefreshQueueCore(true);}

 void RefreshQueueCore(bool scan){
  if(IsDisposed||closing)return;
  if(scan){
   string[] pending;
   try{pending=Directory.GetFiles(Shared.Inbox,"*.job");}
   catch(IOException){pending=new string[0];}
   foreach(string file in pending){
    try{
     string url=Encoding.UTF8.GetString(ProtectedData.Unprotect(File.ReadAllBytes(file),null,DataProtectionScope.CurrentUser));
     if(AddInternal(url,null,null,null,null,true,false))File.Delete(file);
    }catch(IOException){}catch(CryptographicException){Text="NodiDM · Invalid request";}
   }
  }
  bool anyRunning=false;
  bool anyChanged=false;
  foreach(var d in downloads){
   if(d.Running)anyRunning=true;
   if(!scan&&!d.Running&&d.Row.SubItems[2].Text==d.Status&&String.IsNullOrEmpty(d.Row.SubItems[3].Text)&&String.IsNullOrEmpty(d.Row.SubItems[4].Text))continue;
   string dispName=Path.GetFileName(d.FileName);
   if(!String.IsNullOrEmpty(dispName)&&d.Row.Text!=dispName){d.Row.Text=dispName;anyChanged=true;}
   anyChanged|=SetSub(d.Row,1,d.Total>100?FormatSize(d.Total):(d.Done>100?FormatSize(d.Done):"—"));
   anyChanged|=SetSub(d.Row,2,d.Status);
   string eta="",spd="";
   if(d.Running&&d.Rate>0){
    spd=FormatRateShort(d.Rate);
    if(d.Total>d.Done&&d.Total>100){
     long secs=(d.Total-d.Done)/d.Rate;
     eta=TimeSpan.FromSeconds(Math.Min(secs,86399)).ToString(secs>=3600?@"h\:mm\:ss":@"m\:ss");
    }
   }
   anyChanged|=SetSub(d.Row,3,eta);
   anyChanged|=SetSub(d.Row,4,spd);
   anyChanged|=SetSub(d.Row,5,d.AddedAt.ToString("dd MMM, HH:mm"));
   if(d.Running&&Visible&&WindowState!=FormWindowState.Minimized&&d.Row.ListView!=null){
    try{list.Invalidate(d.Row.Bounds);}catch{}
   }
  }
  if(anyChanged&&Visible&&WindowState!=FormWindowState.Minimized)list.Invalidate();
  if(scan||anyChanged)SyncButtons();
  UpdateStatusBar();
  if(!anyRunning&&timer.Enabled)timer.Stop();
 }

 bool checking;
 async void CheckUpdates(bool manual){
  if(checking)return;
  checking=true;
  try{
   var update=await Task.Run(()=>Updater.Latest());
   if(IsDisposed||closing)return;
   if(update==null){
    if(manual)AskSoft("NodiDM","NodiDM is up to date.",false);
    return;
   }
   if(downloads.Exists(d=>d.Running)){Text="NodiDM · "+update.Version+" available after downloads finish";return;}
   if(!AskSoft("NodiDM update","NodiDM "+update.Version+" is available. Download and restart now?",true))return;
   Text="NodiDM · Verifying update";
   string dir=await Task.Run(()=>Updater.Stage(update));
   if(IsDisposed||closing)return;
   if(downloads.Exists(d=>d.Running)){Text="NodiDM · Finish downloads before updating";return;}
   Updater.Launch(dir,update.Version);
   realExit=true;closing=true;Close();
  }catch(Exception error){
   if(manual&&!IsDisposed)AskSoft("NodiDM","Update unavailable. "+error.Message,false);
  }finally{
   checking=false;
   if(!IsDisposed&&!closing&&Text=="NodiDM · Verifying update")Text="NodiDM · "+Shared.Version;
  }
 }

 void About(){
  using(var dialog=new Form{Text="About NodiDM",Size=new Size(364,496),FormBorderStyle=FormBorderStyle.FixedDialog,MaximizeBox=false,MinimizeBox=false,BackColor=dialogBg,ForeColor=textPrimary,StartPosition=FormStartPosition.CenterParent,Font=Font,Icon=waveIcons.GetTaskbarFrame(0,false),KeyPreview=true}){
   dialog.KeyDown+=(s,e)=>{if(e.KeyCode==Keys.Escape)dialog.Close();};
   var body=new FlowLayoutPanel{Dock=DockStyle.Fill,FlowDirection=FlowDirection.TopDown,Padding=new Padding(20),WrapContents=false};
   var header=new FlowLayoutPanel{AutoSize=true,FlowDirection=FlowDirection.LeftToRight,WrapContents=false,Margin=new Padding(0,0,0,14)};
   var pic=new PictureBox{Size=new Size(40,40),SizeMode=PictureBoxSizeMode.Zoom,Image=NodiWaveIcon.RenderWaveBitmap(40,0f,false),Margin=new Padding(0,0,10,0)};
   var titleFont=new Font("Segoe UI Semibold",14f);
   header.Controls.Add(pic);
   header.Controls.Add(new Label{Text="NodiDM  ·  "+Shared.Version,AutoSize=true,ForeColor=mintAccent,Font=titleFont,Margin=new Padding(0,7,0,0)});
   body.Controls.Add(header);
   body.Controls.Add(new SoftButton("Privacy Policy & User Guide",true,()=>Process.Start(Shared.PrivacyUrl)){Width=302,Height=36,Margin=new Padding(0,0,0,8)});
   foreach(var item in new[]{"Android APK","Windows EXE","Firefox extension","Chrome extension","Edge extension","Source code"}){
    string link="https://github.com/bdtechinfo/Nodi-Browser";
    if(item!="Source code"){
     string platform=item=="Android APK"?"android":item=="Windows EXE"?"windows":item.Split(' ')[0].ToLowerInvariant();
     link+="/releases?q="+platform+"-v";
    }
    body.Controls.Add(new SoftButton(item,false,()=>Process.Start(link)){Width=302,Height=36,Margin=new Padding(0,0,0,8)});
   }
   dialog.FormClosed+=(s,e)=>{if(pic.Image!=null)pic.Image.Dispose();titleFont.Dispose();};
   dialog.Controls.Add(body);
   dialog.ShowDialog(this);
  }
 }

 [STAThread] static void Main(string[] args){
  Shared.ConfigureNetwork();
  if(args.Length==4&&args[0]=="--apply"){Updater.Apply(args);return;}
  bool first;
  using(var mutex=new Mutex(true,@"Local\NodiDM-Desktop",out first)){
   if(!first)return;
   Application.EnableVisualStyles();
   Application.SetCompatibleTextRenderingDefault(false);
   Application.Run(new Nodi());
  }
 }
}
