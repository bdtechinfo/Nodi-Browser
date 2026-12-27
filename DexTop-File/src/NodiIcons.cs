using System;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Drawing.Imaging;
using System.Runtime.InteropServices;
using System.Windows.Forms;

sealed class NodiWaveIcon : IDisposable {
 [DllImport("user32.dll",SetLastError=true)]
 static extern bool DestroyIcon(IntPtr hIcon);

 public const int ActiveFrames=12;
 readonly Icon taskbarIdle;
 readonly Icon trayIdle;
 readonly Icon[] taskbarActive=new Icon[ActiveFrames];
 readonly Icon[] trayActive=new Icon[ActiveFrames];
 bool disposed;

 public NodiWaveIcon(){
  int traySz=Math.Max(16,Math.Min(64,SystemInformation.SmallIconSize.Width));
  int taskSz=Math.Max(32,Math.Min(128,SystemInformation.IconSize.Width));
  taskbarIdle=CreateWaveIcon(taskSz,0f,false);
  trayIdle=CreateWaveIcon(traySz,0f,false);
  for(int i=0;i<ActiveFrames;i++){
   float phase=(float)(i*(Math.PI*2.0/ActiveFrames));
   taskbarActive[i]=CreateWaveIcon(taskSz,phase,true);
   trayActive[i]=CreateWaveIcon(traySz,phase,true);
  }
 }

 public Icon GetTaskbarFrame(int frame,bool active){
  if(!active)return taskbarIdle;
  int idx=((frame%ActiveFrames)+ActiveFrames)%ActiveFrames;
  return taskbarActive[idx];
 }

 public Icon GetTrayFrame(int frame,bool active){
  if(!active)return trayIdle;
  int idx=((frame%ActiveFrames)+ActiveFrames)%ActiveFrames;
  return trayActive[idx];
 }

 // One source for the tray, taskbar, dialogs and installer. Preserve transparent edges.
 static readonly Bitmap Brand=ReadBrand();
 static Bitmap ReadBrand(){
  using(var stream=typeof(NodiWaveIcon).Assembly.GetManifestResourceStream("NodiBrand.png")){
   if(stream==null){
    using(var assoc=Icon.ExtractAssociatedIcon(Application.ExecutablePath))
     return assoc.ToBitmap();
   }
   using(var image=new Bitmap(stream))return new Bitmap(image);
  }
 }
 public static Icon CreateBrandIcon(int size){
  return CreateWaveIcon(size,0f,false);
 }
 public static Bitmap RenderWaveBitmap(int targetSize,float phase,bool active){
  var result=new Bitmap(targetSize,targetSize,PixelFormat.Format32bppArgb);
  using(var g=Graphics.FromImage(result)){
   g.InterpolationMode=InterpolationMode.HighQualityBicubic;
   g.PixelOffsetMode=PixelOffsetMode.HighQuality;
   lock(Brand)g.DrawImage(Brand,0,0,targetSize,targetSize);
   if(active){
    float r=Math.Max(4,targetSize*.25f);
    using(var border=new SolidBrush(Color.FromArgb(28,39,46)))
    using(var pulse=new SolidBrush(Color.FromArgb(255,95,(int)(221+30*Math.Cos(phase)),179))){
     g.FillEllipse(border,targetSize-r-1,0,r+1,r+1);
     g.FillEllipse(pulse,targetSize-r,0,r,r);
    }
   }
  }
  return result;
 }



 static Icon CreateWaveIcon(int size,float phase,bool active){
  using(var bmp=RenderWaveBitmap(size,phase,active)){
   IntPtr hIcon=bmp.GetHicon();
   try{
    using(var tmp=Icon.FromHandle(hIcon))
     return (Icon)tmp.Clone();
   }finally{
    DestroyIcon(hIcon);
   }
  }
 }

 public void Dispose(){
  if(disposed)return;
  disposed=true;
  if(taskbarIdle!=null)taskbarIdle.Dispose();
  if(trayIdle!=null)trayIdle.Dispose();
  DisposeArray(taskbarActive);
  DisposeArray(trayActive);
 }

 static void DisposeArray(Icon[] icons){
  for(int i=0;i<icons.Length;i++){
   if(icons[i]!=null){icons[i].Dispose();icons[i]=null;}
  }
 }
}

static class NodiVector {
 public static void Draw(Graphics g,string kind,RectangleF r,Color color){
  var oldMode=g.SmoothingMode;
  g.SmoothingMode=SmoothingMode.AntiAlias;
  float stroke=Math.Max(1.4f,r.Width*0.11f);
  using(var pen=new Pen(color,stroke){StartCap=LineCap.Round,EndCap=LineCap.Round,LineJoin=LineJoin.Round})
  using(var brush=new SolidBrush(color)){
   float x=r.X,y=r.Y,w=r.Width,h=r.Height;
   float cx=x+w*0.5f,cy=y+h*0.5f;
   switch(kind){
    case "add":
     g.DrawLine(pen,cx,y+h*0.18f,cx,y+h*0.82f);
     g.DrawLine(pen,x+w*0.18f,cy,x+w*0.82f,cy);
     break;
    case "download":
     g.DrawLine(pen,cx,y+h*0.15f,cx,y+h*0.68f);
     g.DrawLines(pen,new[]{new PointF(x+w*0.26f,y+h*0.48f),new PointF(cx,y+h*0.72f),new PointF(x+w*0.74f,y+h*0.48f)});
     g.DrawLine(pen,x+w*0.20f,y+h*0.86f,x+w*0.80f,y+h*0.86f);
     break;
    case "resume":
     g.FillPolygon(brush,new[]{new PointF(x+w*0.28f,y+h*0.18f),new PointF(x+w*0.82f,cy),new PointF(x+w*0.28f,y+h*0.82f)});
     break;
    case "pause":
     float bw=w*0.20f;
     g.FillRectangle(brush,x+w*0.24f,y+h*0.20f,bw,h*0.60f);
     g.FillRectangle(brush,x+w*0.56f,y+h*0.20f,bw,h*0.60f);
     break;
    case "stopall":
     g.DrawRectangle(pen,x+w*0.22f,y+h*0.22f,w*0.56f,h*0.56f);
     break;
    case "open":
     g.DrawLine(pen,x+w*0.28f,y+h*0.72f,x+w*0.78f,y+h*0.22f);
     g.DrawLines(pen,new[]{new PointF(x+w*0.42f,y+h*0.22f),new PointF(x+w*0.78f,y+h*0.22f),new PointF(x+w*0.78f,y+h*0.58f)});
     break;
    case "folder":
     g.DrawPolygon(pen,new[]{
      new PointF(x+w*0.12f,y+h*0.26f),new PointF(x+w*0.42f,y+h*0.26f),
      new PointF(x+w*0.52f,y+h*0.36f),new PointF(x+w*0.88f,y+h*0.36f),
      new PointF(x+w*0.88f,y+h*0.78f),new PointF(x+w*0.12f,y+h*0.78f)
     });
     break;
    case "remove":
     g.DrawLine(pen,x+w*0.24f,y+h*0.24f,x+w*0.76f,y+h*0.76f);
     g.DrawLine(pen,x+w*0.76f,y+h*0.24f,x+w*0.24f,y+h*0.76f);
     break;
    case "updates":
     g.DrawArc(pen,x+w*0.18f,y+h*0.18f,w*0.64f,h*0.64f,35,280);
     g.DrawLines(pen,new[]{new PointF(x+w*0.66f,y+h*0.16f),new PointF(x+w*0.82f,y+h*0.30f),new PointF(x+w*0.62f,y+h*0.34f)});
     break;
    case "about":
     g.DrawEllipse(pen,x+w*0.14f,y+h*0.14f,w*0.72f,h*0.72f);
     g.FillEllipse(brush,cx-stroke*0.65f,y+h*0.30f,stroke*1.3f,stroke*1.3f);
     g.DrawLine(pen,cx,y+h*0.48f,cx,y+h*0.72f);
     break;
    case "settings":
     g.DrawEllipse(pen,x+w*0.30f,y+h*0.30f,w*0.40f,h*0.40f);
     for(int i=0;i<6;i++){
      double a=i*Math.PI/3.0;
      float x1=cx+(float)Math.Cos(a)*w*0.24f,y1=cy+(float)Math.Sin(a)*h*0.24f;
      float x2=cx+(float)Math.Cos(a)*w*0.38f,y2=cy+(float)Math.Sin(a)*h*0.38f;
      g.DrawLine(pen,x1,y1,x2,y2);
     }
     break;
    case "account":
     g.DrawEllipse(pen,x+w*0.30f,y+h*0.16f,w*0.40f,h*0.38f);
     g.DrawArc(pen,x+w*0.16f,y+h*0.54f,w*0.68f,h*0.56f,200,140);
     break;
    case "all":
     g.DrawRectangle(pen,x+w*0.16f,y+h*0.18f,w*0.28f,h*0.28f);
     g.DrawRectangle(pen,x+w*0.56f,y+h*0.18f,w*0.28f,h*0.28f);
     g.DrawRectangle(pen,x+w*0.16f,y+h*0.56f,w*0.28f,h*0.28f);
     g.DrawRectangle(pen,x+w*0.56f,y+h*0.56f,w*0.28f,h*0.28f);
     break;
    case "completed":
     g.DrawEllipse(pen,x+w*0.14f,y+h*0.14f,w*0.72f,h*0.72f);
     g.DrawLines(pen,new[]{new PointF(x+w*0.30f,cy),new PointF(x+w*0.45f,y+h*0.65f),new PointF(x+w*0.72f,y+h*0.36f)});
     break;
    case "Videos":
     g.DrawRectangle(pen,x+w*0.14f,y+h*0.22f,w*0.72f,h*0.56f);
     g.FillPolygon(brush,new[]{new PointF(x+w*0.42f,y+h*0.36f),new PointF(x+w*0.66f,cy),new PointF(x+w*0.42f,y+h*0.64f)});
     break;
    case "Audio":
     g.DrawLine(pen,x+w*0.44f,y+h*0.22f,x+w*0.44f,y+h*0.72f);
     g.DrawLine(pen,x+w*0.44f,y+h*0.22f,x+w*0.76f,y+h*0.16f);
     g.DrawLine(pen,x+w*0.76f,y+h*0.16f,x+w*0.76f,y+h*0.62f);
     g.FillEllipse(brush,x+w*0.24f,y+h*0.62f,w*0.24f,h*0.20f);
     g.FillEllipse(brush,x+w*0.56f,y+h*0.54f,w*0.24f,h*0.20f);
     break;
    case "Archives":
     g.DrawRectangle(pen,x+w*0.18f,y+h*0.22f,w*0.64f,h*0.58f);
     g.DrawLine(pen,x+w*0.18f,y+h*0.42f,x+w*0.82f,y+h*0.42f);
     g.DrawLine(pen,cx,y+h*0.42f,cx,y+h*0.62f);
     break;
    case "Documents":
     g.DrawPolygon(pen,new[]{
      new PointF(x+w*0.22f,y+h*0.14f),new PointF(x+w*0.60f,y+h*0.14f),
      new PointF(x+w*0.78f,y+h*0.32f),new PointF(x+w*0.78f,y+h*0.86f),
      new PointF(x+w*0.22f,y+h*0.86f)
     });
     g.DrawLine(pen,x+w*0.34f,y+h*0.52f,x+w*0.66f,y+h*0.52f);
     g.DrawLine(pen,x+w*0.34f,y+h*0.68f,x+w*0.58f,y+h*0.68f);
     break;
    case "Programs":
     g.DrawRectangle(pen,x+w*0.18f,y+h*0.18f,w*0.64f,h*0.64f);
     g.DrawLine(pen,x+w*0.18f,y+h*0.38f,x+w*0.82f,y+h*0.38f);
     break;
    case "Images":
     g.DrawRectangle(pen,x+w*0.14f,y+h*0.20f,w*0.72f,h*0.60f);
     g.DrawLines(pen,new[]{new PointF(x+w*0.20f,y+h*0.72f),new PointF(x+w*0.42f,y+h*0.48f),new PointF(x+w*0.58f,y+h*0.62f),new PointF(x+w*0.70f,y+h*0.50f),new PointF(x+w*0.82f,y+h*0.72f)});
     break;
    default:
     g.DrawRectangle(pen,x+w*0.24f,y+h*0.16f,w*0.52f,h*0.68f);
     break;
   }
  }
  g.SmoothingMode=oldMode;
 }
}

sealed class SoftDarkMenuColors : ProfessionalColorTable {
 public override Color MenuItemSelected{get{return Color.FromArgb(42,101,100);}}
 public override Color MenuItemBorder{get{return Color.FromArgb(95,148,134);}}
 public override Color MenuBorder{get{return Color.FromArgb(81,115,126);}}
 public override Color MenuItemSelectedGradientBegin{get{return Color.FromArgb(42,101,100);}}
 public override Color MenuItemSelectedGradientEnd{get{return Color.FromArgb(42,101,100);}}
 public override Color MenuItemPressedGradientBegin{get{return Color.FromArgb(46,88,100);}}
 public override Color MenuItemPressedGradientEnd{get{return Color.FromArgb(46,88,100);}}
 public override Color MenuStripGradientBegin{get{return Color.FromArgb(36,65,78);}}
 public override Color MenuStripGradientEnd{get{return Color.FromArgb(36,65,78);}}
 public override Color ToolStripDropDownBackground{get{return Color.FromArgb(42,75,88);}}
 public override Color ImageMarginGradientBegin{get{return Color.FromArgb(42,75,88);}}
 public override Color ImageMarginGradientMiddle{get{return Color.FromArgb(42,75,88);}}
 public override Color ImageMarginGradientEnd{get{return Color.FromArgb(42,75,88);}}
 public override Color SeparatorDark{get{return Color.FromArgb(81,115,126);}}
 public override Color SeparatorLight{get{return Color.FromArgb(45,79,92);}}
}
