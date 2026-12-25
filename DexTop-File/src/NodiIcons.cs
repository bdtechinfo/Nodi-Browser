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

 static GraphicsPath RoundedRect(RectangleF r,float radius){
  float d=Math.Min(radius*2f,Math.Min(r.Width,r.Height));
  var p=new GraphicsPath();
  p.AddArc(r.X,r.Y,d,d,180,90);
  p.AddArc(r.Right-d,r.Y,d,d,270,90);
  p.AddArc(r.Right-d,r.Bottom-d,d,d,0,90);
  p.AddArc(r.X,r.Bottom-d,d,d,90,90);
  p.CloseFigure();
  return p;
 }

 // Exact APK icon renderer (nodi_back.xml + logo.xml S-wave ribbon), optically tuned for 16px..256px
 public static Bitmap RenderApkBrandBitmap(int targetSize,float phase,bool active){
  int scale=targetSize<=48?4:2;
  int sz=targetSize*scale;
  using(var hi=new Bitmap(sz,sz,PixelFormat.Format32bppArgb)){
   using(var g=Graphics.FromImage(hi)){
    g.SmoothingMode=SmoothingMode.HighQuality;
    g.PixelOffsetMode=PixelOffsetMode.HighQuality;
    g.CompositingQuality=CompositingQuality.HighQuality;
    g.Clear(Color.Transparent);

    bool compact=targetSize<=24;
    float pad=compact?sz*0.025f:sz*0.04f;
    var badge=new RectangleF(pad,pad,sz-pad*2f,sz-pad*2f);
    float rad=badge.Width*(compact?0.24f:0.235f);

    using(var badgePath=RoundedRect(badge,rad)){
     g.SetClip(badgePath);

     // 1) nodi_back.xml vertical gradient (#393E43 -> #384344 -> #303439, deepened slightly at small sizes for contrast)
     using(var bg=new LinearGradientBrush(badge,
      compact?Color.FromArgb(44,50,55):Color.FromArgb(57,62,67),
      compact?Color.FromArgb(34,39,44):Color.FromArgb(48,52,57),90f)){
      var blend=new ColorBlend(3){
       Colors=new[]{
        compact?Color.FromArgb(46,53,58):Color.FromArgb(57,62,67),
        active?Color.FromArgb(48,68,66):Color.FromArgb(56,67,68),
        compact?Color.FromArgb(35,40,45):Color.FromArgb(48,52,57)
       },
       Positions=new[]{0f,0.52f,1f}
      };
      bg.InterpolationColors=blend;
      g.FillRectangle(bg,badge);
     }

     // 2) nodi_back.xml lower contour wave lines (subtle at >=32px, skipped at <=20px to keep tray uncluttered)
     if(targetSize>=24){
      int lines=targetSize>=48?8:4;
      for(int i=0;i<lines;i++){
       float yOff=i*(targetSize>=48?2.25f:3.8f);
       int alpha=Math.Max(22,88-i*9);
       using(var wp=new GraphicsPath())
       using(var pen=new Pen(Color.FromArgb(alpha,163,205,206),Math.Max(1.1f,sz*0.0075f))){
        // Mapped from 0..108 viewport cropped to 14..94 visible adaptive zone
        Func<float,float> mx=vx=>badge.X+(vx-10f)/88f*badge.Width;
        Func<float,float> my=vy=>badge.Y+(vy+yOff-14f)/80f*badge.Height;
        wp.AddBezier(mx(-1f),my(71f),mx(30f),my(55f),mx(44f),my(84f),mx(68f),my(70f));
        wp.AddBezier(mx(68f),my(70f),mx(84f),my(61f),mx(96f),my(61f),mx(109f),my(66f));
        g.DrawPath(pen,wp);
       }
      }
     }

     // 3) logo.xml signature Nodi mint S-wave ribbon:
     // M24,59 C34,36 44,38 55,48 C65,57 72,59 84,46 C74,70 63,68 52,58 C42,49 35,49 24,59 Z
     // Optically zoomed so the wave spans ~82% of tray/toolbar icon width!
     float minV=compact?19.5f:17.0f;
     float spanV=compact?69.0f:74.0f;
     float sway=active?(float)Math.Sin(phase)*1.6f:0f;
     float lift=active?(float)Math.Cos(phase)*1.1f:0f;
     // Thicken ribbon slightly for 16px..24px tray legibility
     float thick=compact?2.4f:(targetSize<=32?1.3f:0f);

     Func<float,float,GraphicsPath> buildRibbon=(dy,inflate)=>{
      Func<float,float> rx=vx=>badge.X+((vx+sway)-minV)/spanV*badge.Width;
      Func<float,float> ry=vy=>badge.Y+((vy+dy+lift)-minV)/spanV*badge.Height;
      var p=new GraphicsPath();
      p.AddBezier(
       rx(24f),ry(59f),
       rx(34f),ry(36f-inflate),
       rx(44f),ry(38f-inflate),
       rx(55f),ry(48f-inflate*0.55f));
      p.AddBezier(
       rx(55f),ry(48f-inflate*0.55f),
       rx(65f),ry(57f-inflate*0.45f),
       rx(72f),ry(59f-inflate*0.55f),
       rx(84f),ry(46f-inflate*0.3f));
      p.AddBezier(
       rx(84f),ry(46f-inflate*0.3f),
       rx(74f),ry(70f+inflate),
       rx(63f),ry(68f+inflate),
       rx(52f),ry(58f+inflate*0.55f));
      p.AddBezier(
       rx(52f),ry(58f+inflate*0.55f),
       rx(42f),ry(49f+inflate*0.45f),
       rx(35f),ry(49f+inflate*0.55f),
       rx(24f),ry(59f));
      p.CloseFigure();
      return p;
     };

     // Drop shadow (#50090F13 at translateY +4)
     using(var shadowPath=buildRibbon(3.8f,thick))
     using(var sb=new SolidBrush(Color.FromArgb(105,9,15,19)))
      g.FillPath(sb,shadowPath);

     // Mint-teal depth extrude (#448A7A at translateY +2)
     using(var depthPath=buildRibbon(1.9f,thick))
     using(var db=new SolidBrush(Color.FromArgb(255,68,138,122)))
      g.FillPath(db,depthPath);

     // Main luminous mint gradient ribbon (#77C9B4 -> #D5FFF1 -> #78C9B2 -> #A1E3CF -> #E4FFF8)
     using(var mainPath=buildRibbon(0f,thick)){
      var bounds=mainPath.GetBounds();
      if(bounds.Width>1f&&bounds.Height>1f){
       var p1=new PointF(bounds.Left,bounds.Top);
       var p2=new PointF(bounds.Right,bounds.Bottom);
       using(var grad=new LinearGradientBrush(p1,p2,Color.FromArgb(119,201,180),Color.FromArgb(228,255,248))){
        grad.InterpolationColors=new ColorBlend(5){
         Colors=new[]{
          Color.FromArgb(119,201,180),
          Color.FromArgb(219,255,243),
          Color.FromArgb(124,205,182),
          Color.FromArgb(165,231,211),
          Color.FromArgb(232,255,249)
         },
         Positions=new[]{0f,0.28f,0.54f,0.78f,1f}
        };
        g.FillPath(grad,mainPath);
       }
      }
     }

     // Top specular highlight (#82FFFFFF)
     if(!compact){
      Func<float,float> rx=vx=>badge.X+((vx+sway)-minV)/spanV*badge.Width;
      Func<float,float> ry=vy=>badge.Y+((vy+lift)-minV)/spanV*badge.Height;
      using(var rim=new GraphicsPath())
      using(var rb=new SolidBrush(Color.FromArgb(130,255,255,255))){
       rim.AddBezier(rx(24f),ry(59f),rx(34f),ry(36f),rx(44f),ry(38f),rx(55f),ry(48f));
       rim.AddBezier(rx(55f),ry(48f),rx(65f),ry(57f),rx(72f),ry(59f),rx(84f),ry(46f));
       rim.AddBezier(rx(84f),ry(46f),rx(72f),ry(61f),rx(65f),ry(59f),rx(55f),ry(50f));
       rim.AddBezier(rx(55f),ry(50f),rx(44f),ry(40f),rx(34f),ry(38f),rx(24f),ry(59f));
       rim.CloseFigure();
       g.FillPath(rb,rim);
      }
     }

     // Subtle active download indicator pulse dot in top-right corner
     if(active){
      float pulse=0.5f+0.5f*(float)Math.Sin(phase*2f);
      float dotR=Math.Max(sz*0.075f,2.5f);
      float dx=badge.Right-badge.Width*0.20f;
      float dy=badge.Top+badge.Height*0.20f;
      using(var halo=new SolidBrush(Color.FromArgb((int)(65+50*pulse),161,227,207)))
       g.FillEllipse(halo,dx-dotR*1.45f,dy-dotR*1.45f,dotR*2.9f,dotR*2.9f);
      using(var dot=new SolidBrush(Color.FromArgb((int)(200+55*pulse),184,255,232)))
       g.FillEllipse(dot,dx-dotR,dy-dotR,dotR*2f,dotR*2f);
     }

     g.ResetClip();
    }

    // Subtle 1px hairline border so dark slate badge separates cleanly on dark trays without overpowering the wave
    using(var borderPath=RoundedRect(badge,rad))
    using(var borderPen=new Pen(active?Color.FromArgb(185,161,227,207):Color.FromArgb(compact?95:70,161,227,207),
     Math.Max(scale*0.75f,sz*(compact?0.038f:0.018f))))
     g.DrawPath(borderPen,borderPath);
   }

   var result=new Bitmap(targetSize,targetSize,PixelFormat.Format32bppArgb);
   using(var g2=Graphics.FromImage(result)){
    g2.InterpolationMode=InterpolationMode.HighQualityBicubic;
    g2.SmoothingMode=SmoothingMode.HighQuality;
    g2.PixelOffsetMode=PixelOffsetMode.HighQuality;
    g2.CompositingQuality=CompositingQuality.HighQuality;
    g2.Clear(Color.Transparent);
    g2.DrawImage(hi,new Rectangle(0,0,targetSize,targetSize),new Rectangle(0,0,sz,sz),GraphicsUnit.Pixel);
   }
   return result;
  }
 }

 public static Bitmap RenderWaveBitmap(int size,float phase,bool active){
  return RenderApkBrandBitmap(size,phase,active);
 }

 static Icon CreateWaveIcon(int size,float phase,bool active){
  using(var bmp=RenderApkBrandBitmap(size,phase,active)){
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
 public override Color MenuItemSelected{get{return Color.FromArgb(57,73,68);}}
 public override Color MenuItemBorder{get{return Color.FromArgb(95,148,134);}}
 public override Color MenuBorder{get{return Color.FromArgb(58,64,74);}}
 public override Color MenuItemSelectedGradientBegin{get{return Color.FromArgb(57,73,68);}}
 public override Color MenuItemSelectedGradientEnd{get{return Color.FromArgb(57,73,68);}}
 public override Color MenuItemPressedGradientBegin{get{return Color.FromArgb(46,52,62);}}
 public override Color MenuItemPressedGradientEnd{get{return Color.FromArgb(46,52,62);}}
 public override Color MenuStripGradientBegin{get{return Color.FromArgb(32,34,38);}}
 public override Color MenuStripGradientEnd{get{return Color.FromArgb(32,34,38);}}
 public override Color ToolStripDropDownBackground{get{return Color.FromArgb(42,45,52);}}
 public override Color ImageMarginGradientBegin{get{return Color.FromArgb(42,45,52);}}
 public override Color ImageMarginGradientMiddle{get{return Color.FromArgb(42,45,52);}}
 public override Color ImageMarginGradientEnd{get{return Color.FromArgb(42,45,52);}}
 public override Color SeparatorDark{get{return Color.FromArgb(58,64,74);}}
 public override Color SeparatorLight{get{return Color.FromArgb(48,52,60);}}
}
