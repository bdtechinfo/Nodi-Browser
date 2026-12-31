package io.nodi.browser;

import android.animation.*;
import android.graphics.*;
import android.view.*;
import android.view.animation.LinearInterpolator;

/**
 * Zero-jump 60fps vector-animated splash intro (1920ms).
 * At t=0 the N-stroke and download-arrow geometry match @drawable/logo (115.2dp centered)
 * pixel-for-pixel; then the logo itself animates (glowing N energy pulse + arrow drop/rebound
 * + glass prism card + orbital sweep) with Nodi Browser label and subtle bottom brand tag.
 */
final class WaveIntro extends View {
 private final Browser owner;
 private final Paint text=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final Paint glow=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final Paint ring=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final Paint nStroke=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final Paint nPulse=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final Paint arrowFill=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final Paint glassPaint=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final Paint shimmer=new Paint(Paint.ANTI_ALIAS_FLAG);

 private final Path nPath=new Path();
 private final Path nSubPath=new Path();
 private final Path arrowPath=new Path();
 private final PathMeasure nMeasure=new PathMeasure();
 private float nLen;

 private final RectF arcBox=new RectF();
 private final RectF glassBox=new RectF();
 private final RectF tagBox=new RectF();

 private final RadialGradient indigoHalo=new RadialGradient(0,0,1f,0x3a6366f1,0x000d1322,Shader.TileMode.CLAMP);
 private final RadialGradient mintHalo=new RadialGradient(0,0,1f,0x386df2ce,0x000d1322,Shader.TileMode.CLAMP);
 private final SweepGradient orbitGrad=new SweepGradient(0,0,
  new int[]{0x006df2ce,0x38818cf8,0xdca1e3cf,0xff80f7d5,0x006df2ce},
  new float[]{0f,0.34f,0.78f,0.95f,1f});
 private final LinearGradient nGrad=new LinearGradient(46,28,46,96,0xff80f7d5,0xff1e9e7d,Shader.TileMode.CLAMP);
 private final LinearGradient arrowGrad=new LinearGradient(89.5f,29f,89.5f,99f,0xffffffff,0xffd2e0e6,Shader.TileMode.CLAMP);
 private final LinearGradient glassFillGrad=new LinearGradient(0,-1f,0,1f,0x28ffffff,0x0affffff,Shader.TileMode.CLAMP);
 private final LinearGradient glassEdgeGrad=new LinearGradient(-1f,-1f,1f,1f,
  new int[]{0x75a1e3cf,0x22ffffff,0x48818cf8},
  new float[]{0f,0.5f,1f},Shader.TileMode.CLAMP);
 private final LinearGradient sheenGrad=new LinearGradient(-1f,-1f,1f,1f,
  new int[]{0x00ffffff,0x48ffffff,0x00ffffff},
  new float[]{0.34f,0.5f,0.66f},Shader.TileMode.CLAMP);
 private final Matrix localMatrix=new Matrix();

 private ValueAnimator animator;
 private float t;

 WaveIntro(Browser b){
  super(b);
  owner=b;
  if(b.light||b.amoled)setBackgroundColor(b.base);else setBackgroundResource(b.getResources().getIdentifier("splash_back","drawable",b.getPackageName()));
  setClickable(true);
  setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
  setLayerType(LAYER_TYPE_HARDWARE,null);

  // Exact vector coordinates from ic_launcher_fg.xml (128x128 viewport)
  nPath.moveTo(24f,95f);
  nPath.lineTo(24f,39f);
  nPath.cubicTo(24f,30f,37f,27f,43f,35f);
  nPath.lineTo(68f,74f);
  nMeasure.setPath(nPath,false);
  nLen=nMeasure.getLength();

  arrowPath.moveTo(82f,29f);
  arrowPath.lineTo(97f,29f);
  arrowPath.lineTo(97f,69f);
  arrowPath.lineTo(110f,69f);
  arrowPath.lineTo(89.5f,99f);
  arrowPath.lineTo(69f,69f);
  arrowPath.lineTo(82f,69f);
  arrowPath.close();

  nStroke.setStyle(Paint.Style.STROKE);
  nStroke.setStrokeWidth(15.5f);
  nStroke.setStrokeCap(Paint.Cap.ROUND);
  nStroke.setStrokeJoin(Paint.Join.ROUND);
  nStroke.setShader(nGrad);

  nPulse.setStyle(Paint.Style.STROKE);
  nPulse.setStrokeWidth(16.5f);
  nPulse.setStrokeCap(Paint.Cap.ROUND);
  nPulse.setStrokeJoin(Paint.Join.ROUND);
  nPulse.setColor(0xffd6fff2);

  arrowFill.setStyle(Paint.Style.FILL);
  arrowFill.setShader(arrowGrad);

  text.setTextAlign(Paint.Align.CENTER);
  text.setTypeface(Typeface.create("sans-serif-medium",0));
  ring.setStyle(Paint.Style.STROKE);
  ring.setStrokeCap(Paint.Cap.ROUND);
  shimmer.setShader(sheenGrad);
 }

 void start(Runnable done){
  if(owner!=null&&owner.getWindow()!=null){
   owner.getWindow().setStatusBarColor(owner.light||owner.amoled?owner.base:0xff0a0f1d);
   owner.getWindow().setNavigationBarColor(owner.light||owner.amoled?owner.base:0xff080c18);
  }
  animator=ValueAnimator.ofFloat(0f,1f);
  animator.setDuration(1920);
  animator.setInterpolator(new LinearInterpolator());
  animator.addUpdateListener(a->frame((float)a.getAnimatedValue()));
  animator.addListener(new AnimatorListenerAdapter(){
   public void onAnimationEnd(Animator a){
    restoreSystemBars();
    setLayerType(LAYER_TYPE_NONE,null);
    if(getParent() instanceof ViewGroup)((ViewGroup)getParent()).removeView(WaveIntro.this);
    done.run();
   }
  });
  animator.start();
 }

 private void restoreSystemBars(){
  if(owner!=null&&owner.getWindow()!=null){
   owner.syncSystemBars();
  }
 }

 void frame(float progress){
  t=clamp(progress);
  float exit=clamp((t-0.82f)/0.18f);
  float smoothExit=exit*exit*(3f-2f*exit);
  setAlpha(1f-smoothExit);
  float zoom=1f+0.05f*smoothExit;
  setScaleX(zoom);
  setScaleY(zoom);
  invalidate();
 }

 void stop(){
  if(animator!=null){animator.removeAllListeners();animator.cancel();}
  restoreSystemBars();
  setLayerType(LAYER_TYPE_NONE,null);
 }

 private static float clamp(float x){return x<0f?0f:(x>1f?1f:x);}
 private static float easeOutCubic(float x){float inv=1f-clamp(x);return 1f-inv*inv*inv;}
 private static float easeOutQuint(float x){float inv=1f-clamp(x);return 1f-inv*inv*inv*inv*inv;}
 private static float easeOutBack(float x){
  float p=clamp(x)-1f;
  return p*p*(2.6f*p+1.6f)+1f;
 }

 protected void onDraw(Canvas c){
  float d=getResources().getDisplayMetrics().density;
  float w=getWidth(),h=getHeight();
  float x=w/2f,y=h/2f;
  float half=57.6f*d; // Exact 115.2dp / 2 = 57.6dp matching @drawable/logo at t=0

  // 1) Deep sapphire + mint dual ambient aura breathing smoothly behind the glass emblem
  float aura=easeOutCubic(t/0.45f)*(1f-0.2f*clamp((t-0.80f)/0.20f));
  if(aura>0.01f){
   float r1=(105f+26f*aura)*d;
   c.save();c.translate(x,y-10f*d*aura);c.scale(r1,r1);
   glow.setShader(indigoHalo);
   c.drawCircle(0,0,1f,glow);
   c.restore();

   float r2=(68f+22f*(float)Math.sin(Math.PI*clamp(t/0.86f)))*d;
   c.save();c.translate(x,y);c.scale(r2,r2);
   glow.setShader(mintHalo);
   c.drawCircle(0,0,1f,glow);
   glow.setShader(null);
   c.restore();
  }

  // 2) Frosted glass emblem backing card & orbital light-arc sweep (fades in smoothly from t=0.04)
  float cardIn=easeOutQuint((t-0.04f)/0.34f);
  float settleLift=easeOutCubic((t-0.08f)/0.44f)*8f*d;
  float centerY=y-settleLift;

  if(cardIn>0.01f){
   float boxHalf=62f*d*(0.92f+0.08f*cardIn);
   float corner=26f*d;
   glassBox.set(x-boxHalf,centerY-boxHalf,x+boxHalf,centerY+boxHalf);

   localMatrix.reset();
   localMatrix.setScale(boxHalf,boxHalf);
   localMatrix.postTranslate(x,centerY);
   glassFillGrad.setLocalMatrix(localMatrix);
   glassEdgeGrad.setLocalMatrix(localMatrix);

   glassPaint.setStyle(Paint.Style.FILL);
   glassPaint.setShader(glassFillGrad);
   glassPaint.setAlpha(Math.round(235*cardIn));
   c.drawRoundRect(glassBox,corner,corner,glassPaint);

   glassPaint.setStyle(Paint.Style.STROKE);
   glassPaint.setStrokeWidth(1.25f*d);
   glassPaint.setShader(glassEdgeGrad);
   glassPaint.setAlpha(Math.round(240*cardIn));
   c.drawRoundRect(glassBox,corner,corner,glassPaint);

   // Orbital dual light-ring around the glass emblem
   float sweep=easeOutQuint((t-0.05f)/0.68f);
   float ringRadius=77f*d;
   arcBox.set(-ringRadius,-ringRadius,ringRadius,ringRadius);
   c.save();
   c.translate(x,centerY);
   ring.setShader(null);
   ring.setColor(0x2294a3b8);
   ring.setStrokeWidth(1.1f*d);
   ring.setAlpha(Math.round(90*cardIn));
   c.drawOval(arcBox,ring);

   c.save();
   c.rotate(-115f+305f*sweep);
   ring.setShader(orbitGrad);
   ring.setStrokeWidth(2.2f*d);
   ring.setAlpha(Math.round(235*cardIn));
   c.drawArc(arcBox,145f,120f+75f*(float)Math.sin(Math.PI*sweep),false,ring);
   c.restore();
   c.restore();
  }

  // 3) Animated vector Logo (N wave + Download Arrow) — 100% locked to @drawable/logo at t=0
  float unit=(half*2f)/128f;
  // Subtle dynamic breathing & tilt on the logo after t=0.06
  float logoPulse=(float)Math.sin(Math.PI*clamp((t-0.06f)/0.66f));
  float logoScale=1f+0.045f*logoPulse;

  // Arrow dynamic motion: rises slightly then drops with crisp spring landing + glow ripple!
  float arrowMove=0f;
  if(t>0.05f&&t<0.62f){
   if(t<0.24f){
    float up=easeOutCubic((t-0.05f)/0.19f);
    arrowMove=-9.5f*up; // lifts up inside 128-unit space
   }else{
    float down=easeOutBack((t-0.24f)/0.34f);
    arrowMove=-9.5f+9.5f*down; // plunges down and rebounds cleanly to 0
   }
  }

  c.save();
  c.translate(x,centerY);
  c.scale(logoScale,logoScale);
  c.translate(-64f*unit,-64f*unit);
  c.scale(unit,unit);

  // Draw base N stroke (always visible from t=0 so cold-boot never flashes)
  if(owner.light){ring.setStyle(Paint.Style.FILL);ring.setShader(null);ring.setColor(0xff1b323c);c.drawRoundRect(0,0,128,128,30,30,ring);ring.setStyle(Paint.Style.STROKE);}
  c.drawPath(nPath,nStroke);

  // Traveling luminous energy pulse tracing along the N path from bottom-left to diagonal tip
  float pulseT=(t-0.07f)/0.54f;
  if(pulseT>0f&&pulseT<1f&&nLen>0f){
   float head=easeOutCubic(pulseT)*nLen;
   float seg=nLen*0.36f;
   float startD=Math.max(0f,head-seg);
   float endD=Math.min(nLen,head+seg*0.25f);
   if(endD>startD){
    nSubPath.reset();
    nMeasure.getSegment(startD,endD,nSubPath,true);
    nPulse.setAlpha(Math.round(215*(float)Math.sin(Math.PI*pulseT)));
    c.drawPath(nSubPath,nPulse);
   }
  }

  // Draw animated Download Arrow + landing ripple at arrow tip (89.5, 99)
  c.save();
  c.translate(0f,arrowMove);
  c.drawPath(arrowPath,arrowFill);
  c.restore();

  float impactT=(t-0.36f)/0.34f;
  if(impactT>0f&&impactT<1f){
   float rip=easeOutCubic(impactT);
   ring.setShader(null);
   ring.setColor(0xff80f7d5);
   ring.setStrokeWidth(2.4f*(1f-0.6f*rip));
   ring.setAlpha(Math.round(190*(1f-rip)));
   c.drawArc(71f,91f,108f,107f,15f,150f,false,ring);
  }
  c.restore();

  // Diagonal specular glass sheen sweeping across the emblem card
  float sheenT=(t-0.22f)/0.44f;
  if(sheenT>0f&&sheenT<1f&&cardIn>0.2f){
   float boxHalf=60f*d;
   float offset=(-1.5f+3f*easeOutCubic(sheenT))*boxHalf;
   c.save();
   c.translate(x,centerY);
   localMatrix.reset();
   localMatrix.setScale(boxHalf*0.85f,boxHalf*0.85f);
   localMatrix.postTranslate(offset,offset*0.35f);
   sheenGrad.setLocalMatrix(localMatrix);
   shimmer.setAlpha(Math.round(165*(float)Math.sin(Math.PI*sheenT)));
   glassBox.set(-boxHalf,-boxHalf,boxHalf,boxHalf);
   c.drawRoundRect(glassBox,25f*d,25f*d,shimmer);
   c.restore();
  }

  // 4) Label & subtitle below the animated logo
  float titleIn=easeOutQuint((t-0.15f)/0.38f);
  if(titleIn>0.01f){
   float yOff=(1f-titleIn)*12f*d;
   text.setColor(owner.light?owner.ink:0xfff4f8fc);
   text.setAlpha(Math.round(255*titleIn));
   text.setTextSize(23.5f*d);
   text.setLetterSpacing(0.03f);
   c.drawText("Nodi Browser",x,y+96f*d+yOff,text);

   float subIn=easeOutCubic((t-0.24f)/0.38f);
   if(subIn>0.01f){
    float lineW=30f*d*subIn;
    ring.setShader(null);
    ring.setColor(0xff6df2ce);
    ring.setStrokeWidth(1.5f*d);
    ring.setAlpha(Math.round(180*subIn));
    c.drawLine(x-lineW,y+108f*d+yOff,x+lineW,y+108f*d+yOff,ring);

    text.setColor(owner.light?owner.blue:0xffa5d8ff);
    text.setAlpha(Math.round(215*subIn));
    text.setTextSize(10.2f*d);
    text.setLetterSpacing(0.16f);
    c.drawText("FAST  •  PRIVATE  •  SHIELDED",x,y+124f*d+(1f-subIn)*6f*d,text);
   }
   text.setLetterSpacing(0f);
  }

  // 5) Compact frosted brand tag pill near the bottom ("jABER-IT™")
  float brandIn=easeOutQuint((t-0.20f)/0.42f);
  if(brandIn>0.01f&&h>240f*d){
   float bLift=(1f-brandIn)*10f*d;
   float by=h-44f*d+bLift;
   float pillW=56f*d,pillH=12.5f*d;
   tagBox.set(x-pillW,by-pillH,x+pillW,by+pillH);

   glassPaint.setShader(null);
   glassPaint.setStyle(Paint.Style.FILL);
   glassPaint.setColor(0x18ffffff);
   glassPaint.setAlpha(Math.round(26*brandIn));
   c.drawRoundRect(tagBox,pillH,pillH,glassPaint);

   glassPaint.setStyle(Paint.Style.STROKE);
   glassPaint.setStrokeWidth(1f*d);
   glassPaint.setColor(0x40a1e3cf);
   glassPaint.setAlpha(Math.round(72*brandIn));
   c.drawRoundRect(tagBox,pillH,pillH,glassPaint);

   text.setColor(owner.light?owner.muted:0xffb8d4e3);
   text.setAlpha(Math.round(210*brandIn));
   text.setTextSize(10f*d);
   text.setLetterSpacing(0.18f);
   c.drawText("jABER-IT™",x,by+3.6f*d,text);
   text.setLetterSpacing(0f);
  }
 }
}
