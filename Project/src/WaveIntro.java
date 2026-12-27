package io.nodi.browser;

import android.animation.*;
import android.graphics.*;
import android.view.*;
import android.view.animation.LinearInterpolator;

final class WaveIntro extends View {
 private final android.graphics.drawable.Drawable mark;
 private final Paint text=new Paint(Paint.ANTI_ALIAS_FLAG);
 private ValueAnimator animator;
 private float t;
 WaveIntro(Browser b){
  super(b);
  setBackgroundResource(b.getResources().getIdentifier("splash_back","drawable",b.getPackageName()));
  setClickable(true);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
  mark=b.getDrawable(b.getResources().getIdentifier("nodi","mipmap",b.getPackageName())).mutate();
  text.setTextAlign(Paint.Align.CENTER);text.setTypeface(Typeface.create("sans-serif-medium",0));
 }
 void start(Runnable done){
  animator=ValueAnimator.ofFloat(0f,1f);
  animator.setDuration(1500);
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
 protected void onDraw(Canvas c){
  float d=getResources().getDisplayMetrics().density;
  float x=getWidth()/2f,y=getHeight()/2f;
  float p=easeOutCubic(t/.45f);
  float wave=(float)Math.sin(Math.PI*clamp(t/.74f));
  int half=Math.round(69*d);
  mark.setBounds(-half,-half,half,half);
  c.save();c.translate(x,y-10*d*wave);c.scale(.92f+.08f*p,.92f+.08f*p);
  mark.draw(c);c.restore();
  float fade=easeOutCubic((t-.23f)/.35f);
  text.setColor(0xfff1f9fc);text.setAlpha(Math.round(255*fade));text.setTextSize(24*d);
  c.drawText("Nodi Browser",x,y+98*d,text);
  text.setColor(0xffb8ddd9);text.setAlpha(Math.round(255*fade));text.setTextSize(11*d);
  c.drawText("FAST  •  PRIVATE  •  SHIELDED",x,y+120*d,text);
 }
}
