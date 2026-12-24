package io.nodi.browser;
import android.content.Context;
import android.view.View;
import android.graphics.*;
import android.animation.ValueAnimator;

/** Quiet contour lines drawn behind the shortcuts. */
final class Horizon extends View{
 final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
 final Path wave=new Path();
 float phase;
 final Browser owner;
 ValueAnimator animator;
 Horizon(Browser c){super(c);owner=c;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
 protected void onAttachedToWindow(){
  super.onAttachedToWindow();
  if(!owner.motion()){phase=1;return;}
  ValueAnimator a=animator=ValueAnimator.ofFloat(0,1);a.setDuration(1150);
  a.addUpdateListener(v->{phase=(Float)v.getAnimatedValue();invalidate();});a.start();
 }
 void finish(){if(animator!=null)animator.cancel();phase=1;invalidate();}
 protected void onDetachedFromWindow(){finish();super.onDetachedFromWindow();}
 protected void onDraw(Canvas c){
  float w=getWidth(),h=getHeight(),d=getResources().getDisplayMetrics().density;
  paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(.85f*d);
  for(int i=0;i<24;i++){
   float f=i/23f,base=h*(.81f+.21f*f+.09f*(1-phase));
   paint.setColor(Color.argb((int)((54-39*f)*phase),163,205,206));
   wave.reset();wave.moveTo(-2,base);
   wave.cubicTo(.28f*w,base-h*(.17f-.15f*f),.38f*w,base+.13f*h,w*.65f,base-.02f*h);
   wave.quadTo(.92f*w,base-h*(.15f+.07f*f),w+2,base-h*.09f);c.drawPath(wave,paint);
  }
 }
}
