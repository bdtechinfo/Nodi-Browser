package io.nodi.browser;

import android.animation.*;
import android.graphics.*;
import android.view.*;
import android.view.animation.LinearInterpolator;

/**
 * Zero-jump 60fps orbital splash intro & portal exit transition.
 * At t=0 the emblem renders at exact 115.2dp (half=57.6dp) centered at (w/2, h/2),
 * matching @drawable/logo pixel-for-pixel so cold-boot never jumps.
 */
final class WaveIntro extends View {
 private final android.graphics.drawable.Drawable mark;
 private final Paint text=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final Paint glow=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final Paint ring=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final Paint shimmer=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final RectF arcBox=new RectF();
 private final RectF badgeBox=new RectF();
 private final RadialGradient haloGrad=new RadialGradient(0,0,1f,0x3c6df2ce,0x0015242b,Shader.TileMode.CLAMP);
 private final SweepGradient orbitGrad=new SweepGradient(0,0,
  new int[]{0x006df2ce,0x226df2ce,0xd8a1e3cf,0xff80f7d5,0x006df2ce},
  new float[]{0f,0.35f,0.82f,0.96f,1f});
 private final LinearGradient sheenGrad=new LinearGradient(-1f,-1f,1f,1f,
  new int[]{0x00ffffff,0x42ffffff,0x00ffffff},
  new float[]{0.32f,0.5f,0.68f},Shader.TileMode.CLAMP);
 private final Matrix sheenMatrix=new Matrix();
 private ValueAnimator animator;
 private float t;

 WaveIntro(Browser b){
  super(b);
  setBackgroundResource(b.getResources().getIdentifier("splash_back","drawable",b.getPackageName()));
  setClickable(true);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
  setLayerType(LAYER_TYPE_HARDWARE,null);
  mark=b.getDrawable(b.getResources().getIdentifier("ic_launcher_fg","drawable",b.getPackageName())).mutate();
  text.setTextAlign(Paint.Align.CENTER);
  text.setTypeface(Typeface.create("sans-serif-medium",0));
  ring.setStyle(Paint.Style.STROKE);
  ring.setStrokeCap(Paint.Cap.ROUND);
  shimmer.setShader(sheenGrad);
 }

 void start(Runnable done){
  animator=ValueAnimator.ofFloat(0f,1f);
  animator.setDuration(1160);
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
  float exit=clamp((t-0.74f)/0.26f);
  float smoothExit=exit*exit*(3f-2f*exit);
  setAlpha(1f-smoothExit);
  float zoom=1f+0.055f*smoothExit;
  setScaleX(zoom);
  setScaleY(zoom);
  invalidate();
 }

 void stop(){
  if(animator!=null){animator.removeAllListeners();animator.cancel();}
  setLayerType(LAYER_TYPE_NONE,null);
 }

 private static float clamp(float x){return x<0f?0f:(x>1f?1f:x);}
 private static float easeOutCubic(float x){float inv=1f-clamp(x);return 1f-inv*inv*inv;}
 private static float easeOutQuint(float x){float inv=1f-clamp(x);return 1f-inv*inv*inv*inv*inv;}

 protected void onDraw(Canvas c){
  float d=getResources().getDisplayMetrics().density;
  float x=getWidth()/2f,y=getHeight()/2f;
  int half=Math.round(57.6f*d);

  // 1) Ambient mint halo expanding smoothly from t > 0
  float aura=easeOutCubic(t/0.55f)*(1f-0.25f*clamp((t-0.72f)/0.28f));
  if(aura>0.01f){
   float r=(72f+24f*aura)*d;
   c.save();c.translate(x,y);c.scale(r,r);
   glow.setShader(haloGrad);
   c.drawCircle(0,0,1f,glow);
   glow.setShader(null);
   c.restore();
  }

  // 2) Dual luminous orbital light-arcs sweeping around the emblem (zero cost, preallocated SweepGradient)
  float sweepProgress=easeOutQuint((t-0.03f)/0.68f);
  float ringFade=clamp(t/0.12f)*(1f-clamp((t-0.78f)/0.22f));
  if(ringFade>0.01f&&sweepProgress>0.01f){
   float radius=69f*d;
   arcBox.set(-radius,-radius,radius,radius);
   // Subtle track circle
   ring.setShader(null);
   ring.setStrokeWidth(1.25f*d);
   ring.setColor(0x1f6df2ce);
   ring.setAlpha(Math.round(48*ringFade));
   c.save();c.translate(x,y);
   c.drawOval(arcBox,ring);

   // Rotating gradient comet arc + counter-arc
   float angle=-105f+250f*sweepProgress;
   float span=108f+82f*(float)Math.sin(Math.PI*sweepProgress);
   c.save();
   c.rotate(angle);
   ring.setShader(orbitGrad);
   ring.setStrokeWidth(2.3f*d);
   ring.setAlpha(Math.round(235*ringFade));
   c.drawArc(arcBox,150f,span,false,ring);
   c.restore();

   // Secondary fine outer pulse ring
   float pulse=easeOutCubic((t-0.16f)/0.62f);
   if(pulse>0f){
    ring.setShader(null);
    ring.setColor(0xffa1e3cf);
    ring.setStrokeWidth(1.1f*d);
    ring.setAlpha(Math.round(95*(1f-pulse)*ringFade));
    c.drawCircle(0,0,(69f+24f*pulse)*d,ring);
   }
   c.restore();
  }

  // 3) Locked t=0 emblem geometry (scale=1.0, dy=0 at t=0), then gentle settle & diagonal specular sheen
  float lift=easeOutCubic((t-0.10f)/0.52f);
  mark.setBounds(-half,-half,half,half);
  c.save();
  c.translate(x,y-5.5f*d*lift);
  mark.draw(c);

  float sheenT=(t-0.18f)/0.44f;
  if(sheenT>0f&&sheenT<1f){
   float offset=(-1.5f+3f*easeOutCubic(sheenT))*half;
   badgeBox.set(-half*0.82f,-half*0.72f,half*0.82f,half*0.72f);
   sheenMatrix.reset();
   sheenMatrix.setScale(half*0.85f,half*0.85f);
   sheenMatrix.postTranslate(offset,offset*0.35f);
   sheenGrad.setLocalMatrix(sheenMatrix);
   shimmer.setAlpha(Math.round(180*(float)Math.sin(Math.PI*sheenT)));
   c.drawRoundRect(badgeBox,18f*d,18f*d,shimmer);
  }
  c.restore();

  // 4) Crisp staggered typography slide-up with mint accent rule
  float titleIn=easeOutQuint((t-0.16f)/0.42f);
  if(titleIn>0.01f){
   float yOff=(1f-titleIn)*11f*d;
   text.setColor(0xfff2f8fb);
   text.setAlpha(Math.round(255*titleIn));
   text.setTextSize(22.5f*d);
   text.setLetterSpacing(0.025f);
   c.drawText("Nodi Browser",x,y+92f*d+yOff,text);

   float lineW=34f*d*easeOutQuint((t-0.24f)/0.38f);
   if(lineW>0.5f){
    ring.setShader(null);
    ring.setColor(0xff6df2ce);
    ring.setStrokeWidth(1.6f*d);
    ring.setAlpha(Math.round(190*titleIn));
    c.drawLine(x-lineW,y+103f*d+yOff,x+lineW,y+103f*d+yOff,ring);
   }

   float subIn=easeOutCubic((t-0.25f)/0.40f);
   if(subIn>0.01f){
    text.setColor(0xff9ad8c8);
    text.setAlpha(Math.round(220*subIn));
    text.setTextSize(10.2f*d);
    text.setLetterSpacing(0.16f);
    c.drawText("FAST  •  PRIVATE  •  SHIELDED",x,y+118f*d+(1f-subIn)*7f*d,text);
   }
   text.setLetterSpacing(0f);
  }
 }
}
