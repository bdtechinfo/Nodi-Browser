package io.nodi.browser;

import android.animation.*;
import android.graphics.*;
import android.view.*;
import android.view.animation.LinearInterpolator;

/** The launcher ribbon in 108-unit coordinates, with a travelling crest. */
final class WaveIntro extends View {
 private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final Path path=new Path();
 private final LinearGradient mint=new LinearGradient(28,43,79,63,
  new int[]{0xff77c9b4,0xffd5fff1,0xff78c9b2,0xffa1e3cf,0xffe4fff8},
  new float[]{0,.27f,.54f,.78f,1},Shader.TileMode.CLAMP);
 private float phase;
 private ValueAnimator animator;
 WaveIntro(Browser b){
  super(b);
  setBackgroundResource(b.getResources().getIdentifier("splash_back","drawable",b.getPackageName()));
  setClickable(true);
  setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
 }
 void start(Runnable done){
  animator=ValueAnimator.ofFloat(0,1);animator.setDuration(1600);animator.setRepeatCount(0);
  animator.setInterpolator(new LinearInterpolator());
  animator.addUpdateListener(a->frame((float)a.getAnimatedValue()));
  animator.addListener(new AnimatorListenerAdapter(){
   public void onAnimationEnd(Animator a){
    if(getParent() instanceof ViewGroup)((ViewGroup)getParent()).removeView(WaveIntro.this);
    done.run();
   }
  });
  animator.start();
 }
 void frame(float t){
  phase=Math.min(1,t/.84f);
  float fade=Math.max(0,Math.min(1,(t-.72f)/.28f));
  setAlpha(1-fade*fade*(3-2*fade));invalidate();
 }
 void stop(){
  if(animator!=null){animator.removeAllListeners();animator.cancel();}
 }
 private float y(float x,float y){
  // One crest travels from left to right, easing into the resting ribbon.
  double travel=phase*phase*(3-2*phase);
  double distance=(x-(4+100*travel))/19;
  return y-(float)(7*Math.exp(-distance*distance)*Math.sin(Math.PI*phase));
 }
 private void curve(int a,int b,int c,int d,int e,int f){
  path.cubicTo(a,y(a,b),c,y(c,d),e,y(e,f));
 }
 private void ribbon(boolean highlight){
  path.reset();path.moveTo(24,y(24,59));curve(34,36,44,38,55,48);curve(65,57,72,59,84,46);
  if(highlight){curve(72,61,65,59,55,50);curve(44,40,34,38,24,59);}
  else{curve(74,70,63,68,52,58);curve(42,49,35,49,24,59);}
  path.close();
 }
 protected void onDraw(Canvas c){
  c.save();c.translate(getWidth()/2f,getHeight()/2f);
  float scale=getResources().getDisplayMetrics().density*288/108;
  c.scale(scale,scale);c.translate(-54,-54);
  ribbon(false);c.translate(0,4);paint.setColor(0x50090f13);c.drawPath(path,paint);
  c.translate(0,-2);paint.setColor(0xff448a7a);c.drawPath(path,paint);
  c.translate(0,-2);paint.setShader(mint);c.drawPath(path,paint);paint.setShader(null);
  ribbon(true);paint.setColor(0x82ffffff);c.drawPath(path,paint);c.restore();
 }
}
