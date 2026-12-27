package io.nodi.browser;

import android.animation.*;
import android.graphics.*;
import android.view.*;
import android.view.animation.LinearInterpolator;

/**
 * Zero-jump 60fps splash intro.
 * Starts at exact 116dp (half=58dp) centered at (w/2, h/2) with scale=1.0 and dy=0,
 * matching @drawable/logo pixel-for-pixel so cold-boot never flashes oversized or jumps.
 */
final class WaveIntro extends View {
 private final android.graphics.drawable.Drawable mark;
 private final Paint text=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final Paint glow=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final RadialGradient haloGrad=new RadialGradient(0,0,1f,0x346df2ce,0x0017262c,Shader.TileMode.CLAMP);
 private ValueAnimator animator;
 private float t;

 WaveIntro(Browser b){
  super(b);
  setBackgroundResource(b.getResources().getIdentifier("splash_back","drawable",b.getPackageName()));
  setClickable(true);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
  setLayerType(LAYER_TYPE_HARDWARE,null);
  mark=b.getDrawable(b.getResources().getIdentifier("ic_launcher_fg","drawable",b.getPackageName())).mutate();
  text.setTextAlign(Paint.Align.CENTER);text.setTypeface(Typeface.create("sans-serif-medium",0));
 }

 void start(Runnable done){
  animator=ValueAnimator.ofFloat(0f,1f);
  animator.setDuration(1120);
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
  float exit=clamp((t-0.76f)/0.24f);
  float smoothExit=exit*exit*(3f-2f*exit);
  setAlpha(1f-smoothExit);
  invalidate();
 }

 void stop(){
  if(animator!=null){animator.removeAllListeners();animator.cancel();}
  setLayerType(LAYER_TYPE_NONE,null);
 }

 private static float clamp(float x){return x<0f?0f:(x>1f?1f:x);}
 private static float easeOutCubic(float x){float inv=1f-clamp(x);return 1f-inv*inv*inv;}

 protected void onDraw(Canvas c){
  float d=getResources().getDisplayMetrics().density;
  float x=getWidth()/2f,y=getHeight()/2f;
  float breath=(float)Math.sin(Math.PI*clamp(t/.74f));

  // Soft mint ambient halo breathing smoothly behind the settled icon
  if(breath>0.01f){
   float r=74f*d+12f*d*breath;
   c.save();c.translate(x,y);c.scale(r,r);
   glow.setShader(haloGrad);
   c.drawCircle(0,0,1f,glow);
   glow.setShader(null);c.restore();
  }

  // Exact 115.2dp (half=57.6dp = 288dp * 0.40) at t=0 -> 100% pixel-identical to @drawable/logo (inset="30%")
  int half=Math.round(57.6f*d);
  mark.setBounds(-half,-half,half,half);
  c.save();
  c.translate(x,y-4f*d*breath);
  float sc=1f+0.032f*breath;
  c.scale(sc,sc);
  mark.draw(c);
  c.restore();

  float fade=easeOutCubic((t-.14f)/.38f);
  if(fade>0f){
   float lift=(1f-fade)*7f*d;
   text.setColor(0xfff1f9fc);text.setAlpha(Math.round(255*fade));text.setTextSize(23*d);
   c.drawText("Nodi Browser",x,y+86*d+lift,text);
   text.setColor(0xff9ad8c8);text.setAlpha(Math.round(220*fade));text.setTextSize(10.5f*d);
   text.setLetterSpacing(0.14f);
   c.drawText("FAST  •  PRIVATE  •  SHIELDED",x,y+106*d+lift,text);
   text.setLetterSpacing(0f);
  }
 }
}
