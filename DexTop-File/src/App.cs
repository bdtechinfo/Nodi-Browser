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
using System.Drawing.Drawing2D;
using Microsoft.Win32;

class Download {
 public Uri Url;
 public string FileName,Status="Queued",Validator,Category="Other";
 public long Done,Total;
 public long[] SegDone;
 public volatile bool Paused;
 public bool Running;
 public bool Cancelled;
 public int SpeedLimit;
 public long Rate;
 public string Record;
 public DateTime AddedAt=DateTime.Now;
 public void Save(){
  if(Record==null)return;
  string segs=SegDone==null?"":String.Join(",",Array.ConvertAll(SegDone,x=>x.ToString()));
  var data=Encoding.UTF8.GetBytes(String.Join("\n",new[]{Url.AbsoluteUri,FileName,Validator??"",Total.ToString(),Status,Category??"Other",segs}));
  var encrypted=ProtectedData.Protect(data,null,DataProtectionScope.CurrentUser);
  File.WriteAllBytes(Record+".tmp",encrypted);
  if(File.Exists(Record))File.Replace(Record+".tmp",Record,null);
  else File.Move(Record+".tmp",Record);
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
  item.Status=File.Exists(item.FileName)?"Completed":"Paused";
  if(File.Exists(item.FileName)){
   var fi=new FileInfo(item.FileName);
   item.Done=fi.Length;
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
 static string FindTool(string name){
  string[] places={
   Path.Combine(AppDomain.CurrentDomain.BaseDirectory,"bin",name),
   Path.Combine(AppDomain.CurrentDomain.BaseDirectory,name),
   Path.Combine(LocalBin,name)
  };
  foreach(string p in places)if(File.Exists(p))return p;
  return null;
 }
 static readonly object toolLock=new object();
 static string EnsureYtDlp(Download item){
  string existing=FindTool("yt-dlp.exe");
  if(existing!=null)return existing;
  lock(toolLock){
   existing=FindTool("yt-dlp.exe");
   if(existing!=null)return existing;
   item.Status="Installing media engine…";
   Directory.CreateDirectory(LocalBin);
   string dest=Path.Combine(LocalBin,"yt-dlp.exe");
   string tmp=dest+".part";
   ServicePointManager.SecurityProtocol=SecurityProtocolType.Tls12;
   using(var wc=new WebClient()){
    wc.Headers["User-Agent"]="NodiDM/"+Shared.Version;
    wc.DownloadFile("https://github.com/yt-dlp/yt-dlp/releases/latest/download/yt-dlp.exe",tmp);
   }
   if(File.Exists(dest))File.Delete(dest);
   File.Move(tmp,dest);
   return dest;
  }
 }
 public void Run(){
  if(!Shared.IsDirectFile(Url)){
   string ytdlp=EnsureYtDlp(this);
   Status="Downloading";
   RunYtDlp(ytdlp);
   return;
  }
  try{
   SegmentEngine.Execute(this);
  }catch(Exception){
   if(Paused||Cancelled)throw;
   string ytdlp=EnsureYtDlp(this);
   Status="Downloading";
   RunYtDlp(ytdlp);
  }
 }
 void RunYtDlp(string ytdlp){
  Shared.CheckAddress(Url);
  string dir=Path.GetDirectoryName(FileName);
  string ffmpeg=FindTool("ffmpeg.exe");
  var args=new StringBuilder("--newline --no-playlist --merge-output-format mp4 ");
  if(ffmpeg!=null)args.Append("--ffmpeg-location \"").Append(Path.GetDirectoryName(ffmpeg)).Append("\" ");
  if(SpeedLimit>0)args.Append("--limit-rate ").Append(SpeedLimit).Append(" ");
  args.Append("-o \"").Append(Path.Combine(dir,"%(title).90s-%(id)s.%(ext)s")).Append("\" ");
  args.Append("\"").Append(Url.AbsoluteUri).Append("\"");
  var psi=new ProcessStartInfo(ytdlp,args.ToString()){
   UseShellExecute=false,CreateNoWindow=true,RedirectStandardOutput=true,RedirectStandardError=true,
   StandardOutputEncoding=Encoding.UTF8,StandardErrorEncoding=Encoding.UTF8
  };
  var pctRe=new System.Text.RegularExpressions.Regex(@"\[download\]\s+(\d+(?:\.\d+)?)%");
  var destRe=new System.Text.RegularExpressions.Regex(@"(?:Destination:|Merging formats into\s+"")([^""\r\n]+)");
  string lastErr="";
  using(var proc=Process.Start(psi)){
   ActiveProc=proc;
   proc.ErrorDataReceived+=(s,e)=>{if(!String.IsNullOrEmpty(e.Data))lastErr=e.Data;};
   proc.BeginErrorReadLine();
   string line;
   while((line=proc.StandardOutput.ReadLine())!=null){
    if(Paused||Cancelled){try{proc.Kill();}catch{}break;}
    var pm=pctRe.Match(line);
    if(pm.Success){
     double pct;
     if(double.TryParse(pm.Groups[1].Value,System.Globalization.NumberStyles.Any,System.Globalization.CultureInfo.InvariantCulture,out pct)){
      Percent=(int)Math.Max(0,Math.Min(100,Math.Round(pct)));
      Total=100;Done=Percent;
     }
    }
    var dm=destRe.Match(line);
    if(dm.Success){
     string path=dm.Groups[1].Value.Trim().Trim('"');
     if(path.Length>3)FileName=path;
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
 protected override void OnMouseMove(MouseEventArgs e){
  base.OnMouseMove(e);
  var hit=HitTest(e.Location);
  int next=hit.Item!=null?hit.Item.Index:-1;
  if(next!=HoverIndex){HoverIndex=next;Invalidate();}
 }
 protected override void OnMouseLeave(EventArgs e){
  base.OnMouseLeave(e);
  if(HoverIndex!=-1){HoverIndex=-1;Invalidate();}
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
 static readonly Color BarBg=Color.FromArgb(32,34,38);
 static readonly Color MintAccent=Color.FromArgb(159,226,206);
 static readonly Color TextLight=Color.FromArgb(230,237,243);
 static readonly Color TextDisabled=Color.FromArgb(104,112,124);
 static readonly Color HoverBg=Color.FromArgb(46,52,60);
 static readonly Color PressBg=Color.FromArgb(57,73,68);

 public ToolIconButton(string text,string icon,Action onClick,bool isAccent=false,int width=62){
  Text=text;iconKind=icon;accent=isAccent;
  Size=new Size(width,52);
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
 protected override void OnMouseLeave(EventArgs e){hovered=false;pressed=false;animTimer.Start();base.OnMouseLeave(e);}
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
  int iconSz=18;
  NodiVector.Draw(e.Graphics,iconKind,new RectangleF((Width-iconSz)/2f,8f,iconSz,iconSz),fg);
  var tr=new Rectangle(0,29,Width,19);
  TextRenderer.DrawText(e.Graphics,Text,labelFont,tr,fg,TextFormatFlags.HorizontalCenter|TextFormatFlags.VerticalCenter|TextFormatFlags.SingleLine);
 }
}

enum SoftBtnStyle { Primary, Secondary, Danger }

// Unified soft-dark rounded button (Primary / Secondary / Danger)
sealed class SoftButton : Control {
 bool hovered,pressed;
 float anim;
 readonly SoftBtnStyle style;
 readonly Font boldFont=new Font("Segoe UI Semibold",9.5f);
 readonly System.Windows.Forms.Timer animTimer=new System.Windows.Forms.Timer{Interval=16};
 static readonly Color Mint=Color.FromArgb(159,226,206);
 static readonly Color MintHover=Color.FromArgb(182,238,221);
 static readonly Color DarkInk=Color.FromArgb(24,26,30);
 static readonly Color SecBg=Color.FromArgb(46,51,59);
 static readonly Color SecHover=Color.FromArgb(57,73,68);
 static readonly Color DangerBg=Color.FromArgb(74,37,42);
 static readonly Color DangerHover=Color.FromArgb(96,44,50);
 static readonly Color DangerFg=Color.FromArgb(252,165,165);
 static readonly Color DangerBorder=Color.FromArgb(127,54,63);
 static readonly Color BorderCol=Color.FromArgb(53,57,66);
 static readonly Color TextLight=Color.FromArgb(245,246,248);
 static readonly Color TextMuted=Color.FromArgb(124,132,144);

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
 protected override void OnMouseLeave(EventArgs e){hovered=false;pressed=false;animTimer.Start();base.OnMouseLeave(e);}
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
  TextRenderer.DrawText(e.Graphics,Text,style==SoftBtnStyle.Primary?boldFont:Font,ClientRectangle,fg,TextFormatFlags.HorizontalCenter|TextFormatFlags.VerticalCenter|TextFormatFlags.SingleLine);
 }
}

// Unified soft-dark padded text input (#181A1E bg, #353942 border, #9FE2CE focus border, 32px height)
sealed class SoftInput : Control {
 public readonly TextBox Inner=new TextBox();
 bool focused;
 static readonly Color Bg=Color.FromArgb(24,26,30);
 static readonly Color Border=Color.FromArgb(53,57,66);
 static readonly Color FocusBorder=Color.FromArgb(159,226,206);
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

// Unified soft-dark owner-drawn dropdown
sealed class SoftSelect : ComboBox {
 static readonly Color Bg=Color.FromArgb(24,26,30);
 static readonly Color SelBg=Color.FromArgb(57,73,68);
 static readonly Color Mint=Color.FromArgb(159,226,206);
 static readonly Color Fg=Color.FromArgb(245,246,248);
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
  using(var wb=new SolidBrush(Color.FromArgb(32,34,38)))e.Graphics.FillRectangle(wb,ClientRectangle);
  using(var path=Nodi.Rounded(Width-1,Height-1,Height-2)){
   using(var b=new SolidBrush(Color.FromArgb(40,44,52)))e.Graphics.FillPath(b,path);
   using(var p=new Pen(Color.FromArgb(58,64,74),1f))e.Graphics.DrawPath(p,path);
  }
  using(var dot=new SolidBrush(Connected?Color.FromArgb(63,185,80):Color.FromArgb(217,119,6)))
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
 const int HeaderH=34;
 const int RowH=34;
 readonly Font headerFont=new Font("Segoe UI Semibold",8f);
 readonly Font rowFont=new Font("Segoe UI",9.5f);
 readonly Font countFont=new Font("Segoe UI",8f);
 static readonly Color Bg=Color.FromArgb(34,37,42);
 static readonly Color Border=Color.FromArgb(53,57,66);
 static readonly Color ActiveBg=Color.FromArgb(57,73,68);
 static readonly Color Mint=Color.FromArgb(159,226,206);
 static readonly Color HovBg=Color.FromArgb(44,48,56);
 static readonly Color HeaderFg=Color.FromArgb(139,148,158);
 static readonly Color RowFg=Color.FromArgb(218,224,232);
 static readonly Color PillBg=Color.FromArgb(48,53,62);

 public CategorySidebar(){
  Width=190;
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
  if(idx!=hoverIdx){hoverIdx=idx;Invalidate();}
 }
 protected override void OnMouseLeave(EventArgs e){
  base.OnMouseLeave(e);
  if(hoverIdx!=-1){hoverIdx=-1;Invalidate();}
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

class Nodi : Form {
 readonly BufferedListView list=new BufferedListView();
 readonly CategorySidebar sidebar=new CategorySidebar();
 readonly List<Download> downloads=new List<Download>();
 AppSettings settings=AppSettings.Load();
 NodiAccount account=NodiAccount.Load();
 // Soft-dark palette matching Android APK (styles.xml)
 readonly Color baseBg=Color.FromArgb(32,34,38);      // #202226
 readonly Color surfaceBg=Color.FromArgb(38,40,45);   // #26282D
 readonly Color dialogBg=Color.FromArgb(48,50,55);    // #303237
 readonly Color borderCol=Color.FromArgb(53,57,66);   // #353942
 readonly Color rowDivider=Color.FromArgb(46,50,58);
 readonly Color textPrimary=Color.FromArgb(245,246,248);
 readonly Color textSecondary=Color.FromArgb(164,172,184);
 readonly Color mintAccent=Color.FromArgb(159,226,206); // #9FE2CE
 readonly Color skyAccent=Color.FromArgb(88,166,255);
 readonly Color greenComplete=Color.FromArgb(63,185,80);
 readonly string records=Path.Combine(Shared.Inbox,"..","Queue");
 readonly FileSystemWatcher watcher=new FileSystemWatcher();
 readonly SoftSelect limit=new SoftSelect();
 readonly SoftInput search=new SoftInput(144,22);
 readonly Label emptyHint=new Label();
 readonly Label statusLeft=new Label();
 readonly PictureBox logoBox=new PictureBox();
 readonly BridgeBadge bridgeBadge=new BridgeBadge();
 readonly System.Windows.Forms.Timer timer=new System.Windows.Forms.Timer();
 readonly System.Windows.Forms.Timer waveTimer=new System.Windows.Forms.Timer();
 readonly System.Windows.Forms.Timer fadeTimer=new System.Windows.Forms.Timer();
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
 int waveFrame;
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
  using(var dlg=new Form{Text="Settings · NodiDM",Size=new Size(508,396),FormBorderStyle=FormBorderStyle.FixedDialog,MaximizeBox=false,MinimizeBox=false,BackColor=dialogBg,ForeColor=textPrimary,StartPosition=FormStartPosition.CenterParent,Font=Font,Icon=waveIcons.GetTaskbarFrame(0,false),KeyPreview=true}){
   var root=new Panel{Dock=DockStyle.Fill,Padding=new Padding(16)};
   var fLbl=new Label{Text="Default download folder",ForeColor=textSecondary,Location=new Point(16,14),AutoSize=true,Font=statusBarFont};
   var fBox=new SoftInput(362,32){Text=settings.DownloadFolder,Location=new Point(16,34),Font=Font};
   var browseBtn=new SoftButton("Browse",SoftBtnStyle.Secondary,()=>{
    using(var fb=new FolderBrowserDialog{SelectedPath=fBox.Text}){
     if(fb.ShowDialog(dlg)==DialogResult.OK)fBox.Text=fb.SelectedPath;
    }
   }){Location=new Point(386,34),Width=88,Height=32};

   var cLbl=new Label{Text="Max concurrent downloads (1–5)",ForeColor=textSecondary,Location=new Point(16,78),AutoSize=true,Font=statusBarFont};
   var cBox=new SoftSelect{Location=new Point(16,98),Width=220,Font=Font};
   cBox.Items.AddRange(new object[]{"1","2","3","4","5"});
   cBox.SelectedIndex=Math.Max(0,Math.Min(4,settings.MaxConcurrent-1));

   var sLbl=new Label{Text="Default speed limit",ForeColor=textSecondary,Location=new Point(250,78),AutoSize=true,Font=statusBarFont};
   var sBox=new SoftSelect{Location=new Point(250,98),Width=224,Font=Font};
   sBox.Items.AddRange(new object[]{"Unlimited","256 KB/s","1 MB/s","4 MB/s"});
   sBox.SelectedIndex=Math.Max(0,Math.Min(3,settings.SpeedLimitIndex));

   var trayChk=new CheckBox{Text="Minimize to system tray when closing window",Checked=settings.MinimizeToTray,Location=new Point(16,144),AutoSize=true,ForeColor=textPrimary};
   var updChk=new CheckBox{Text="Automatically check for updates",Checked=settings.AutoCheckUpdates,Location=new Point(16,174),AutoSize=true,ForeColor=textPrimary};

   var bLbl=new Label{Text="Browser Extension Bridge",ForeColor=mintAccent,Location=new Point(16,214),AutoSize=true,Font=statusFont};
   var bInfo=new Label{Text="Inbox ready: "+Shared.Inbox,ForeColor=textSecondary,Location=new Point(16,236),Size=new Size(458,20),AutoEllipsis=true,Font=statusBarFont};
   var regChrome=new SoftButton("Register Chromium",SoftBtnStyle.Secondary,()=>{
    try{
     string m=RegisterChromiumBridge();
     AskSoft("Browser Bridge","Chromium (Chrome & Edge) bridge registered!\n"+m+"\n\nReopen or click Reconnect in the extension.",false);
    }catch(Exception ex){AskSoft("Browser Bridge",ex.Message,false);}
   }){Location=new Point(16,262),Width=152,Height=32};
   var regFx=new SoftButton("Register Firefox",SoftBtnStyle.Secondary,()=>{
    try{
     string m=RegisterFirefoxBridge();
     AskSoft("Browser Bridge","Firefox bridge registered!\n"+m+"\n\nReopen or click Reconnect in the extension.",false);
    }catch(Exception ex){AskSoft("Browser Bridge",ex.Message,false);}
   }){Location=new Point(176,262),Width=142,Height=32};

   var bar=new FlowLayoutPanel{Dock=DockStyle.Bottom,Height=40,FlowDirection=FlowDirection.RightToLeft,WrapContents=false};
   var saveBtn=new SoftButton("Save",SoftBtnStyle.Primary,()=>{
    if(!String.IsNullOrWhiteSpace(fBox.Text)){
     settings.DownloadFolder=fBox.Text.Trim();
     Directory.CreateDirectory(settings.DownloadFolder);
    }
    settings.MaxConcurrent=cBox.SelectedIndex+1;
    settings.SpeedLimitIndex=sBox.SelectedIndex;
    settings.MinimizeToTray=trayChk.Checked;
    settings.AutoCheckUpdates=updChk.Checked;
    settings.Save();
    limit.SelectedIndex=settings.SpeedLimitIndex;
    UpdateStatusBar();
    dlg.Close();
   }){Width=96,Height=32};
   var cancelBtn=new SoftButton("Cancel",SoftBtnStyle.Secondary,()=>dlg.Close()){Width=88,Height=32,Margin=new Padding(0,0,8,0)};
   bar.Controls.Add(saveBtn);bar.Controls.Add(cancelBtn);

   dlg.KeyDown+=(s,e)=>{if(e.KeyCode==Keys.Escape)dlg.Close();};
   root.Controls.AddRange(new Control[]{fLbl,fBox,browseBtn,cLbl,cBox,sLbl,sBox,trayChk,updChk,bLbl,bInfo,regChrome,regFx,bar});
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
    Action<bool> doAuth=async register=>{
     errLbl.Text="Connecting…";
     try{
      var res=await Task.Run(()=>NodiAccount.Authenticate(emBox.Text,pwBox.Text,register));
      account=res;
      UpdateBridgeBadge();
      dlg.Close();
     }catch(Exception ex){
      errLbl.Text=ex.Message;
     }
    };
    var signInBtn=new SoftButton("Sign In",SoftBtnStyle.Primary,()=>doAuth(false)){Width=96,Height=32};
    var createBtn=new SoftButton("Create Account",SoftBtnStyle.Secondary,()=>doAuth(true)){Width=124,Height=32,Margin=new Padding(0,0,8,0)};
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
  if(d==null)return;
  using(var dlg=new Form{Text="Download Details",Size=new Size(480,300),FormBorderStyle=FormBorderStyle.FixedDialog,MaximizeBox=false,MinimizeBox=false,BackColor=dialogBg,ForeColor=textPrimary,StartPosition=FormStartPosition.CenterParent,Font=Font,Icon=waveIcons.GetTaskbarFrame(0,false),KeyPreview=true}){
   var root=new Panel{Dock=DockStyle.Fill,Padding=new Padding(18)};
   var nameLbl=new Label{Text=Path.GetFileName(d.FileName),ForeColor=mintAccent,Font=new Font("Segoe UI Semibold",10.5f),Location=new Point(18,14),Size=new Size(428,22),AutoEllipsis=true};
   var urlLbl=new Label{Text=d.Url.AbsoluteUri,ForeColor=textSecondary,Font=statusBarFont,Location=new Point(18,38),Size=new Size(428,18),AutoEllipsis=true};
   var infoLbl=new Label{ForeColor=textPrimary,Font=Font,Location=new Point(18,64),Size=new Size(428,62)};
   var segPanel=new Panel{Location=new Point(18,136),Size=new Size(428,46),BackColor=surfaceBg};
   segPanel.Paint+=(s,e)=>{
    e.Graphics.SmoothingMode=SmoothingMode.AntiAlias;
    var r=new Rectangle(8,8,segPanel.Width-16,8);
    using(var tr=new SolidBrush(borderCol))e.Graphics.FillRectangle(tr,r);
    if(d.Total>0){
     int fw=(int)Math.Min(r.Width,r.Width*d.Done/Math.Max(1,d.Total));
     using(var fl=new SolidBrush(d.Status=="Completed"?greenComplete:mintAccent))e.Graphics.FillRectangle(fl,r.X,r.Y,fw,r.Height);
    }
    int segs=d.SegDone!=null&&d.SegDone.Length>0?d.SegDone.Length:1;
    int gap=4;
    int sw=Math.Max(8,(segPanel.Width-16-gap*(segs-1))/segs);
    long perSeg=d.Total>0?Math.Max(1,d.Total/segs):1;
    for(int i=0;i<segs;i++){
     var sr=new Rectangle(8+i*(sw+gap),26,sw,7);
     using(var tr=new SolidBrush(borderCol))e.Graphics.FillRectangle(tr,sr);
     long sd=d.SegDone!=null&&i<d.SegDone.Length?d.SegDone[i]:d.Done;
     int sfw=(int)Math.Min(sr.Width,sr.Width*sd/Math.Max(1,perSeg));
     using(var fl=new SolidBrush(d.Status=="Completed"?greenComplete:skyAccent))e.Graphics.FillRectangle(fl,sr.X,sr.Y,sfw,sr.Height);
    }
   };
   var bar=new FlowLayoutPanel{Dock=DockStyle.Bottom,Height=40,FlowDirection=FlowDirection.RightToLeft,WrapContents=false};
   var closeBtn=new SoftButton("Close",false,()=>dlg.Close()){Width=84,Height=32};
   var folderBtn=new SoftButton("Open Folder",false,()=>{string dir=Path.GetDirectoryName(d.FileName);if(Directory.Exists(dir))Process.Start(dir);}){Width=104,Height=32,Margin=new Padding(0,0,8,0)};
   var toggleBtn=new SoftButton(d.Running?"Pause":"Resume",true,()=>{
    if(d.Running)PauseItem(d);
    else if(d.Status!="Completed")Start(d);
   }){Width=96,Height=32,Margin=new Padding(0,0,8,0)};
   bar.Controls.Add(closeBtn);bar.Controls.Add(folderBtn);bar.Controls.Add(toggleBtn);
   var t=new System.Windows.Forms.Timer{Interval=400};
   Action refresh=()=>{
    string pct=d.Total>0?(100.0*d.Done/Math.Max(1,d.Total)).ToString("0.0")+"%":"—";
    string spd=d.Rate>0?(d.Rate/1024.0).ToString("0")+" KB/s":"—";
    infoLbl.Text="Status: "+d.Status+"\nCategory: "+(d.Category??"Other")+"   ·   Progress: "+pct+"\nTransfer rate: "+spd+"   ·   Downloaded: "+(d.Done/1048576.0).ToString("0.00")+" MB";
    toggleBtn.Enabled=d.Status!="Completed";
    toggleBtn.Text=d.Running?"Pause":"Resume";
    segPanel.Invalidate();
   };
   t.Tick+=(s,e)=>refresh();
   refresh();
   t.Start();
   dlg.FormClosed+=(s,e)=>{t.Dispose();nameLbl.Font.Dispose();};
   dlg.KeyDown+=(s,e)=>{if(e.KeyCode==Keys.Escape)dlg.Close();};
   root.Controls.Add(nameLbl);root.Controls.Add(urlLbl);root.Controls.Add(infoLbl);root.Controls.Add(segPanel);root.Controls.Add(bar);
   dlg.Controls.Add(root);
   dlg.ShowDialog(this);
  }
 }
 static string FindHostExe(){
  string local=Path.Combine(AppDomain.CurrentDomain.BaseDirectory,"NodiDM-Host.exe");
  if(File.Exists(local))return local;
  string appData=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"NodiDM","NodiDM-Host.exe");
  if(File.Exists(appData))return appData;
  throw new FileNotFoundException("NodiDM-Host.exe was not found next to NodiDM.exe.");
 }
 static string JsonEscape(string s){
  return (s??"").Replace("\\","\\\\").Replace("\"","\\\"");
 }
 static string RegisterFirefoxBridge(){
  string hostPath=FindHostExe();
  string manifest=Path.Combine(Path.GetDirectoryName(hostPath),"io.nodi.dm.json");
  string json="{\r\n  \"name\": \"io.nodi.dm\",\r\n  \"description\": \"NodiDM native messaging host\",\r\n  \"path\": \""+JsonEscape(hostPath)+"\",\r\n  \"type\": \"stdio\",\r\n  \"allowed_extensions\": [\"nodidm@bdtechinfo.github.io\"]\r\n}\r\n";
  File.WriteAllText(manifest,json,new UTF8Encoding(false));
  using(var key=Registry.CurrentUser.CreateSubKey(@"Software\Mozilla\NativeMessagingHosts\io.nodi.dm")){
   if(key==null)throw new IOException("Could not open Firefox native messaging registry key.");
   key.SetValue("",manifest,RegistryValueKind.String);
  }
  return manifest;
 }
 static string RegisterChromiumBridge(){
  string hostPath=FindHostExe();
  string manifest=Path.Combine(Path.GetDirectoryName(hostPath),"io.nodi.dm.chromium.json");
  string json="{\r\n  \"name\": \"io.nodi.dm\",\r\n  \"description\": \"NodiDM native messaging host\",\r\n  \"path\": \""+JsonEscape(hostPath)+"\",\r\n  \"type\": \"stdio\",\r\n  \"allowed_origins\": [\"chrome-extension://nodidm@bdtechinfo.github.io/\"]\r\n}\r\n";
  File.WriteAllText(manifest,json,new UTF8Encoding(false));
  foreach(string sub in new[]{@"Software\Google\Chrome\NativeMessagingHosts\io.nodi.dm",@"Software\Microsoft\Edge\NativeMessagingHosts\io.nodi.dm"}){
   using(var key=Registry.CurrentUser.CreateSubKey(sub)){
    if(key!=null)key.SetValue("",manifest,RegistryValueKind.String);
   }
  }
  return manifest;
 }
 Panel MakeSep(){
  return new Panel{Size=new Size(1,34),BackColor=borderCol,Margin=new Padding(6,9,6,0)};
 }
 void UpdateBridgeBadge(){
  if(account.IsSignedIn){
   bridgeBadge.StatusText=account.Email;
   bridgeBadge.Connected=true;
  }else{
   bridgeBadge.StatusText="Bridge: Ready";
   bridgeBadge.Connected=true;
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
  mTasks.DropDownItems.Add("Resume",null,(s,e)=>{var d=Selected();if(d!=null&&!d.Running&&d.Status!="Completed")Start(d);});
  mTasks.DropDownItems.Add("Pause",null,(s,e)=>{var d=Selected();if(d!=null&&d.Running)PauseItem(d);});
  mTasks.DropDownItems.Add("Stop All",null,(s,e)=>PauseAll());
  mTasks.DropDownItems.Add(new ToolStripSeparator());
  mTasks.DropDownItems.Add("Exit",null,(s,e)=>{realExit=true;Close();});

  var mFile=new ToolStripMenuItem("File"){ForeColor=textPrimary};
  mFile.DropDownItems.Add("Open File",null,(s,e)=>{var d=Selected();if(d!=null&&d.Status=="Completed"&&File.Exists(d.FileName))Process.Start(d.FileName);});
  mFile.DropDownItems.Add("Open Folder",null,(s,e)=>Process.Start(settings.DownloadFolder));
  mFile.DropDownItems.Add("Download Details...",null,(s,e)=>ShowDetailsDialog(Selected()));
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
  mHelp.DropDownItems.Add("About NodiDM",null,(s,e)=>About());

  foreach(var top in new[]{mTasks,mFile,mDownloads,mAccount,mSettings,mHelp}){
   foreach(ToolStripItem sub in top.DropDownItems)sub.ForeColor=textPrimary;
   menuStrip.Items.Add(top);
  }
  MainMenuStrip=menuStrip;
 }
 Nodi(){
  DoubleBuffered=true;
  AutoScaleMode=AutoScaleMode.Dpi;
  Text="NodiDM  ·  "+Shared.Version;
  BackColor=baseBg;
  ForeColor=textPrimary;
  Font=new Font("Segoe UI",9.5f);
  Icon=waveIcons.GetTaskbarFrame(0,false);
  Size=new Size(1020,625);
  MinimumSize=new Size(840,490);
  StartPosition=FormStartPosition.CenterScreen;
  Opacity=0;
  Directory.CreateDirectory(settings.DownloadFolder);
  Directory.CreateDirectory(Shared.Inbox);
  Directory.CreateDirectory(records);

  BuildMenuBar();

  // Top toolbar (~60px, soft-dark, bottom 1px border)
  var toolbarHost=new Panel{Dock=DockStyle.Top,Height=60,BackColor=baseBg,Padding=new Padding(10,4,12,4)};
  toolbarHost.Paint+=(s,e)=>{
   using(var p=new Pen(borderCol))e.Graphics.DrawLine(p,0,toolbarHost.Height-1,toolbarHost.Width,toolbarHost.Height-1);
  };
  var leftTools=new FlowLayoutPanel{Dock=DockStyle.Left,AutoSize=true,FlowDirection=FlowDirection.LeftToRight,WrapContents=false,BackColor=baseBg};
  logoBox.Size=new Size(36,36);
  logoBox.SizeMode=PictureBoxSizeMode.Zoom;
  logoBox.Margin=new Padding(2,8,10,0);
  logoBox.Image=NodiWaveIcon.RenderWaveBitmap(36,0f,false);
  var addUrlBtn=new ToolIconButton("Add URL","add",ShowAddUrlDialog,true,62);
  resumeBtn=new ToolIconButton("Resume","resume",()=>{var d=Selected();if(d!=null&&!d.Running&&d.Status!="Completed")Start(d);},false,56);
  pauseBtn=new ToolIconButton("Pause","pause",()=>{var d=Selected();if(d!=null&&d.Running)PauseItem(d);},false,52);
  stopAllBtn=new ToolIconButton("Stop All","stopall",PauseAll,false,56);
  openBtn=new ToolIconButton("Open","open",()=>{var d=Selected();if(d!=null&&d.Status=="Completed"&&File.Exists(d.FileName))Process.Start(d.FileName);},false,50);
  var folderBtn=new ToolIconButton("Folder","folder",()=>Process.Start(settings.DownloadFolder),false,54);
  deleteBtn=new ToolIconButton("Delete","remove",RemoveSelected,false,52);
  var accountBtn=new ToolIconButton("Account","account",ShowAccountDialog,false,58);
  var settingsBtn=new ToolIconButton("Settings","settings",ShowSettingsDialog,false,58);
  var updatesBtn=new ToolIconButton("Updates","updates",()=>CheckUpdates(true),false,58);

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

  var rightTools=new Panel{Dock=DockStyle.Right,Width=174,BackColor=baseBg};
  bridgeBadge.Location=new Point(6,12);
  bridgeBadge.Click+=(s,e)=>ShowAccountDialog();
  UpdateBridgeBadge();
  rightTools.Controls.Add(bridgeBadge);

  toolbarHost.Controls.Add(leftTools);
  toolbarHost.Controls.Add(rightTools);

  // Minimal bottom status bar (28px, soft-dark, top 1px border)
  var statusBar=new Panel{Dock=DockStyle.Bottom,Height=28,BackColor=baseBg,Padding=new Padding(12,0,12,0)};
  statusBar.Paint+=(s,e)=>{
   using(var p=new Pen(borderCol))e.Graphics.DrawLine(p,0,0,statusBar.Width,0);
  };
  statusLeft.Dock=DockStyle.Left;statusLeft.AutoSize=true;statusLeft.ForeColor=textSecondary;statusLeft.TextAlign=ContentAlignment.MiddleLeft;statusLeft.Font=statusBarFont;
  var rightStatus=new FlowLayoutPanel{Dock=DockStyle.Right,AutoSize=true,FlowDirection=FlowDirection.LeftToRight,WrapContents=false,BackColor=Color.Transparent,Padding=new Padding(0,3,0,0)};
  search.Font=statusBarFont;search.Margin=new Padding(0,0,8,0);
  search.Inner.AccessibleName="Search downloads";
  search.Inner.TextChanged+=(s,e)=>Filter();
  limit.Font=statusBarFont;limit.ItemHeight=16;
  limit.Items.AddRange(new object[]{"Unlimited","256 KB/s","1 MB/s","4 MB/s"});
  limit.SelectedIndex=Math.Max(0,Math.Min(3,settings.SpeedLimitIndex));
  limit.Width=96;limit.Margin=new Padding(0);
  limit.SelectedIndexChanged+=(s,e)=>{settings.SpeedLimitIndex=limit.SelectedIndex;settings.Save();UpdateStatusBar();};
  rightStatus.Controls.Add(search);
  rightStatus.Controls.Add(limit);
  statusBar.Controls.Add(statusLeft);
  statusBar.Controls.Add(rightStatus);

  var tips=new ToolTip();
  tips.SetToolTip(search,"Filter downloads by file name");
  tips.SetToolTip(limit,"Speed limit for new downloads");
  tips.SetToolTip(bridgeBadge,"Click to manage Nodi Account & Bridge");

  // Main body: Left Sidebar + Right Download Grid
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
   using(var b=new SolidBrush(Color.FromArgb(36,39,45)))e.Graphics.FillRectangle(b,e.Bounds);
   using(var p=new Pen(borderCol))e.Graphics.DrawLine(p,e.Bounds.Left,e.Bounds.Bottom-1,e.Bounds.Right,e.Bounds.Bottom-1);
   TextRenderer.DrawText(e.Graphics,e.Header.Text,headerFont,Rectangle.Inflate(e.Bounds,-10,0),textSecondary,TextFormatFlags.VerticalCenter);
  };
  list.DrawItem+=(sender,e)=>{if(list.View!=View.Details)e.DrawDefault=true;};
  list.DrawSubItem+=(sender,e)=>{
   bool selected=e.Item.Selected;
   bool hovered=!selected&&e.ItemIndex==list.HoverIndex;
   Color bg=selected?Color.FromArgb(48,64,60):(hovered?Color.FromArgb(44,47,54):surfaceBg);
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
    TextRenderer.DrawText(e.Graphics,e.SubItem.Text,Font,tr,textPrimary,TextFormatFlags.VerticalCenter|TextFormatFlags.EndEllipsis|TextFormatFlags.SingleLine);
    return;
   }
   if(e.ColumnIndex==2&&d!=null){
    e.Graphics.SmoothingMode=SmoothingMode.AntiAlias;
    string st=d.Status=="Completed"?"Complete":d.Status;
    Color stCol=d.Status=="Completed"?greenComplete:(d.Running?mintAccent:(d.Status=="Paused"||d.Status=="Queued"?Color.FromArgb(245,185,96):Color.FromArgb(242,138,138)));
    double pctVal=d.Status=="Completed"?100.0:(d.Total>0?Math.Min(100.0,100.0*d.Done/Math.Max(1,d.Total)):0.0);
    string pctText=pctVal.ToString("0.0")+"%";
    var topR=new Rectangle(e.Bounds.X+10,e.Bounds.Y+5,Math.Max(10,e.Bounds.Width-20),17);
    TextRenderer.DrawText(e.Graphics,st,statusFont,topR,stCol,TextFormatFlags.Left|TextFormatFlags.VerticalCenter|TextFormatFlags.EndEllipsis|TextFormatFlags.SingleLine);
    TextRenderer.DrawText(e.Graphics,pctText,pctFont,topR,textSecondary,TextFormatFlags.Right|TextFormatFlags.VerticalCenter|TextFormatFlags.SingleLine);
    var barR=new Rectangle(e.Bounds.X+10,e.Bounds.Y+26,Math.Max(10,e.Bounds.Width-20),6);
    using(var trackPath=Rounded(barR.Width,barR.Height,6))
    using(var trackBrush=new SolidBrush(borderCol)){
     e.Graphics.TranslateTransform(barR.X,barR.Y);
     e.Graphics.FillPath(trackBrush,trackPath);
     e.Graphics.ResetTransform();
    }
    int fillW=(int)Math.Round(barR.Width*pctVal/100.0);
    if(fillW>=4){
     using(var fillPath=Rounded(fillW,barR.Height,6))
     using(var fillBrush=new SolidBrush(d.Status=="Completed"?greenComplete:mintAccent)){
      e.Graphics.TranslateTransform(barR.X,barR.Y);
      e.Graphics.FillPath(fillBrush,fillPath);
      e.Graphics.ResetTransform();
     }
    }
    return;
   }
   Color col=e.ColumnIndex==1||e.ColumnIndex==5?Color.FromArgb(204,212,222):textSecondary;
   TextRenderer.DrawText(e.Graphics,e.SubItem.Text,Font,Rectangle.Inflate(e.Bounds,-10,0),col,TextFormatFlags.VerticalCenter|TextFormatFlags.EndEllipsis|TextFormatFlags.SingleLine);
  };
  list.SmallImageList=new ImageList{ImageSize=new Size(1,44)};
  list.View=View.Details;list.MultiSelect=false;list.FullRowSelect=true;
  list.BackColor=surfaceBg;list.ForeColor=textPrimary;
  list.Columns.Add("File Name",270);
  list.Columns.Add("Size",95);
  list.Columns.Add("Status / Progress",195);
  list.Columns.Add("Time Left",85);
  list.Columns.Add("Transfer Rate",95);
  list.Columns.Add("Date",110);
  list.Resize+=(s,e)=>list.Columns[0].Width=Math.Max(180,list.ClientSize.Width-585);
  list.SelectedIndexChanged+=(s,e)=>SyncButtons();
  list.DoubleClick+=(s,e)=>{
   var item=Selected();
   if(item==null)return;
   if(item.Status=="Completed"&&File.Exists(item.FileName))Process.Start(item.FileName);
   else ShowDetailsDialog(item);
  };

  // Row context menu (soft-dark)
  rowMenu.Renderer=new ToolStripProfessionalRenderer(new SoftDarkMenuColors());
  rowMenu.ForeColor=textPrimary;
  rowMenu.Items.Add("Resume / Retry",null,(s,e)=>{var d=Selected();if(d!=null&&!d.Running&&d.Status!="Completed")Start(d);});
  rowMenu.Items.Add("Pause",null,(s,e)=>{var d=Selected();if(d!=null&&d.Running)PauseItem(d);});
  rowMenu.Items.Add(new ToolStripSeparator());
  rowMenu.Items.Add("Open File",null,(s,e)=>{var d=Selected();if(d!=null&&d.Status=="Completed"&&File.Exists(d.FileName))Process.Start(d.FileName);});
  rowMenu.Items.Add("Open Folder",null,(s,e)=>{var d=Selected();string dir=d!=null?Path.GetDirectoryName(d.FileName):settings.DownloadFolder;if(Directory.Exists(dir))Process.Start(dir);});
  rowMenu.Items.Add("Copy URL",null,(s,e)=>{var d=Selected();if(d!=null)try{Clipboard.SetText(d.Url.AbsoluteUri);}catch{}});
  rowMenu.Items.Add("Download Details...",null,(s,e)=>ShowDetailsDialog(Selected()));
  rowMenu.Items.Add(new ToolStripSeparator());
  rowMenu.Items.Add("Delete",null,(s,e)=>RemoveSelected());
  list.ContextMenuStrip=rowMenu;

  emptyHint.Text="No downloads yet\nClick Add URL above or send a link from your browser.";
  emptyHint.ForeColor=textSecondary;emptyHint.BackColor=surfaceBg;emptyHint.TextAlign=ContentAlignment.MiddleCenter;
  emptyHint.Dock=DockStyle.Fill;emptyHint.Font=Font;

  listHost.Controls.Add(list);
  listHost.Controls.Add(emptyHint);
  body.Controls.Add(listHost);
  body.Controls.Add(sidebar);

  Controls.Add(body);
  Controls.Add(statusBar);
  Controls.Add(toolbarHost);
  Controls.Add(menuStrip);

  // System Tray (NotifyIcon) with circular animated Nodi wave icon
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

  waveTimer.Interval=180;
  waveTimer.Tick+=(s,e)=>{
   if(IsDisposed)return;
   bool active=downloads.Exists(d=>d.Running);
   waveTimer.Interval=active?110:260;
   waveFrame=(waveFrame+1)%16;
   Icon=waveIcons.GetTaskbarFrame(waveFrame,active);
   trayIcon.Icon=waveIcons.GetTrayFrame(waveFrame,active);
   if(Visible&&WindowState!=FormWindowState.Minimized){
    var old=logoBox.Image;
    logoBox.Image=NodiWaveIcon.RenderWaveBitmap(36,(float)(waveFrame*(Math.PI*2.0/16.0)),active);
    if(old!=null)old.Dispose();
   }
  };

  fadeTimer.Interval=16;
  fadeTimer.Tick+=(s,e)=>{
   if(Opacity<1.0)Opacity=Math.Min(1.0,Opacity+0.14);
   else fadeTimer.Stop();
  };

  foreach(string file in Directory.GetFiles(records,"*.dat")){
   try{Attach(Download.Load(file));}catch(Exception){Text="NodiDM · Some records could not be read";}
  }
  SyncButtons();
  UpdateStatusBar();
  timer.Interval=500;
  timer.Tick+=(s,e)=>RefreshQueue();
  watcher.Path=Shared.Inbox;watcher.Filter="*.job";watcher.SynchronizingObject=this;
  watcher.Created+=(s,e)=>RefreshQueue();
  watcher.Renamed+=(s,e)=>RefreshQueue();
  watcher.Error+=(s,e)=>timer.Start();
  var updateTimer=new System.Windows.Forms.Timer{Interval=7200000};
  updateTimer.Tick+=(s,e)=>{if(settings.AutoCheckUpdates)CheckUpdates(false);};
  Shown+=(s,e)=>{try{RegisterFirefoxBridge();}catch{}fadeTimer.Start();waveTimer.Start();updateTimer.Start();watcher.EnableRaisingEvents=true;RefreshQueue();if(settings.AutoCheckUpdates)CheckUpdates(false);};
  FormClosed+=(s,e)=>{
   watcher.Dispose();timer.Dispose();updateTimer.Dispose();waveTimer.Dispose();fadeTimer.Dispose();
   trayIcon.Visible=false;trayIcon.Dispose();trayMenu.Dispose();rowMenu.Dispose();
   headerFont.Dispose();badgeFont.Dispose();statusFont.Dispose();pctFont.Dispose();statusBarFont.Dispose();
   if(logoBox.Image!=null){logoBox.Image.Dispose();logoBox.Image=null;}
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
 void PauseItem(Download d){
  if(d==null||!d.Running)return;
  d.Paused=true;
  try{if(d.ActiveProc!=null&&!d.ActiveProc.HasExited)d.ActiveProc.Kill();}catch{}
 }
 void PauseAll(){foreach(var d in downloads)PauseItem(d);}
 void ResumeAll(){foreach(var d in downloads)if(!d.Running&&d.Status!="Completed")Start(d);}
 void RemoveSelected(){
  var item=Selected();
  if(item==null)return;
  if(item.Status=="Completed"){
   if(!AskSoft("Delete from list","Remove this entry from the list? (The downloaded file on disk will be kept.)",true))return;
   Remove(item);return;
  }
  if(!AskSoft("NodiDM","Cancel and remove this partial download?",true))return;
  item.Cancelled=true;item.Paused=true;
  try{if(item.ActiveProc!=null&&!item.ActiveProc.HasExited)item.ActiveProc.Kill();}catch{}
  if(!item.Running)Remove(item);
 }
 int CountForCategory(string key){
  if(key=="All")return downloads.Count;
  if(key=="Unfinished")return downloads.FindAll(d=>d.Status!="Completed").Count;
  if(key=="Finished")return downloads.FindAll(d=>d.Status=="Completed").Count;
  return downloads.FindAll(d=>(d.Category??"Other")==key).Count;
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
  pauseBtn.Enabled=d!=null&&d.Running;
  resumeBtn.Enabled=d!=null&&!d.Running&&d.Status!="Completed";
  stopAllBtn.Enabled=downloads.Exists(x=>x.Running);
  openBtn.Enabled=d!=null&&d.Status=="Completed"&&File.Exists(d.FileName);
  deleteBtn.Enabled=d!=null;
  emptyHint.Visible=list.Items.Count==0;
  sidebar.Invalidate();
 }
 void UpdateStatusBar(){
  int active=0;
  long totalRate=0;
  foreach(var d in downloads){
   if(d.Running){active++;totalRate+=d.Rate;}
  }
  string spd=(totalRate/1024.0).ToString("0")+" KB/sec";
  statusLeft.Text=downloads.Count+" items  |  "+active+" active  |  "+spd;
  string trayText=active>0?("NodiDM · "+active+" active · "+spd):"NodiDM · Ready";
  trayIcon.Text=trayText.Length>63?trayText.Substring(0,63):trayText;
 }
 void Filter(){
  list.BeginUpdate();
  list.Items.Clear();
  foreach(var item in downloads)
   if(MatchesCategory(item)&&item.Row.Text.IndexOf(search.Text,StringComparison.OrdinalIgnoreCase)>=0)list.Items.Insert(0,item.Row);
  list.EndUpdate();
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
   if(File.Exists(item.Partial))File.Delete(item.Partial);
   if(File.Exists(item.Record))File.Delete(item.Record);
   downloads.Remove(item);
   Filter();
  }catch(IOException){item.Status="Could not remove partial file";}
 }
 Download Selected(){return list.SelectedItems.Count==0?null:(Download)list.SelectedItems[0].Tag;}
 bool Add(string text,string forcedCategory=null){
  try{
   Uri url=Shared.Parse(text);
   if(downloads.Exists(d=>d.Url==url&&d.Running))return true;
   string name=Path.GetFileName(Uri.UnescapeDataString(url.AbsolutePath));
   if(String.IsNullOrEmpty(name)||!name.Contains("."))name=url.Host+"-media.mp4";
   foreach(char c in Path.GetInvalidFileNameChars())name=name.Replace(c,'_');
   if(name.Length>120)name=Guid.NewGuid().ToString("N")+Path.GetExtension(name);
   string cat=!String.IsNullOrEmpty(forcedCategory)?forcedCategory:Categories.ForFile(name);
   string catDir=Path.Combine(settings.DownloadFolder,cat);
   Directory.CreateDirectory(catDir);
   string file=Path.Combine(catDir,name);
   if(File.Exists(file)||File.Exists(file+".part")||downloads.Exists(d=>d.FileName==file))
    file=Path.Combine(catDir,Guid.NewGuid().ToString("N").Substring(0,8)+"-"+name);
   var item=new Download{Url=url,FileName=file,Category=cat,Record=Path.Combine(records,Guid.NewGuid().ToString("N")+".dat"),AddedAt=DateTime.Now};
   item.Save();Attach(item);Start(item);
   return true;
  }catch(Exception ex){AskSoft("NodiDM",ex.Message,false);return false;}
 }
 async void Start(Download item){
  if(item.Running||item.Cancelled||closing)return;
  if(downloads.FindAll(d=>d.Running).Count>=settings.MaxConcurrent){item.Status="Queued";return;}
  item.SpeedLimit=new[]{0,262144,1048576,4194304}[limit.SelectedIndex];
  item.Running=true;timer.Start();item.Paused=false;item.Status="Downloading";SyncButtons();UpdateStatusBar();
  try{
   await Task.Run(()=>item.Run());
   item.Status=item.Paused?"Paused":"Completed";
   if(item.Status=="Completed"&&(!Visible||WindowState==FormWindowState.Minimized))
    trayIcon.ShowBalloonTip(3000,"Download Completed",Path.GetFileName(item.FileName),ToolTipIcon.Info);
  }catch(Exception ex){item.Status=item.Paused?"Paused":ex.Message;}
  finally{
   item.Running=false;item.Rate=0;
   if(item.Cancelled)Remove(item);
   else try{item.Save();}catch(Exception){item.Status="Queue save failed";}
   RefreshQueue();
   if(closing&&!downloads.Exists(d=>d.Running)){realExit=true;Close();}
   else if(!closing){
    var next=downloads.Find(d=>d.Status=="Queued"&&!d.Running);
    if(next!=null)Start(next);
   }
  }
 }
 void RefreshQueue(){
  if(IsDisposed||closing)return;
  string[] pending;
  try{pending=Directory.GetFiles(Shared.Inbox,"*.job");}
  catch(IOException){pending=new string[0];}
  foreach(string file in pending){
   try{
    string url=Encoding.UTF8.GetString(ProtectedData.Unprotect(File.ReadAllBytes(file),null,DataProtectionScope.CurrentUser));
    File.Delete(file);
    Add(url);
    RestoreFromTray();
   }catch(IOException){}catch(CryptographicException){Text="NodiDM · Invalid request";}
  }
  foreach(var d in downloads){
   string dispName=Path.GetFileName(d.FileName);
   if(!String.IsNullOrEmpty(dispName)&&d.Row.Text!=dispName)d.Row.Text=dispName;
   d.Row.SubItems[1].Text=d.Total>100?FormatSize(d.Total):(d.Done>100?FormatSize(d.Done):"—");
   d.Row.SubItems[2].Text=d.Status;
   string eta="",spd="";
   if(d.Rate>0){
    spd=(d.Rate/1024.0).ToString("0")+" KB/s";
    if(d.Total>d.Done&&d.Total>100){
     long secs=(d.Total-d.Done)/d.Rate;
     eta=TimeSpan.FromSeconds(Math.Min(secs,86399)).ToString(secs>=3600?@"h\:mm\:ss":@"m\:ss");
    }
   }
   d.Row.SubItems[3].Text=eta;
   d.Row.SubItems[4].Text=spd;
   d.Row.SubItems[5].Text=d.AddedAt.ToString("dd MMM, HH:mm");
  }
  list.Invalidate();
  SyncButtons();
  UpdateStatusBar();
  if(!downloads.Exists(d=>d.Running))timer.Stop();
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
  using(var dialog=new Form{Text="About NodiDM",Size=new Size(360,350),FormBorderStyle=FormBorderStyle.FixedDialog,MaximizeBox=false,MinimizeBox=false,BackColor=dialogBg,ForeColor=textPrimary,StartPosition=FormStartPosition.CenterParent,Font=Font,Icon=waveIcons.GetTaskbarFrame(0,false),KeyPreview=true}){
   dialog.KeyDown+=(s,e)=>{if(e.KeyCode==Keys.Escape)dialog.Close();};
   var body=new FlowLayoutPanel{Dock=DockStyle.Fill,FlowDirection=FlowDirection.TopDown,Padding=new Padding(20),WrapContents=false};
   var header=new FlowLayoutPanel{AutoSize=true,FlowDirection=FlowDirection.LeftToRight,WrapContents=false,Margin=new Padding(0,0,0,14)};
   var pic=new PictureBox{Size=new Size(40,40),SizeMode=PictureBoxSizeMode.Zoom,Image=NodiWaveIcon.RenderWaveBitmap(40,0.4f,true),Margin=new Padding(0,0,10,0)};
   var titleFont=new Font("Segoe UI Semibold",14f);
   header.Controls.Add(pic);
   header.Controls.Add(new Label{Text="NodiDM  ·  "+Shared.Version,AutoSize=true,ForeColor=mintAccent,Font=titleFont,Margin=new Padding(0,7,0,0)});
   body.Controls.Add(header);
   foreach(var item in new[]{"Android APK","Firefox extension","Windows EXE","Source code"}){
    string link="https://github.com/bdtechinfo/Nodi-Browser";
    if(item=="Android APK")link+="/releases/latest";
    if(item=="Firefox extension")link+="/tree/main/Firefox_Extensions";
    if(item=="Windows EXE")link+="/releases";
    body.Controls.Add(new SoftButton(item,false,()=>Process.Start(link)){Width=302,Height=36,Margin=new Padding(0,0,0,8)});
   }
   dialog.FormClosed+=(s,e)=>{if(pic.Image!=null)pic.Image.Dispose();titleFont.Dispose();};
   dialog.Controls.Add(body);
   dialog.ShowDialog(this);
  }
 }
 [STAThread] static void Main(string[] args){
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
