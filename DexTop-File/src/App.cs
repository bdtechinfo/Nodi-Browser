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
  if(File.Exists(item.FileName))item.Done=new FileInfo(item.FileName).Length;
  else if(item.SegDone!=null){long s=0;foreach(long x in item.SegDone)s+=x;item.Done=s;}
  else item.Done=File.Exists(item.Partial)?new FileInfo(item.Partial).Length:0;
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
   // Smart Fallback: auto-install yt-dlp if needed and download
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
   if(File.Exists(FileName)){Total=Done=new FileInfo(FileName).Length;}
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

sealed class PillButton : Control {
 bool hovered,pressed;
 readonly bool primary;
 static readonly Color BaseBg=Color.FromArgb(32,34,38);
 static readonly Color PanelBg=Color.FromArgb(43,46,51);
 static readonly Color TileBg=Color.FromArgb(55,58,64);
 static readonly Color HoverBg=Color.FromArgb(55,71,65);
 static readonly Color Mint=Color.FromArgb(161,227,207);
 static readonly Color MintHover=Color.FromArgb(182,237,220);
 static readonly Color Muted=Color.FromArgb(130,136,146);

 public PillButton(string text,bool isPrimary,Action onClick){
  Text=text;primary=isPrimary;
  Size=new Size(104,38);
  Cursor=Cursors.Hand;
  SetStyle(ControlStyles.AllPaintingInWmPaint|ControlStyles.UserPaint|ControlStyles.OptimizedDoubleBuffer|ControlStyles.ResizeRedraw,true);
  Click+=(s,e)=>{if(Enabled)onClick();};
 }
 protected override void OnMouseEnter(EventArgs e){hovered=true;Invalidate();base.OnMouseEnter(e);}
 protected override void OnMouseLeave(EventArgs e){hovered=false;pressed=false;Invalidate();base.OnMouseLeave(e);}
 protected override void OnMouseDown(MouseEventArgs e){if(e.Button==MouseButtons.Left){pressed=true;Invalidate();}base.OnMouseDown(e);}
 protected override void OnMouseUp(MouseEventArgs e){pressed=false;Invalidate();base.OnMouseUp(e);}
 protected override void OnEnabledChanged(EventArgs e){Cursor=Enabled?Cursors.Hand:Cursors.Default;Invalidate();base.OnEnabledChanged(e);}
 protected override void OnPaint(PaintEventArgs e){
  e.Graphics.SmoothingMode=SmoothingMode.AntiAlias;
  Color bg=!Enabled?Color.FromArgb(38,40,45):primary?(pressed?Mint:(hovered?MintHover:Mint)):(pressed?TileBg:(hovered?HoverBg:PanelBg));
  Color fg=!Enabled?Muted:(primary?BaseBg:Mint);
  var rect=new Rectangle(0,0,Width-1,Height-1);
  using(var path=Nodi.Rounded(rect.Width,rect.Height,12))
  using(var brush=new SolidBrush(bg))
   e.Graphics.FillPath(brush,path);
  TextRenderer.DrawText(e.Graphics,Text,Font,ClientRectangle,fg,TextFormatFlags.HorizontalCenter|TextFormatFlags.VerticalCenter|TextFormatFlags.SingleLine);
 }
}

class Nodi : Form {
 readonly BufferedListView list=new BufferedListView();
 readonly TextBox input=new TextBox();
 readonly List<Download> downloads=new List<Download>();
 readonly string folder=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.UserProfile),"Downloads","NodiDM");
 readonly Color baseBg=Color.FromArgb(32,34,38);
 readonly Color mint=Color.FromArgb(161,227,207);
 readonly Color panel=Color.FromArgb(43,46,51);
 readonly Color tile=Color.FromArgb(55,58,64);
 readonly Color muted=Color.FromArgb(186,192,202);
 readonly string records=Path.Combine(Shared.Inbox,"..","Queue");
 readonly FileSystemWatcher watcher=new FileSystemWatcher();
 readonly ComboBox limit=new ComboBox();
 readonly TextBox search=new TextBox();
 readonly Label emptyHint=new Label();
 readonly System.Windows.Forms.Timer timer=new System.Windows.Forms.Timer();
 PillButton pauseBtn,resumeBtn,openBtn,cancelBtn;

 public static GraphicsPath Rounded(int w,int h,int r){
  var shape=new GraphicsPath();
  shape.AddArc(0,0,r,r,180,90);
  shape.AddArc(w-r,0,r,r,270,90);
  shape.AddArc(w-r,h-r,r,r,0,90);
  shape.AddArc(0,h-r,r,r,90,90);
  shape.CloseFigure();
  return shape;
 }
 protected override void OnPaintBackground(PaintEventArgs e){
  if(ClientSize.Width==0||ClientSize.Height==0)return;
  using(var brush=new LinearGradientBrush(ClientRectangle,baseBg,Color.FromArgb(38,54,53),90f))
   e.Graphics.FillRectangle(brush,ClientRectangle);
 }
 bool AskDark(string title,string message,bool confirm){
  using(var dlg=new Form{Text=title,Size=new Size(420,195),FormBorderStyle=FormBorderStyle.FixedDialog,MaximizeBox=false,MinimizeBox=false,BackColor=baseBg,ForeColor=ForeColor,StartPosition=FormStartPosition.CenterParent,Font=Font}){
   var root=new Panel{Dock=DockStyle.Fill,Padding=new Padding(18)};
   var lbl=new Label{Text=message,Dock=DockStyle.Fill,ForeColor=ForeColor,Font=new Font("Segoe UI",10)};
   var bar=new FlowLayoutPanel{Dock=DockStyle.Bottom,Height=46,FlowDirection=FlowDirection.RightToLeft,WrapContents=false};
   bool yes=false;
   var ok=new PillButton(confirm?"Confirm":"OK",true,()=>{yes=true;dlg.Close();});
   bar.Controls.Add(ok);
   if(confirm){
    var no=new PillButton("Cancel",false,()=>dlg.Close());
    bar.Controls.Add(no);
   }
   dlg.KeyPreview=true;
   dlg.KeyDown+=(s,e)=>{if(e.KeyCode==Keys.Escape)dlg.Close();if(e.KeyCode==Keys.Enter){yes=true;dlg.Close();}};
   root.Controls.Add(lbl);root.Controls.Add(bar);dlg.Controls.Add(root);
   dlg.ShowDialog(this);
   return yes;
  }
 }
 Nodi(){
  DoubleBuffered=true;
  AutoScaleMode=AutoScaleMode.Dpi;
  Text="NodiDM  ·  "+Shared.Version;
  BackColor=baseBg;
  ForeColor=Color.FromArgb(242,244,246);
  Font=new Font("Segoe UI",10);
  Icon=Icon.ExtractAssociatedIcon(Application.ExecutablePath);
  Size=new Size(980,590);
  MinimumSize=new Size(820,420);
  StartPosition=FormStartPosition.CenterScreen;
  Padding=new Padding(16);
  Directory.CreateDirectory(folder);
  Directory.CreateDirectory(Shared.Inbox);
  Directory.CreateDirectory(records);

  var top=new TableLayoutPanel{Dock=DockStyle.Top,Height=54,ColumnCount=7,BackColor=Color.Transparent};
  top.ColumnStyles.Add(new ColumnStyle(SizeType.Absolute,44));
  top.ColumnStyles.Add(new ColumnStyle(SizeType.Absolute,106));
  top.ColumnStyles.Add(new ColumnStyle(SizeType.Percent,100));
  top.ColumnStyles.Add(new ColumnStyle(SizeType.Absolute,114));
  top.ColumnStyles.Add(new ColumnStyle(SizeType.Absolute,150));
  top.ColumnStyles.Add(new ColumnStyle(SizeType.Absolute,96));
  top.ColumnStyles.Add(new ColumnStyle(SizeType.Absolute,0));

  var logo=new PictureBox{Image=Icon.ToBitmap(),SizeMode=PictureBoxSizeMode.Zoom,Dock=DockStyle.Fill,Margin=new Padding(0,6,6,6)};
  var brand=new Label{Text="NodiDM",ForeColor=mint,Font=new Font("Segoe UI Semibold",15),Dock=DockStyle.Fill,TextAlign=ContentAlignment.MiddleLeft};
  input.Dock=DockStyle.Fill;input.BackColor=tile;input.ForeColor=ForeColor;input.BorderStyle=BorderStyle.FixedSingle;
  input.Margin=new Padding(4,12,8,8);input.AccessibleName="Video URL";
  input.KeyDown+=(s,e)=>{if(e.KeyCode==Keys.Enter){e.SuppressKeyPress=true;if(Add(input.Text))input.Clear();}};
  var dlBtn=new PillButton("Download",true,()=>{if(Add(input.Text))input.Clear();}){Dock=DockStyle.Fill,Margin=new Padding(0,7,8,7)};
  search.Dock=DockStyle.Fill;search.BackColor=tile;search.ForeColor=ForeColor;search.BorderStyle=BorderStyle.FixedSingle;
  search.Margin=new Padding(0,12,8,8);search.AccessibleName="Search downloads";
  search.TextChanged+=(s,e)=>Filter();
  var aboutBtn=new PillButton("About",false,About){Dock=DockStyle.Fill,Margin=new Padding(0,7,0,7)};

  top.Controls.Add(logo,0,0);
  top.Controls.Add(brand,1,0);
  top.Controls.Add(input,2,0);
  top.Controls.Add(dlBtn,3,0);
  top.Controls.Add(search,4,0);
  top.Controls.Add(aboutBtn,5,0);

  var tips=new ToolTip();
  tips.SetToolTip(input,"Paste a video URL and press Enter");
  tips.SetToolTip(search,"Filter downloads by name");
  tips.SetToolTip(limit,"Speed limit for new downloads");

  var bottom=new FlowLayoutPanel{Dock=DockStyle.Bottom,Height=54,Padding=new Padding(0,8,0,0),BackColor=Color.Transparent,WrapContents=false};
  pauseBtn=new PillButton("Pause",false,()=>{var d=Selected();if(d!=null&&d.Running){d.Paused=true;try{if(d.ActiveProc!=null&&!d.ActiveProc.HasExited)d.ActiveProc.Kill();}catch{}}});
  resumeBtn=new PillButton("Resume / Retry",false,()=>{var d=Selected();if(d!=null&&!d.Running&&d.Status!="Completed")Start(d);}){Width=124};
  openBtn=new PillButton("Open",false,()=>{var d=Selected();if(d!=null&&d.Status=="Completed"&&File.Exists(d.FileName))Process.Start(d.FileName);});
  var folderBtn=new PillButton("Folder",false,()=>Process.Start(folder));
  cancelBtn=new PillButton("Remove",false,()=>{
   var item=Selected();
   if(item==null)return;
   if(item.Status=="Completed"){
    if(!AskDark("Remove from list","Remove this entry from the list? (The downloaded file on disk will be kept.)",true))return;
    Remove(item);return;
   }
   if(!AskDark("NodiDM","Cancel and remove this partial download?",true))return;
   item.Cancelled=true;item.Paused=true;
   try{if(item.ActiveProc!=null&&!item.ActiveProc.HasExited)item.ActiveProc.Kill();}catch{}
   if(!item.Running)Remove(item);
  });
  var updatesBtn=new PillButton("Updates",false,()=>CheckUpdates(true));

  limit.DropDownStyle=ComboBoxStyle.DropDownList;
  limit.DrawMode=DrawMode.OwnerDrawFixed;
  limit.FlatStyle=FlatStyle.Flat;
  limit.BackColor=tile;limit.ForeColor=ForeColor;
  limit.Items.AddRange(new object[]{"Unlimited","256 KB/s","1 MB/s","4 MB/s"});
  limit.SelectedIndex=0;limit.Width=118;limit.ItemHeight=28;
  limit.Margin=new Padding(6,6,6,0);
  limit.DrawItem+=(s,e)=>{
   if(e.Index<0)return;
   bool sel=(e.State&DrawItemState.Selected)!=0;
   using(var b=new SolidBrush(sel?Color.FromArgb(55,71,65):tile))e.Graphics.FillRectangle(b,e.Bounds);
   TextRenderer.DrawText(e.Graphics,limit.Items[e.Index].ToString(),Font,Rectangle.Inflate(e.Bounds,-6,0),sel?mint:ForeColor,TextFormatFlags.VerticalCenter);
  };

  foreach(Control c in new Control[]{pauseBtn,resumeBtn,openBtn,folderBtn,cancelBtn,limit,updatesBtn}){
   if(c is PillButton)c.Margin=new Padding(0,0,8,0);
   bottom.Controls.Add(c);
  }

  var center=new Panel{Dock=DockStyle.Fill,Padding=new Padding(0,8,0,4),BackColor=Color.Transparent};
  list.Dock=DockStyle.Fill;
  list.BorderStyle=BorderStyle.None;
  list.HeaderStyle=ColumnHeaderStyle.Nonclickable;
  list.OwnerDraw=true;
  list.DrawColumnHeader+=(sender,e)=>{
   using(var brush=new SolidBrush(tile))e.Graphics.FillRectangle(brush,e.Bounds);
   TextRenderer.DrawText(e.Graphics,e.Header.Text,new Font("Segoe UI Semibold",9.5f),Rectangle.Inflate(e.Bounds,-10,0),mint,TextFormatFlags.VerticalCenter);
  };
  list.DrawItem+=(sender,e)=>{if(list.View!=View.Details)e.DrawDefault=true;};
  list.DrawSubItem+=(sender,e)=>{
   bool selected=e.Item.Selected;
   bool hovered=!selected&&e.ItemIndex==list.HoverIndex;
   Color bg=selected?Color.FromArgb(55,71,65):(hovered?Color.FromArgb(50,54,60):panel);
   using(var brush=new SolidBrush(bg))e.Graphics.FillRectangle(brush,e.Bounds);
   var d=e.Item.Tag as Download;
   if(e.ColumnIndex==2&&d!=null&&d.Total>0){
    var barRect=new Rectangle(e.Bounds.X+8,e.Bounds.Y+e.Bounds.Height-8,Math.Max(10,e.Bounds.Width-16),4);
    using(var track=new SolidBrush(tile))e.Graphics.FillRectangle(track,barRect);
    int fillW=(int)Math.Min(barRect.Width,barRect.Width*d.Done/Math.Max(1,d.Total));
    using(var fill=new SolidBrush(mint))e.Graphics.FillRectangle(fill,barRect.X,barRect.Y,fillW,barRect.Height);
   }
   var color=e.ColumnIndex==1&&e.SubItem.Text=="Completed"?mint:(e.ColumnIndex==3?muted:ForeColor);
   var textRect=e.ColumnIndex==2&&d!=null&&d.Total>0?new Rectangle(e.Bounds.X+8,e.Bounds.Y+2,e.Bounds.Width-16,e.Bounds.Height-10):Rectangle.Inflate(e.Bounds,-8,0);
   TextRenderer.DrawText(e.Graphics,e.SubItem.Text,Font,textRect,color,
    TextFormatFlags.VerticalCenter|TextFormatFlags.EndEllipsis|TextFormatFlags.SingleLine);
  };
  list.SmallImageList=new ImageList{ImageSize=new Size(1,40)};
  list.View=View.Details;list.MultiSelect=false;list.FullRowSelect=true;
  list.BackColor=panel;list.ForeColor=ForeColor;
  list.Columns.Add("File",270);
  list.Columns.Add("Status",190);
  list.Columns.Add("Progress",180);
  list.Columns.Add("Speed · ETA",165);
  list.Columns.Add("Category",95);
  list.Resize+=(s,e)=>list.Columns[0].Width=Math.Max(160,list.ClientSize.Width-635);
  list.SelectedIndexChanged+=(s,e)=>SyncButtons();
  list.DoubleClick+=(s,e)=>{
   var item=Selected();
   if(item!=null&&item.Status=="Completed"&&File.Exists(item.FileName))Process.Start(item.FileName);
  };

  emptyHint.Text="No downloads yet\nPaste a video URL above or send one from Chrome, Edge, or Firefox.";
  emptyHint.ForeColor=muted;emptyHint.BackColor=panel;emptyHint.TextAlign=ContentAlignment.MiddleCenter;
  emptyHint.Dock=DockStyle.Fill;emptyHint.Font=new Font("Segoe UI",10.5f);

  center.Controls.Add(list);
  center.Controls.Add(emptyHint);
  Controls.Add(center);
  Controls.Add(bottom);
  Controls.Add(top);

  foreach(string file in Directory.GetFiles(records,"*.dat")){
   try{Attach(Download.Load(file));}catch(Exception){Text="NodiDM · Some records could not be read";}
  }
  SyncButtons();
  timer.Interval=750;
  timer.Tick+=(s,e)=>RefreshQueue();
  watcher.Path=Shared.Inbox;watcher.Filter="*.job";watcher.SynchronizingObject=this;
  watcher.Created+=(s,e)=>RefreshQueue();
  watcher.Renamed+=(s,e)=>RefreshQueue();
  watcher.Error+=(s,e)=>timer.Start();
  var updateTimer=new System.Windows.Forms.Timer{Interval=7200000};
  updateTimer.Tick+=(s,e)=>CheckUpdates(false);
  Shown+=(s,e)=>{updateTimer.Start();watcher.EnableRaisingEvents=true;RefreshQueue();CheckUpdates(false);};
  FormClosed+=(s,e)=>{watcher.Dispose();timer.Dispose();updateTimer.Dispose();};
  FormClosing+=(s,e)=>{
   if(downloads.Exists(d=>d.Running)){
    foreach(var d in downloads)d.Paused=true;
    e.Cancel=true;Text="NodiDM · Pausing downloads";closing=true;
   }
  };
 }
 bool closing;
 void SyncButtons(){
  var d=Selected();
  pauseBtn.Enabled=d!=null&&d.Running;
  resumeBtn.Enabled=d!=null&&!d.Running&&d.Status!="Completed";
  openBtn.Enabled=d!=null&&d.Status=="Completed"&&File.Exists(d.FileName);
  cancelBtn.Enabled=d!=null;
  emptyHint.Visible=list.Items.Count==0;
 }
 void Filter(){
  list.BeginUpdate();
  list.Items.Clear();
  foreach(var item in downloads)
   if(item.Row.Text.IndexOf(search.Text,StringComparison.OrdinalIgnoreCase)>=0)list.Items.Insert(0,item.Row);
  list.EndUpdate();
  SyncButtons();
 }
 void Attach(Download item){
  item.Row=new ListViewItem(new[]{Path.GetFileName(item.FileName),item.Status,"","",item.Category??"Other"}){Tag=item};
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
 bool Add(string text){
  try{
   Uri url=Shared.Parse(text);
   if(downloads.Exists(d=>d.Url==url&&d.Running))return true;
   string name=Path.GetFileName(Uri.UnescapeDataString(url.AbsolutePath));
   if(String.IsNullOrEmpty(name)||!name.Contains("."))name=url.Host+"-media.mp4";
   foreach(char c in Path.GetInvalidFileNameChars())name=name.Replace(c,'_');
   if(name.Length>120)name=Guid.NewGuid().ToString("N")+Path.GetExtension(name);
   string cat=Categories.ForFile(name);
   string catDir=Path.Combine(folder,cat);
   Directory.CreateDirectory(catDir);
   string file=Path.Combine(catDir,name);
   if(File.Exists(file)||File.Exists(file+".part")||downloads.Exists(d=>d.FileName==file))
    file=Path.Combine(catDir,Guid.NewGuid().ToString("N").Substring(0,8)+"-"+name);
   var item=new Download{Url=url,FileName=file,Category=cat,Record=Path.Combine(records,Guid.NewGuid().ToString("N")+".dat")};
   item.Save();Attach(item);Start(item);
   return true;
  }catch(Exception ex){AskDark("NodiDM",ex.Message,false);return false;}
 }
 async void Start(Download item){
  if(item.Running||item.Cancelled||closing)return;
  if(downloads.FindAll(d=>d.Running).Count>=3){item.Status="Queued";return;}
  item.SpeedLimit=new[]{0,262144,1048576,4194304}[limit.SelectedIndex];
  item.Running=true;timer.Start();item.Paused=false;item.Status="Downloading";SyncButtons();
  try{
   await Task.Run(()=>item.Run());
   item.Status=item.Paused?"Paused":"Completed";
  }catch(Exception ex){item.Status=item.Paused?"Paused":ex.Message;}
  finally{
   item.Running=false;item.Rate=0;
   if(item.Cancelled)Remove(item);
   else try{item.Save();}catch(Exception){item.Status="Queue save failed";}
   RefreshQueue();
   if(closing&&!downloads.Exists(d=>d.Running))Close();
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
    if(WindowState==FormWindowState.Minimized)WindowState=FormWindowState.Normal;
    Activate();
   }catch(IOException){}catch(CryptographicException){Text="NodiDM · Invalid request";}
  }
  foreach(var d in downloads){
   string dispName=Path.GetFileName(d.FileName);
   if(!String.IsNullOrEmpty(dispName)&&d.Row.Text!=dispName)d.Row.Text=dispName;
   if(d.Row.SubItems[1].Text!=d.Status)d.Row.SubItems[1].Text=d.Status;
   string spd="";
   if(d.Rate>0){
    spd=(d.Rate/1024.0).ToString("0")+" KB/s";
    if(d.Total>d.Done&&d.Total>100){
     long secs=(d.Total-d.Done)/d.Rate;
     spd+=" · "+TimeSpan.FromSeconds(Math.Min(secs,86399)).ToString(secs>=3600?@"h\:mm\:ss":@"m\:ss");
    }
   }
   d.Row.SubItems[3].Text=spd;
   d.Row.SubItems[2].Text=d.Percent>=0&&d.Total==100?(d.Percent+"%"):((d.Done/1048576.0).ToString("0.00")+" MB"+(d.Total>0?" · "+(100*d.Done/d.Total)+"%":""));
  }
  list.Invalidate();
  SyncButtons();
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
    if(manual)AskDark("NodiDM","NodiDM is up to date.",false);
    return;
   }
   if(downloads.Exists(d=>d.Running)){Text="NodiDM · "+update.Version+" available after downloads finish";return;}
   if(!AskDark("NodiDM update","NodiDM "+update.Version+" is available. Download and restart now?",true))return;
   Text="NodiDM · Verifying update";
   string dir=await Task.Run(()=>Updater.Stage(update));
   if(IsDisposed||closing)return;
   if(downloads.Exists(d=>d.Running)){Text="NodiDM · Finish downloads before updating";return;}
   Updater.Launch(dir,update.Version);
   closing=true;Close();
  }catch(Exception error){
   if(manual&&!IsDisposed)AskDark("NodiDM","Update unavailable. "+error.Message,false);
  }finally{
   checking=false;
   if(!IsDisposed&&!closing&&Text=="NodiDM · Verifying update")Text="NodiDM · "+Shared.Version;
  }
 }
 void About(){
  using(var dialog=new Form{Text="About NodiDM",Size=new Size(360,340),FormBorderStyle=FormBorderStyle.FixedDialog,MaximizeBox=false,MinimizeBox=false,BackColor=baseBg,ForeColor=ForeColor,StartPosition=FormStartPosition.CenterParent,Font=Font,KeyPreview=true}){
   dialog.KeyDown+=(s,e)=>{if(e.KeyCode==Keys.Escape)dialog.Close();};
   var body=new FlowLayoutPanel{Dock=DockStyle.Fill,FlowDirection=FlowDirection.TopDown,Padding=new Padding(18),WrapContents=false};
   body.Controls.Add(new Label{Text="NodiDM  ·  "+Shared.Version,AutoSize=true,ForeColor=mint,Font=new Font("Segoe UI Semibold",15),Margin=new Padding(0,0,0,12)});
   foreach(var item in new[]{"Android APK","Firefox extension","Windows EXE","Source code"}){
    string link="https://github.com/bdtechinfo/Nodi-Browser";
    if(item=="Android APK")link+="/releases/latest";
    if(item=="Firefox extension")link+="/tree/main/Firefox_Extensions";
    if(item=="Windows EXE")link+="/releases";
    body.Controls.Add(new PillButton(item,false,()=>Process.Start(link)){Width=306,Height=40,Margin=new Padding(0,0,0,8)});
   }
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
