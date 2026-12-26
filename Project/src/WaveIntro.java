package io.nodi.browser;

import android.animation.*;
import android.graphics.*;
import android.view.*;
import android.view.animation.LinearInterpolator;

/** 60fps GPU-layered 3D glass splash animation matching the new 3D Nodi browser+arrow mark. */
final class WaveIntro extends View {
 private final Paint fill=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final Paint stroke=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final Paint textPaint=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final Paint subPaint=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final Path nFull=new Path(),nPartial=new Path(),arrowPath=new Path(),frontCard=new Path(),sheenPath=new Path();
 private final RectF rearShadowRect=new RectF(31,20,113,82),rearCardRect=new RectF(31,16,113,78),frontShadowRect=new RectF(15,33,101,97);
 private final PathMeasure nMeasure;
 private final float nLength;
 private final LinearGradient mintCardGrad=new LinearGradient(72,16,72,78,0xff6df2ce,0xff199171,Shader.TileMode.CLAMP);
 private final LinearGradient darkGlassGrad=new LinearGradient(58,29,58,93,0xff3b5f70,0xff12232c,Shader.TileMode.CLAMP);
 private final LinearGradient arrowGrad=new LinearGradient(79.5f,46,79.5f,106,0xff6df2ce,0xff188f6f,Shader.TileMode.CLAMP);
 private final LinearGradient whiteGrad=new LinearGradient(38,49,38,82,0xffffffff,0xffd1dfe6,Shader.TileMode.CLAMP);
 private final RadialGradient haloGrad=new RadialGradient(64,61,58,0x366df2ce,0x0017262c,Shader.TileMode.CLAMP);
 private float t;
 private ValueAnimator animator;

 WaveIntro(Browser b){
  super(b);
  setBackgroundResource(b.getResources().getIdentifier("splash_back","drawable",b.getPackageName()));
  setClickable(true);
  setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
  setLayerType(LAYER_TYPE_HARDWARE,null);

  nFull.moveTo(27,82);
  nFull.lineTo(27,55);
  nFull.cubicTo(27,50,34,49,38,54);
  nFull.lineTo(50,75);
  nMeasure=new PathMeasure(nFull,false);
  nLength=nMeasure.getLength();

  arrowPath.moveTo(73,46);arrowPath.lineTo(86,46);arrowPath.lineTo(86,76);
  arrowPath.lineTo(98,76);arrowPath.lineTo(79.5f,106);arrowPath.lineTo(61,76);
  arrowPath.lineTo(73,76);arrowPath.close();

  frontCard.addRoundRect(new RectF(15,29,101,93),15,15,Path.Direction.CW);

  stroke.setStyle(Paint.Style.STROKE);
  stroke.setStrokeCap(Paint.Cap.ROUND);
  stroke.setStrokeJoin(Paint.Join.ROUND);

  float d=getResources().getDisplayMetrics().density;
  textPaint.setColor(0xfff2f7f9);
  textPaint.setTextAlign(Paint.Align.CENTER);
  textPaint.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
  textPaint.setTextSize(26*d);
  textPaint.setLetterSpacing(0.04f);

  subPaint.setColor(0xff96cfc0);
  subPaint.setTextAlign(Paint.Align.CENTER);
  subPaint.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
  subPaint.setTextSize(10.5f*d);
  subPaint.setLetterSpacing(0.16f);
 }

 void start(Runnable done){
  animator=ValueAnimator.ofFloat(0f,1f);
  animator.setDuration(1280);
  animator.setInterpolator(new LinearInterpolator());
  animator.addUpdateListener(a->frame((float)a.getAnimatedValue()));
  animator.addListener(new AnimatorListenerAdapter(){
   public void onAnimationEnd(Animator a){
    setLayerType(LAYER_TYPE_NONE,null);
    if(getParent() instanceof ViewGroup)((ViewGroup)getParent()).removeView(WaveIntro.this);
    done.run();
   }
  });
  animator.start();
 }

 void frame(float progress){
  t=clamp(progress);
  float exit=clamp((t-0.78f)/0.22f);
  float smoothExit=exit*exit*(3f-2f*exit);
  setAlpha(1f-smoothExit);
  float zoom=1f+0.035f*smoothExit;
  setScaleX(zoom);setScaleY(zoom);
  invalidate();
 }

 void stop(){
  if(animator!=null){animator.removeAllListeners();animator.cancel();}
  setLayerType(LAYER_TYPE_NONE,null);
 }

 private static float clamp(float x){return x<0f?0f:(x>1f?1f:x);}
 private static float easeOutCubic(float x){float inv=1f-clamp(x);return 1f-inv*inv*inv;}
 private static float easeSpring(float x){
  x=clamp(x);
  if(x<=0f||x>=1f)return x;
  float c1=1.70158f,c3=c1+1f;
  float p=x-1f;
  return 1f+c3*p*p*p+c1*p*p;
 }

 protected void onDraw(Canvas c){
  float w=getWidth(),h=getHeight(),d=getResources().getDisplayMetrics().density;
  float cx=w*0.5f,cy=h*0.455f;
  float unit=d*144f/128f;

  // 1. Ambient breathing glow halo
  c.save();
  c.translate(cx,cy);
  c.scale(unit,unit);
  c.translate(-64,-61);
  float haloScale=0.85f+0.22f*easeOutCubic(t/0.65f);
  c.save();
  c.scale(haloScale,haloScale,64,61);
  fill.setShader(haloGrad);
  c.drawCircle(64,61,58,fill);
  fill.setShader(null);
  c.restore();

  // 2. Rear 3D mint card with depth parallax
  float rearP=easeOutCubic(t/0.36f);
  c.save();
  c.translate(-9f*(1f-rearP),10f*(1f-rearP));
  float rs=0.88f+0.12f*rearP;
  c.scale(rs,rs,72,47);
  fill.setColor(0x3a050b0e);
  c.drawRoundRect(rearShadowRect,15,15,fill);
  fill.setShader(mintCardGrad);
  fill.setAlpha(Math.round(255*rearP));
  c.drawRoundRect(rearCardRect,15,15,fill);
  fill.setShader(null);fill.setAlpha(255);
  c.restore();

  // 3. Front frosted dark-glass browser card + specular rim & light sweep
  float frontP=easeOutCubic((t-0.04f)/0.36f);
  c.save();
  c.translate(0,11f*(1f-frontP));
  float fs=0.92f+0.08f*frontP;
  c.scale(fs,fs,58,61);
  fill.setColor(0x52050c10);
  c.drawRoundRect(frontShadowRect,15,15,fill);
  fill.setShader(darkGlassGrad);
  c.drawPath(frontCard,fill);
  fill.setShader(null);

  // Diagonal frosted-glass specular sheen sweep
  float sweep=clamp((t-0.24f)/0.48f);
  if(sweep>0f&&sweep<1f){
   c.save();
   c.clipPath(frontCard);
   float sx=-25f+145f*sweep;
   sheenPath.reset();
   sheenPath.moveTo(sx,26);sheenPath.lineTo(sx+22,26);
   sheenPath.lineTo(sx+4,96);sheenPath.lineTo(sx-18,96);sheenPath.close();
   fill.setColor(0x22d5fff2);
   c.drawPath(sheenPath,fill);
   c.restore();
  }

  stroke.setStrokeWidth(1.5f);
  stroke.setColor(0xff5a8a9f);
  c.drawPath(frontCard,stroke);

  // 4. Staggered spring browser dots
  int[] dotColors={0xff6df2ce,0xa8ffffff,0x59ffffff};
  float[] dotX={27f,36f,45f};
  for(int i=0;i<3;i++){
   float dp=easeSpring((t-(0.16f+i*0.06f))/0.24f);
   if(dp>0f){
    fill.setColor(dotColors[i]);
    c.drawCircle(dotX[i],40f,3f*dp,fill);
   }
  }

  // 5. SVG stroke draw-on of white "N" monogram
  float nProg=easeOutCubic((t-0.18f)/0.40f);
  if(nProg>0.01f){
   nPartial.reset();
   nMeasure.getSegment(0f,nLength*nProg,nPartial,true);
   stroke.setStrokeWidth(9.5f);
   stroke.setColor(0x38050b0e);
   c.save();c.translate(0,2.5f);c.drawPath(nPartial,stroke);c.restore();
   stroke.setShader(whiteGrad);
   c.drawPath(nPartial,stroke);
   stroke.setShader(null);
  }
  c.restore();

  // 6. Spring-drop 3D mint download arrow
  float arrowP=easeSpring((t-0.28f)/0.38f);
  float arrowAlpha=clamp((t-0.28f)/0.16f);
  if(arrowAlpha>0f){
   c.save();
   c.translate(0,-15f*(1f-arrowP));
   fill.setColor(0x44050b0e);
   fill.setAlpha(Math.round(68*arrowAlpha));
   c.save();c.translate(0,3.2f);c.drawPath(arrowPath,fill);c.restore();
   fill.setShader(arrowGrad);
   fill.setAlpha(Math.round(255*arrowAlpha));
   c.drawPath(arrowPath,fill);
   fill.setShader(null);fill.setAlpha(255);
   c.restore();
  }
  c.restore();

  // 7. Brand wordmark & subtitle fade-up
  float txtP=easeOutCubic((t-0.34f)/0.34f);
  if(txtP>0f){
   float ty=cy+78f*d+(1f-txtP)*10f*d;
   textPaint.setAlpha(Math.round(255*txtP));
   c.drawText("Nodi",cx,ty,textPaint);
   subPaint.setAlpha(Math.round(215*txtP));
   c.drawText("FAST  •  PRIVATE  •  SHIELDED",cx,ty+20f*d,subPaint);
  }
 }
}
