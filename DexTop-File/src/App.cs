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
 public string FileName,Status="Queued",Validator;
 public long Done,Total;
 public volatile bool Paused;
 public bool Running;
 public bool Cancelled;
 public int SpeedLimit;
 public long Rate;
 public string Record;
 public void Save(){
  if(Record==null)return;
  var data=Encoding.UTF8.GetBytes(String.Join("\n",new[]{Url.AbsoluteUri,FileName,Validator??"",Total.ToString(),Status}));
  var encrypted=ProtectedData.Protect(data,null,DataProtectionScope.CurrentUser);
  File.WriteAllBytes(Record+".tmp",encrypted);
  if(File.Exists(Record))File.Replace(Record+".tmp",Record,null);
  else File.Move(Record+".tmp",Record);
 }
 public static Download Load(string path){
  var data=ProtectedData.Unprotect(File.ReadAllBytes(path),null,DataProtectionScope.CurrentUser);
  var fields=Encoding.UTF8.GetString(data).Split('\n');
  var item=new Download{Url=Shared.Parse(fields[0]),FileName=fields[1],Validator=fields[2],Total=long.Parse(fields[3]),Record=path};
  item.Status=File.Exists(item.FileName)?"Completed":"Paused";
  item.Done=File.Exists(item.FileName)?new FileInfo(item.FileName).Length:File.Exists(item.Partial)?new FileInfo(item.Partial).Length:0;
  return item;
 }
 public ListViewItem Row;
 public string Partial {get{return FileName+".part";}}
 public void Run(){
  Shared.CheckAddress(Url);
  Receive((HttpWebRequest)WebRequest.Create(Url));
 }
 internal void Receive(HttpWebRequest request){
  request.AllowAutoRedirect=false;
  request.Timeout=15000;
  request.ReadWriteTimeout=20000;
  request.UserAgent="NodiDM/"+Shared.Version;
  long offset=File.Exists(Partial)?new FileInfo(Partial).Length:0;
  if(offset>0&&(Total<=0||String.IsNullOrEmpty(Validator)))throw new IOException("Resume unavailable. Start a new copy.");
  if(offset>0){
   request.AddRange(offset);
   request.Headers["If-Range"]=Validator;
  }
  using(var response=(HttpWebResponse)request.GetResponse()){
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
   if(response.ContentType.StartsWith("text/",StringComparison.OrdinalIgnoreCase)||response.ContentType.StartsWith("application/json",StringComparison.OrdinalIgnoreCase))throw new IOException("Video unavailable.");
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
   if(Paused)return;
   if(Done==0||Total>=0&&Done!=Total)throw new IOException("Incomplete download.");
   File.Move(Partial,FileName);
  }
 }
}

class Nodi : Form {
 readonly ListView list=new ListView();
 readonly TextBox input=new TextBox();
 readonly List<Download> downloads=new List<Download>();
 readonly string folder=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.UserProfile),"Downloads","NodiDM");
 readonly Color mint=Color.FromArgb(161,227,207);
 readonly Color panel=Color.FromArgb(43,46,51);
 readonly Color tile=Color.FromArgb(55,58,64);
 readonly string records=Path.Combine(Shared.Inbox,"..","Queue");
 readonly FileSystemWatcher watcher=new FileSystemWatcher();
 readonly ComboBox limit=new ComboBox();
 readonly TextBox search=new TextBox();
 readonly System.Windows.Forms.Timer timer=new System.Windows.Forms.Timer();
 Button ActionButton(string text,Action action){
  var button=new Button{Text=text,Width=112,Height=44,FlatStyle=FlatStyle.Flat,BackColor=panel,ForeColor=mint};
  button.FlatAppearance.BorderSize=0;
  button.Region=new Region(Rounded(button.Width,button.Height,14));
  button.Cursor=Cursors.Hand;
  button.FlatAppearance.MouseOverBackColor=Color.FromArgb(55,71,65);
  button.FlatAppearance.MouseDownBackColor=tile;
  button.Click+=(s,e)=>action();
  return button;
 }
 static GraphicsPath Rounded(int w,int h,int r){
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
  using(var brush=new LinearGradientBrush(ClientRectangle,Color.FromArgb(32,34,38),Color.FromArgb(38,58,57),90f))
   e.Graphics.FillRectangle(brush,ClientRectangle);
 }
 Nodi(){
  Text="NodiDM  ·  "+Shared.Version;
  BackColor=Color.FromArgb(32,34,38);
  ForeColor=Color.FromArgb(242,244,246);
  Font=new Font("Segoe UI",10);
  Icon=Icon.ExtractAssociatedIcon(Application.ExecutablePath);
  Size=new Size(940,570);
  MinimumSize=new Size(860,410);
  StartPosition=FormStartPosition.CenterScreen;
  Padding=new Padding(16);
  Directory.CreateDirectory(folder);
  Directory.CreateDirectory(Shared.Inbox);
  Directory.CreateDirectory(records);
  var top=new FlowLayoutPanel{Dock=DockStyle.Top,Height=60,WrapContents=false};
  top.Controls.Add(new PictureBox{Image=Icon.ToBitmap(),SizeMode=PictureBoxSizeMode.Zoom,Size=new Size(40,40)});
  top.Controls.Add(new Label{Text="NodiDM",ForeColor=mint,Font=new Font("Segoe UI",16),Width=114,Height=48,TextAlign=ContentAlignment.MiddleLeft});
  input.Width=195;
  input.BackColor=tile;
  input.ForeColor=ForeColor;
  input.Margin=new Padding(4,12,4,0);
  top.Controls.Add(new Label{Text="URL",Width=36,Height=42,TextAlign=ContentAlignment.MiddleCenter});
  top.Controls.Add(input);
  top.Controls.Add(ActionButton("Download",()=>{if(Add(input.Text))input.Clear();}));
  top.Controls.Add(ActionButton("About",About));
  search.Width=112;
  search.AccessibleName="Search downloads";
  input.AccessibleName="Video URL";
  search.BackColor=tile;
  search.ForeColor=ForeColor;
  search.Margin=new Padding(4,12,4,0);
  search.TextChanged+=(s,e)=>Filter();
  top.Controls.Add(new Label{Text="Search",Width=56,Height=42,TextAlign=ContentAlignment.MiddleCenter});
  top.Controls.Add(search);
  var tips=new ToolTip();
  tips.SetToolTip(input,"Paste a video URL");
  tips.SetToolTip(search,"Search downloads");
  tips.SetToolTip(limit,"Speed limit for new downloads");
  var bottom=new FlowLayoutPanel{Dock=DockStyle.Bottom,Height=58,Padding=new Padding(0,6,0,0)};
  bottom.Controls.Add(ActionButton("Pause",()=>{var d=Selected();if(d!=null&&d.Running)d.Paused=true;}));
  bottom.Controls.Add(ActionButton("Resume",()=>{var d=Selected();if(d!=null&&!d.Running&&d.Status!="Completed")Start(d);}));
  bottom.Controls.Add(ActionButton("Open",()=>{var d=Selected();if(d!=null&&d.Status=="Completed"&&File.Exists(d.FileName))Process.Start(d.FileName);}));
  bottom.Controls.Add(ActionButton("Folder",()=>Process.Start(folder)));
  bottom.Controls.Add(ActionButton("Cancel",()=>{
   var item=Selected();
   if(item==null||item.Status=="Completed")return;
   if(MessageBox.Show("Cancel and remove this partial download?","NodiDM",MessageBoxButtons.YesNo)!=DialogResult.Yes)return;
   item.Cancelled=true;
   item.Paused=true;
   if(!item.Running)Remove(item);
  }));
  limit.DropDownStyle=ComboBoxStyle.DropDownList;
  limit.Items.AddRange(new object[]{"Unlimited","256 KB/s","1 MB/s","4 MB/s"});
  limit.SelectedIndex=0;
  limit.Width=120;
  limit.Margin=new Padding(4,12,4,0);
  bottom.Controls.Add(limit);
  bottom.Controls.Add(ActionButton("Updates",()=>CheckUpdates(true)));
  list.Dock=DockStyle.Fill;
  list.BorderStyle=BorderStyle.None;
  list.HeaderStyle=ColumnHeaderStyle.Nonclickable;
  list.OwnerDraw=true;
  list.DrawColumnHeader+=(sender,e)=>{
   using(var brush=new SolidBrush(tile))e.Graphics.FillRectangle(brush,e.Bounds);
   TextRenderer.DrawText(e.Graphics,e.Header.Text,Font,Rectangle.Inflate(e.Bounds,-8,0),mint,TextFormatFlags.VerticalCenter);
  };
  list.DrawItem+=(sender,e)=>{if(list.View!=View.Details)e.DrawDefault=true;};
  list.DrawSubItem+=(sender,e)=>{
   bool selected=e.Item.Selected;
   using(var brush=new SolidBrush(selected?Color.FromArgb(55,71,65):panel))e.Graphics.FillRectangle(brush,e.Bounds);
   var color=e.ColumnIndex==1&&e.SubItem.Text=="Completed"?mint:ForeColor;
   TextRenderer.DrawText(e.Graphics,e.SubItem.Text,Font,Rectangle.Inflate(e.Bounds,-8,0),color,
    TextFormatFlags.VerticalCenter|TextFormatFlags.EndEllipsis|TextFormatFlags.SingleLine);
  };
  list.SmallImageList=new ImageList{ImageSize=new Size(1,36)};
  list.View=View.Details;
  list.MultiSelect=false;
  list.FullRowSelect=true;
  list.BackColor=panel;
  list.ForeColor=ForeColor;
  list.Columns.Add("File",300);
  list.Columns.Add("Status",220);
  list.Columns.Add("Progress",180);
  list.Columns.Add("Speed",140);
  list.Resize+=(s,e)=>list.Columns[0].Width=Math.Max(180,list.ClientSize.Width-540);
  list.DoubleClick+=(s,e)=>{
   var item=Selected();
   if(item!=null&&item.Status=="Completed"&&File.Exists(item.FileName))Process.Start(item.FileName);
  };
  Controls.Add(list);
  Controls.Add(bottom);
  Controls.Add(top);
  foreach(string file in Directory.GetFiles(records,"*.dat")){
   try{Attach(Download.Load(file));}catch(Exception){Text="NodiDM · Some records could not be read";}
  }
  timer.Interval=750;
  timer.Tick+=(s,e)=>RefreshQueue();
  watcher.Path=Shared.Inbox;
  watcher.Filter="*.job";
  watcher.SynchronizingObject=this;
  watcher.Created+=(s,e)=>RefreshQueue();
  watcher.Renamed+=(s,e)=>RefreshQueue();
  watcher.Error+=(s,e)=>timer.Start();
  var updateTimer=new System.Windows.Forms.Timer{Interval=7200000};
  updateTimer.Tick+=(s,e)=>CheckUpdates(false);
  Shown+=(s,e)=>{
   updateTimer.Start();
   watcher.EnableRaisingEvents=true;
   RefreshQueue();
   CheckUpdates(false);
  };
  FormClosed+=(s,e)=>{watcher.Dispose();timer.Dispose();updateTimer.Dispose();};
  FormClosing+=(s,e)=>{
   if(downloads.Exists(d=>d.Running)){
    foreach(var d in downloads)d.Paused=true;
    e.Cancel=true;
    Text="NodiDM · Pausing downloads";
    closing=true;
   }
  };
 }
 bool closing;
 void Filter(){
  list.BeginUpdate();
  list.Items.Clear();
  foreach(var item in downloads)
   if(item.Row.Text.IndexOf(search.Text,StringComparison.OrdinalIgnoreCase)>=0)list.Items.Insert(0,item.Row);
  list.EndUpdate();
 }
 void Attach(Download item){
  item.Row=new ListViewItem(new[]{Path.GetFileName(item.FileName),item.Status,"",""}){Tag=item};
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
   foreach(char c in Path.GetInvalidFileNameChars())name=name.Replace(c,'_');
   if(name.Length>120)name=Guid.NewGuid().ToString("N")+Path.GetExtension(name);
   string file=Path.Combine(folder,name);
   if(File.Exists(file)||File.Exists(file+".part")||downloads.Exists(d=>d.FileName==file))
    file=Path.Combine(folder,Guid.NewGuid().ToString("N").Substring(0,8)+"-"+name);
   var item=new Download{Url=url,FileName=file,Record=Path.Combine(records,Guid.NewGuid().ToString("N")+".dat")};
   item.Save();
   Attach(item);
   Start(item);
   return true;
  }catch(Exception ex){MessageBox.Show(ex.Message,"NodiDM");return false;}
 }
 async void Start(Download item){
  if(item.Running||item.Cancelled||closing)return;
  if(downloads.FindAll(d=>d.Running).Count>=3){
   item.Status="Queued";
   return;
  }
  item.SpeedLimit=new[]{0,262144,1048576,4194304}[limit.SelectedIndex];
  item.Running=true;
  timer.Start();
  item.Paused=false;
  item.Status="Downloading";
  try{
   await Task.Run(()=>item.Run());
   item.Status=item.Paused?"Paused":"Completed";
  }catch(Exception ex){item.Status=item.Paused?"Paused":ex.Message;}
  finally{
   item.Running=false;
   item.Rate=0;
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
   if(d.Row.SubItems[1].Text!=d.Status)d.Row.SubItems[1].Text=d.Status;
   d.Row.SubItems[3].Text=d.Rate>0?(d.Rate/1024.0).ToString("0")+" KB/s":"";
   d.Row.SubItems[1].ForeColor=d.Status=="Completed"?mint:ForeColor;
   d.Row.UseItemStyleForSubItems=false;
   d.Row.SubItems[2].Text=(d.Done/1048576.0).ToString("0.00")+" MB"+(d.Total>0?" · "+(100*d.Done/d.Total)+"%":"");
  }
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
    if(manual)MessageBox.Show("NodiDM is up to date.","NodiDM");
    return;
   }
   if(downloads.Exists(d=>d.Running)){
    Text="NodiDM · "+update.Version+" available after downloads finish";
    return;
   }
   if(MessageBox.Show("NodiDM "+update.Version+" is available. Download and restart now?","NodiDM update",MessageBoxButtons.YesNo)!=DialogResult.Yes)return;
   Text="NodiDM · Verifying update";
   string dir=await Task.Run(()=>Updater.Stage(update));
   if(IsDisposed||closing)return;
   if(downloads.Exists(d=>d.Running)){
    Text="NodiDM · Finish downloads before updating";
    return;
   }
   Updater.Launch(dir,update.Version);
   closing=true;
   Close();
  }catch(Exception error){
   if(manual&&!IsDisposed)MessageBox.Show("Update unavailable. "+error.Message,"NodiDM");
  }finally{
   checking=false;
   if(!IsDisposed&&!closing&&Text=="NodiDM · Verifying update")Text="NodiDM · "+Shared.Version;
  }
 }
 void About(){
  var dialog=new Form{Text="About NodiDM",Size=new Size(370,350),BackColor=BackColor,ForeColor=ForeColor,StartPosition=FormStartPosition.CenterParent};
  var body=new FlowLayoutPanel{Dock=DockStyle.Fill,FlowDirection=FlowDirection.TopDown,Padding=new Padding(16)};
  body.Controls.Add(new Label{Text="NodiDM  "+Shared.Version,AutoSize=true,Font=new Font("Segoe UI",16)});
  foreach(var item in new[]{"Android APK","Firefox extension","Windows EXE","Source code"}){
   string link="https://github.com/bdtechinfo/Nodi-Browser";
   if(item=="Android APK")link+="/releases/latest";
   if(item=="Firefox extension")link+="/tree/main/Firefox_Extensions";
   if(item=="Windows EXE")link+="/releases";
   body.Controls.Add(ActionButton(item,()=>Process.Start(link)));
  }
  dialog.Controls.Add(body);
  dialog.ShowDialog(this);
  dialog.Dispose();
 }
 [STAThread] static void Main(string[] args){
  if(args.Length==4&&args[0]=="--apply"){
   Updater.Apply(args);
   return;
  }
  bool first;
  using(var mutex=new Mutex(true,@"Local\NodiDM-Desktop",out first)){
   if(!first)return;
   Application.EnableVisualStyles();
   Application.Run(new Nodi());
  }
 }
}
