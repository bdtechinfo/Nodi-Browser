package io.nodi.browser;
import java.io.IOException;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.view.inputmethod.*;
import android.webkit.*;
import android.widget.*;
import java.util.*;
import org.json.*;
import static io.nodi.browser.Transfers.*;

public class Browser extends Activity {
 int ink=0xfff2f4f6, blue=0xffa1e3cf, base=0xff202226, panel=0xff2b2e33, tile=0xff373a40, muted=0xffbac0ca;
 ProgressBar loading;
 final Extras extras=new Extras(this);
 final BrowseFlow flow=new BrowseFlow(this);
 final TabSession session=new TabSession(this);
 WaveIntro intro;
 EditText homeSearch;
 LinearLayout homeSearchBox;
 boolean homeDockedSearch;
 UrlSuggestions urlSuggestions;
 boolean privateBehind;
 void privateWindow(){privateWindow(false);}
 void privateWindow(boolean manager){
  flow.exit=0;
  startActivity(new Intent(this,PrivateWindow.class).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT).putExtra("grid",manager).putExtra("tabLimit",TabSession.limit()).putExtra("displayMode",displayMode).putExtra("websiteMode",prefs.getInt("websiteMode",0)).putExtra("filter",prefs.getBoolean("block",true)));
 }
 protected void onActivityResult(int code,int result,Intent data){
  super.onActivityResult(code,result,data);
  if(code==180&&UpdateJob.available(this)&&getPackageManager().canRequestPackageInstalls())UpdateJob.install(this);
  extras.result(code,result,data);
 }
 void blocking(){
  new AdShieldPanel(this);
 }
 void pip(){
  if(!getPackageManager().hasSystemFeature("android.software.picture_in_picture")){toast("Picture-in-picture unavailable");return;}
  WebView selected=web;
  web.evaluateJavascript("(function(){const v=[...document.querySelectorAll('video')].find(x=>!x.paused);if(!v)return false;v.scrollIntoView({block:'center'});return true})()",result->{
   if(web!=selected||isFinishing())return;
   if(!"true".equals(result)){toast("Play an inline video first");return;}
   try{
    if(!enterPictureInPictureMode(new PictureInPictureParams.Builder().setAspectRatio(new android.util.Rational(16,9)).build()))toast("Picture-in-picture disabled");
   }catch(IllegalStateException ex){toast("Picture-in-picture disabled");}
  });
 }
 public void onPictureInPictureModeChanged(boolean small,android.content.res.Configuration config){
  super.onPictureInPictureModeChanged(small,config);
  if(full!=null||nav==null)return;
  nav.animate().cancel();nav.setVisibility(small?View.GONE:View.VISIBLE);nav.setAlpha(1);nav.setTranslationY(0);nav.setTag(!small);
  top.setVisibility(small||web.getParent()!=frame?View.GONE:View.VISIBLE);
  web.evaluateJavascript("document.querySelectorAll('video').forEach(v=>{if(!v.paused)v.scrollIntoView({block:'center'})})",null);
 }
 void defaultBrowser(){
  android.app.role.RoleManager rm=getSystemService(android.app.role.RoleManager.class);
  if(!rm.isRoleAvailable(android.app.role.RoleManager.ROLE_BROWSER)){toast("Change default browser in Android Settings");return;}
  if(rm.isRoleHeld(android.app.role.RoleManager.ROLE_BROWSER)){toast("Already your default browser");return;}
  startActivityForResult(rm.createRequestRoleIntent(android.app.role.RoleManager.ROLE_BROWSER),31);
 }
 Drawable icon(String key,int size,int color){
  Drawable glyph=getDrawable(getResources().getIdentifier("ic_"+key,"drawable",getPackageName())).mutate();
  glyph.setTint(color==base?base:fg(color));glyph.setBounds(0,0,dp(size),dp(size));return glyph;
 }
 boolean motion(){return android.animation.ValueAnimator.areAnimatorsEnabled()&&!prefs.getBoolean("reduce",false);}
 boolean largeText(){return getResources().getConfiguration().fontScale>=1.3f;}
 int wash(int color,int overlay,int alpha){
  if(color==0)return light?Color.argb(alpha,5,104,84):Color.argb(alpha,255,255,255);
  return (int)new android.animation.ArgbEvaluator().evaluate(alpha/255f,color,overlay);
 }
 Drawable control(int color,int radius){
  StateListDrawable states=new StateListDrawable();
  GradientDrawable focus=bg(color,radius);
  focus.setStroke(dp(2),color==blue||color==0xffffbca9?base:blue);
  states.addState(new int[]{android.R.attr.state_focused},focus);
  int overlay=light||color==blue||color==0xffffbca9?Color.BLACK:Color.WHITE;
  states.addState(new int[]{android.R.attr.state_pressed},bg(wash(surface(color),overlay,light?20:38),radius));
  states.addState(new int[]{android.R.attr.state_hovered},bg(wash(surface(color),overlay,light?12:22),radius));
  states.addState(new int[]{},bg(color,radius));
  int tint=color==blue||color==0xffffbca9?0x30000000:light?0x18056854:0x30ffffff;
  return new RippleDrawable(android.content.res.ColorStateList.valueOf(tint),states,bg(Color.WHITE,radius));
 }
 static final android.view.animation.Interpolator SMOOTH_OUT=new android.view.animation.PathInterpolator(0.16f,1f,0.3f,1f);
 void press(View v){
  v.setOnTouchListener((view,e)->{
   int action=e.getActionMasked();
   boolean down=action==MotionEvent.ACTION_DOWN;
   if(down||action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL)
    view.animate().scaleX(down&&motion()?.95f:1).scaleY(down&&motion()?.95f:1).setInterpolator(SMOOTH_OUT).setStartDelay(0).setDuration(motion()?(down?90:150):0).start();
   return false;
  });
 }
 void pressRow(View v){
  v.setOnTouchListener((view,e)->{
   int action=e.getActionMasked();
   boolean down=action==MotionEvent.ACTION_DOWN;
   if(down||action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL)
    view.animate().scaleX(down&&motion()?.982f:1).scaleY(down&&motion()?.982f:1).setInterpolator(SMOOTH_OUT).setStartDelay(0).setDuration(motion()?(down?85:145):0).start();
   return false;
  });
 }
 ImageButton glyph(String key,String description,Runnable action){
  ImageButton b=new ImageButton(this);b.setContentDescription(description);
  b.setBackground(control(0,20));b.setImageDrawable(icon(key,17,ink));
  b.setMinimumWidth(dp(40));b.setMinimumHeight(dp(40));b.setPadding(dp(8),dp(8),dp(8),dp(8));
  b.setOnClickListener(v->action.run());press(b);return b;
 }
 View shortcut(String key,String text,int color,Runnable action){
  LinearLayout row=box(true);row.setMinimumHeight(dp(48));row.setPadding(dp(9),dp(5),dp(4),dp(5));
  row.setBackground(control(Color.TRANSPARENT,16));
  ImageView symbol=new ImageView(this);symbol.setImageDrawable(icon(key,15,color));
  GradientDrawable sBg=bg((color&0xffffff)|0x1a000000,9);sBg.setStroke(1,(color&0xffffff)|0x26000000);
  symbol.setPadding(dp(6),dp(6),dp(6),dp(6));symbol.setBackground(sBg);
  row.addView(symbol,dp(27),dp(27));
  TextView name=label(text,14,ink);name.setPadding(dp(9),0,0,0);
  name.setTypeface(Typeface.create("sans-serif-medium",0));row.addView(name,new LinearLayout.LayoutParams(0,-2,1));
  row.setOnClickListener(v->action.run());row.setFocusable(true);press(row);return row;
 }
 void shortcuts(LinearLayout parent,String caption,int tint,View... actions){
  LinearLayout group=ListUi.section(this,parent,caption,tint);
  boolean narrow=getResources().getConfiguration().screenWidthDp<320||getResources().getConfiguration().fontScale>1.25f;
  int columns=narrow?1:2;
  for(int i=0;i<actions.length;i+=columns){
   if(i>0){
    View divider=new View(this);divider.setBackgroundColor(divider());
    LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,1);p.setMargins(dp(12),0,dp(12),0);group.addView(divider,p);
   }
   LinearLayout pair=box(true);group.addView(pair);
   for(int j=i;j<Math.min(i+columns,actions.length);j++)pair.addView(actions[j],new LinearLayout.LayoutParams(0,-2,1));
  }
 }
 boolean keyboardVisible,addressEditing;
 final Rect keyboardFrame=new Rect();
 final Runnable finishAddressEdit=()->{
  if(!keyboardVisible&&addressEditing){addressEditing=false;toolbar(true);}
 };
 void addressActivity(){
  addressEditing=true;
  toolbar(false);
  // Physical keyboards do not send an IME visibility transition.
  clock.removeCallbacks(finishAddressEdit);
  if(!keyboardVisible)clock.postDelayed(finishAddressEdit,1400);
 }
 void keyboardChanged(boolean visible){
  if(visible==keyboardVisible)return;
  keyboardVisible=visible;
  clock.removeCallbacks(finishAddressEdit);
  if(!visible)addressEditing=false;
  toolbar(!visible);
 }
 void checkKeyboard(){
  if(Build.VERSION.SDK_INT>=30){
   WindowInsets insets=root.getRootWindowInsets();
   if(insets!=null)keyboardChanged(insets.isVisible(WindowInsets.Type.ime()));
  }else{
   View decor=root.getRootView();
   decor.getWindowVisibleDisplayFrame(keyboardFrame);
   if(keyboardFrame.height()>0)keyboardChanged(decor.getHeight()-keyboardFrame.bottom>dp(100));
  }
 }
 void toolbar(boolean visible){
  if(!prefs.getBoolean("autobar",true))visible=true;
  if(nav==null||full!=null||isInPictureInPictureMode())return;
  boolean show=visible&&!keyboardVisible&&!addressEditing;
  if(nav.getTag()!=null&&nav.getTag().equals(show))return;
  nav.setTag(show);nav.animate().cancel();
  if(!motion()){nav.setAlpha(1);nav.setTranslationY(0);nav.setVisibility(show?View.VISIBLE:View.GONE);return;}
  if(show){
   if(nav.getVisibility()!=View.VISIBLE)nav.setTranslationY(Math.max(nav.getHeight(),dp(54))+dp(8));
   nav.setVisibility(View.VISIBLE);
   nav.animate().alpha(1).translationY(0).setDuration(210).setInterpolator(SMOOTH_OUT).start();
  }
  else nav.animate().alpha(0).translationY(Math.max(nav.getHeight(),dp(54))+dp(8)).setDuration(175).setInterpolator(new android.view.animation.AccelerateInterpolator()).withEndAction(()->{
   if(Boolean.FALSE.equals(nav.getTag()))nav.setVisibility(View.GONE);
  }).start();
 }
 BrowserBars bars;
 LinearLayout root,top,nav;
 FrameLayout frame;
 EditText bar;
 WebView web;
 List<WebView> tabs=new ArrayList<>();
 String playerScript;
 Handler clock=new Handler(Looper.getMainLooper());
 Dialog library,activePanel;
 Runnable libraryRefresh;
 final java.util.Set<WebView> homeOverlay=java.util.Collections.newSetFromMap(new java.util.WeakHashMap<WebView,Boolean>());
 CancellationSignal googleRequest;
 final Set<Dialog> openDialogs=Collections.newSetFromMap(new WeakHashMap<>());
 VideoPanel activeVideoPanel;
 boolean appVisible=true;
 boolean continueOnExit;
 void registerDialog(Dialog d){if(d!=null)openDialogs.add(d);}
 void unregisterDialog(Dialog d){if(d!=null)openDialogs.remove(d);}
 int panelAnimStyle(){return motion()?getResources().getIdentifier("PanelSlide","style",getPackageName()):0;}
 void openFullPanel(Dialog panel){openPanel(panel,false,null);}
 void openPanel(Dialog panel,boolean nested,Runnable refreshParent){
  flow.exit=0;
  final Dialog previous=activePanel;
  registerDialog(panel);
  panel.setOnDismissListener(d->{
   unregisterDialog(panel);
   if(activePanel!=panel)return;
   activePanel=nested&&previous!=null&&previous.isShowing()?previous:null;
   if(activePanel!=null&&refreshParent!=null&&!isFinishing()&&!isDestroyed())refreshParent.run();
  });
  Window win=panel.getWindow();
  Appearance.bars(win,light);win.setStatusBarColor(base);win.setNavigationBarColor(base);
  win.setBackgroundDrawable(new ColorDrawable(base));
  win.setWindowAnimations(panelAnimStyle());
  View content=win.getDecorView().findViewById(android.R.id.content);
  if(content!=null)applySystemBarInsets(content);
  panel.show();win.setLayout(-1,-1);
  activePanel=panel;
  if(!nested&&previous!=null&&previous!=panel&&previous.isShowing())previous.dismiss();
 }

 static void applySystemBarInsets(View target){
  if(target==null||Build.VERSION.SDK_INT<30)return;
  final int pl=target.getPaddingLeft(),pt=target.getPaddingTop(),pr=target.getPaddingRight(),pb=target.getPaddingBottom();
  target.setOnApplyWindowInsetsListener((v,insets)->{
   android.graphics.Insets sys=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
   android.graphics.Insets ime=insets.getInsets(WindowInsets.Type.ime());
   v.setPadding(pl+sys.left,pt+sys.top,pr+sys.right,pb+Math.max(sys.bottom,ime.bottom));
   return insets;
  });
  if(target.isAttachedToWindow())target.requestApplyInsets();
 }
 View full;
 WebChromeClient.CustomViewCallback exit;
 int topVisibility;
 void attachTabSwipe(){
  final float[] start={0,0};
  final boolean[] swiped={false};
  View.OnTouchListener swipe=(v,e)->{
   int action=e.getActionMasked();
   if(action==MotionEvent.ACTION_DOWN){
    start[0]=e.getRawX();start[1]=e.getRawY();swiped[0]=false;
    if(v!=nav&&motion())v.animate().scaleX(.95f).scaleY(.95f).setStartDelay(0).setDuration(100).start();
    return false;
   }
   if(action==MotionEvent.ACTION_MOVE){
    if(swiped[0])return true;
    if(tabs.size()>1){
     float dx=e.getRawX()-start[0],dy=e.getRawY()-start[1];
     if(Math.abs(dx)>dp(44)&&Math.abs(dx)>Math.abs(dy)*1.4f){
      swiped[0]=true;
      v.setPressed(false);
      if(v!=nav)v.animate().scaleX(1).scaleY(1).setDuration(0).start();
      int cur=tabs.indexOf(web);
      int next=(cur+(dx<0?1:-1)+tabs.size())%tabs.size();
      if(next!=cur){
       select(tabs.get(next),dx<0?1:-1);
       v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
      }
      return true;
     }
    }
    return false;
   }
   if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){
    if(v!=nav)v.animate().scaleX(1).scaleY(1).setStartDelay(0).setDuration(motion()?100:0).start();
    if(swiped[0]){swiped[0]=false;v.setPressed(false);return true;}
   }
   return false;
  };
  bindSwipeTree(nav,swipe);
 }
 void bindSwipeTree(View rootView,View.OnTouchListener swipe){
  rootView.setOnTouchListener(swipe);
  if(rootView instanceof ViewGroup){
   ViewGroup g=(ViewGroup)rootView;
   for(int i=0;i<g.getChildCount();i++)bindSwipeTree(g.getChildAt(i),swipe);
  }
 }
 void exitVideo(){
  if(full==null)return;
  frame.removeView(full);full=null;
  nav.setTag(null);toolbar(true);top.setVisibility(topVisibility);
  getWindow().clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
  WebChromeClient.CustomViewCallback cb=exit;exit=null;cb.onCustomViewHidden();
 }
 Drawable threeDotDrawable(int sizeDp,int color){
  int s=dp(sizeDp);
  android.graphics.drawable.ShapeDrawable d=new android.graphics.drawable.ShapeDrawable(new android.graphics.drawable.shapes.Shape(){
   @Override public void draw(Canvas c,Paint p){
    p.setAntiAlias(true);p.setStyle(Paint.Style.FILL);p.setColor(color);
    float cx=getWidth()/2f,h=getHeight(),r=Math.max(1.5f,getWidth()*0.11f);
    c.drawCircle(cx,h*0.24f,r,p);
    c.drawCircle(cx,h*0.50f,r,p);
    c.drawCircle(cx,h*0.76f,r,p);
   }
  });
  d.setIntrinsicWidth(s);d.setIntrinsicHeight(s);
  d.setBounds(0,0,s,s);
  return d;
 }
 Drawable pillControl(int fill,int stroke,int radius){
  GradientDrawable idle=bg(fill,radius);
  if(stroke!=0)idle.setStroke(Math.max(1,dp(1)),stroke);
  GradientDrawable pressed=bg(wash(fill,Color.WHITE,28),radius);
  if(stroke!=0)pressed.setStroke(Math.max(1,dp(1)),stroke);
  StateListDrawable states=new StateListDrawable();
  states.addState(new int[]{android.R.attr.state_pressed},pressed);
  states.addState(new int[]{android.R.attr.state_hovered},pressed);
  states.addState(new int[]{android.R.attr.state_focused},pressed);
  states.addState(new int[]{},idle);
  return new RippleDrawable(android.content.res.ColorStateList.valueOf(0x2cffffff),states,bg(Color.WHITE,radius));
 }
 View selectionBadge(boolean checked){
  final float strokePx=Math.max(1.5f,dp(1)*1.45f);
  return new View(this){
   final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
   final android.graphics.Path tick=new android.graphics.Path();
   @Override protected void onDraw(Canvas c){
    float w=getWidth(),h=getHeight(),cx=w/2f,cy=h/2f,rad=Math.min(w,h)/2f-strokePx*0.6f;
    if(checked){
     p.setStyle(Paint.Style.FILL);p.setColor(blue);
     c.drawCircle(cx,cy,rad,p);
     p.setStyle(Paint.Style.STROKE);p.setColor(base);
     p.setStrokeWidth(Math.max(2f,w*0.125f));
     p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
     tick.reset();
     tick.moveTo(w*0.28f,h*0.52f);
     tick.lineTo(w*0.44f,h*0.68f);
     tick.lineTo(w*0.73f,h*0.35f);
     c.drawPath(tick,p);
    }else{
     p.setStyle(Paint.Style.FILL);p.setColor(0x12ffffff);
     c.drawCircle(cx,cy,rad,p);
     p.setStyle(Paint.Style.STROKE);p.setColor(0x729fb1bc);
     p.setStrokeWidth(strokePx);
     c.drawCircle(cx,cy,rad,p);
    }
   }
  };
 }
 LinearLayout.LayoutParams wrapPillParams(int rightMarginDp){
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,dp(30));
  lp.setMargins(dp(3),0,dp(rightMarginDp),0);
  return lp;
 }
 Button compactPillBtn(String iconKey,int fg,int fill,int stroke,String text,Runnable action){
  Button b=iconBtn(iconKey,13,fg,text,action);
  b.setTextSize(12f);
  b.setTextColor(fg(fg));
  b.setMinHeight(dp(30));b.setMinimumHeight(dp(30));
  b.setPadding(dp(9),dp(3),dp(10),dp(3));
  b.setBackground(pillControl(fill,stroke,10));
  return b;
 }
 Bitmap smartIconBitmap(String key,int sizePx,int color){
  int s=Math.max(8,sizePx);
  Bitmap bm=Bitmap.createBitmap(s,s,Bitmap.Config.ARGB_8888);
  Canvas c=new Canvas(bm);
  drawSmartIcon(c,key,0f,0f,s,color);
  return bm;
 }
 void drawSmartIcon(Canvas c,String key,float x,float y,float s,int color){
  Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  p.setColor(color);
  p.setStyle(Paint.Style.STROKE);
  p.setStrokeWidth(Math.max(1.6f,s*0.135f));
  p.setStrokeCap(Paint.Cap.ROUND);
  p.setStrokeJoin(Paint.Join.ROUND);
  android.graphics.Path path=new android.graphics.Path();
  String k=key==null?"":key;
  switch(k){
   case "tick":
    path.moveTo(x+s*0.18f,y+s*0.52f);
    path.lineTo(x+s*0.41f,y+s*0.75f);
    path.lineTo(x+s*0.84f,y+s*0.26f);
    c.drawPath(path,p);
    break;
   case "close":
    c.drawLine(x+s*0.24f,y+s*0.24f,x+s*0.76f,y+s*0.76f,p);
    c.drawLine(x+s*0.76f,y+s*0.24f,x+s*0.24f,y+s*0.76f,p);
    break;
   case "trash":
    c.drawLine(x+s*0.18f,y+s*0.27f,x+s*0.82f,y+s*0.27f,p);
    c.drawLine(x+s*0.38f,y+s*0.16f,x+s*0.62f,y+s*0.16f,p);
    path.moveTo(x+s*0.27f,y+s*0.27f);
    path.lineTo(x+s*0.31f,y+s*0.84f);
    path.lineTo(x+s*0.69f,y+s*0.84f);
    path.lineTo(x+s*0.73f,y+s*0.27f);
    c.drawPath(path,p);
    c.drawLine(x+s*0.43f,y+s*0.44f,x+s*0.43f,y+s*0.69f,p);
    c.drawLine(x+s*0.57f,y+s*0.44f,x+s*0.57f,y+s*0.69f,p);
    break;
   case "folder":
    path.moveTo(x+s*0.12f,y+s*0.26f);
    path.lineTo(x+s*0.40f,y+s*0.26f);
    path.lineTo(x+s*0.49f,y+s*0.37f);
    path.lineTo(x+s*0.88f,y+s*0.37f);
    path.lineTo(x+s*0.88f,y+s*0.78f);
    path.lineTo(x+s*0.12f,y+s*0.78f);
    path.close();
    c.drawPath(path,p);
    break;
   case "history":
    c.drawCircle(x+s*0.50f,y+s*0.50f,s*0.36f,p);
    path.moveTo(x+s*0.50f,y+s*0.30f);
    path.lineTo(x+s*0.50f,y+s*0.51f);
    path.lineTo(x+s*0.66f,y+s*0.61f);
    c.drawPath(path,p);
    break;
   case "plus":
    c.drawLine(x+s*0.50f,y+s*0.18f,x+s*0.50f,y+s*0.82f,p);
    c.drawLine(x+s*0.18f,y+s*0.50f,x+s*0.82f,y+s*0.50f,p);
    break;
   case "download":
    c.drawLine(x+s*0.50f,y+s*0.16f,x+s*0.50f,y+s*0.64f,p);
    path.moveTo(x+s*0.28f,y+s*0.45f);
    path.lineTo(x+s*0.50f,y+s*0.67f);
    path.lineTo(x+s*0.72f,y+s*0.45f);
    c.drawPath(path,p);
    c.drawLine(x+s*0.20f,y+s*0.83f,x+s*0.80f,y+s*0.83f,p);
    break;
   case "refresh":
    c.drawArc(x+s*0.16f,y+s*0.16f,x+s*0.84f,y+s*0.84f,-40f,295f,false,p);
    path.moveTo(x+s*0.64f,y+s*0.13f);
    path.lineTo(x+s*0.83f,y+s*0.27f);
    path.lineTo(x+s*0.63f,y+s*0.37f);
    c.drawPath(path,p);
    break;
   case "private":
    c.drawLine(x+s*0.12f,y+s*0.44f,x+s*0.88f,y+s*0.44f,p);
    path.moveTo(x+s*0.24f,y+s*0.44f);
    path.lineTo(x+s*0.34f,y+s*0.22f);
    path.lineTo(x+s*0.66f,y+s*0.22f);
    path.lineTo(x+s*0.76f,y+s*0.44f);
    c.drawPath(path,p);
    c.drawCircle(x+s*0.34f,y+s*0.65f,s*0.13f,p);
    c.drawCircle(x+s*0.66f,y+s*0.65f,s*0.13f,p);
    c.drawLine(x+s*0.47f,y+s*0.64f,x+s*0.53f,y+s*0.64f,p);
    break;
   case "sound":
    c.drawRoundRect(x+s*0.36f,y+s*0.15f,x+s*0.64f,y+s*0.58f,s*0.14f,s*0.14f,p);
    c.drawArc(x+s*0.22f,y+s*0.32f,x+s*0.78f,y+s*0.74f,0f,180f,false,p);
    c.drawLine(x+s*0.50f,y+s*0.74f,x+s*0.50f,y+s*0.88f,p);
    break;
   case "translate":
    c.drawLine(x+s*0.15f,y+s*0.26f,x+s*0.65f,y+s*0.26f,p);
    c.drawLine(x+s*0.40f,y+s*0.15f,x+s*0.40f,y+s*0.26f,p);
    c.drawLine(x+s*0.24f,y+s*0.62f,x+s*0.56f,y+s*0.26f,p);
    path.moveTo(x+s*0.52f,y+s*0.85f);
    path.lineTo(x+s*0.69f,y+s*0.44f);
    path.lineTo(x+s*0.86f,y+s*0.85f);
    c.drawPath(path,p);
    break;
   default: // "go" / arrow right
    c.drawLine(x+s*0.18f,y+s*0.50f,x+s*0.80f,y+s*0.50f,p);
    path.moveTo(x+s*0.54f,y+s*0.25f);
    path.lineTo(x+s*0.81f,y+s*0.50f);
    path.lineTo(x+s*0.54f,y+s*0.75f);
    c.drawPath(path,p);
    break;
  }
 }
 Button iconBtn(String iconKey,int iconDp,int iconTint,String text,Runnable action){
  final boolean hasIcon=iconKey!=null&&!iconKey.isEmpty();
  final int iw=hasIcon?dp(iconDp):0,ih=hasIcon?dp(iconDp):0,gap=dp(5);
  final Bitmap[] cachedBm={null};
  final int[] cachedColor={0};
  Button b=new Button(this){
   @Override protected void onMeasure(int wms,int hms){
    super.onMeasure(wms,hms);
    if(hasIcon&&MeasureSpec.getMode(wms)!=MeasureSpec.EXACTLY){
     int desired=getMeasuredWidth()+iw+gap;
     if(MeasureSpec.getMode(wms)==MeasureSpec.AT_MOST)desired=Math.min(desired,MeasureSpec.getSize(wms));
     setMeasuredDimension(desired,getMeasuredHeight());
    }
   }
   @Override protected void onDraw(Canvas canvas){
    if(hasIcon){
     CharSequence cs=getText();
     float tw=cs==null||cs.length()==0?0f:getPaint().measureText(cs.toString());
     int total=iw+(tw>0?gap+(int)Math.ceil(tw):0);
     float startX=Math.max(dp(6),(getWidth()-total)/2f)+getScrollX();
     float iconY=(getHeight()-ih)/2f+getScrollY();
     int color=iconTint!=0?iconTint:getCurrentTextColor();
     if((color>>>24)==0)color=(color&0x00ffffff)|0xff000000;
     if(cachedBm[0]==null||cachedColor[0]!=color){
      cachedColor[0]=color;
      cachedBm[0]=smartIconBitmap(iconKey,iw,color);
     }
     canvas.save();
     canvas.translate((iw+gap)/2f,0f);
     super.onDraw(canvas);
     canvas.restore();
     canvas.drawBitmap(cachedBm[0],startX,iconY,null);
     return;
    }
    super.onDraw(canvas);
   }
  };
  b.setAllCaps(false);b.setSingleLine(true);b.setEllipsize(android.text.TextUtils.TruncateAt.END);
  b.setText(text);b.setTextColor(ink);b.setTextSize(13f);
  b.setTypeface(Typeface.create("sans-serif-medium",0));
  b.setGravity(Gravity.CENTER);
  b.setBackground(control(panel,12));b.setStateListAnimator(null);
  b.setMinWidth(0);b.setMinimumWidth(0);b.setMinHeight(dp(38));
  b.setPadding(dp(11),dp(4),dp(11),dp(4));
  b.setOnClickListener(v->action.run());
  press(b);
  return b;
 }
 int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
 LinearLayout box(boolean row){
  LinearLayout l=new LinearLayout(this);l.setOrientation(row?0:1);
  if(row)l.setGravity(Gravity.CENTER_VERTICAL);return l;
 }
 GradientDrawable bg(int color,int radius){
  GradientDrawable g=new GradientDrawable();g.setColor(surface(color));g.setCornerRadius(dp(radius));return g;
 }
 TextView label(String s,int size,int color){
  TextView v=new TextView(this);v.setText(s);v.setTextColor(color==base?base:fg(color));v.setTextSize(size);
  v.setPadding(dp(12),dp(6),dp(12),dp(6));return v;
 }
 Button btn(String text,Runnable action){
  Button b=new Button(this);b.setAllCaps(false);b.setText(text);b.setTextSize(13);b.setStateListAnimator(null);b.setElevation(0);b.setMinimumHeight(0);b.setMinWidth(0);b.setMinimumWidth(0);
  b.setTextColor(ink);b.setBackground(control(tile,12));b.setPadding(dp(8),dp(5),dp(8),dp(5));b.setMinHeight(dp(42));
  press(b);
  b.setOnClickListener(v->action.run());return b;
 }
 void cell(LinearLayout row,View v){
  LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.setMargins(dp(2),dp(2),dp(2),dp(2));row.addView(v,p);
 }
 void line(LinearLayout l,View v){
  LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(dp(6),dp(2),dp(6),dp(2));l.addView(v,p);
 }
 EditText input(String hint){
  EditText x=new EditText(this);x.setHint(hint);x.setSingleLine();x.setTextColor(ink);x.setHintTextColor(muted);
  x.setPadding(dp(13),dp(6),dp(10),dp(6));x.setBackground(control(tile,15));x.setTextSize(14);x.setMinHeight(dp(42));return x;
 }
 void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
 boolean safe(String u){return u!=null&&(u.startsWith("https://")||u.startsWith("http://"));}
 boolean light,amoled;
 int displayMode;
 int fg(int c){return light?Appearance.foreground(c):c;}
 int surface(int c){return light?Appearance.surface(c):c;}
 int divider(){return light?0xffdce5e8:0xff3b3e43;}
 int panelTheme(){return light?android.R.style.Theme_Material_Light_NoActionBar:android.R.style.Theme_Material_NoActionBar;}
 void palette(){
  displayMode=Appearance.mode(this);
  light=Appearance.light(this,displayMode);amoled=displayMode==Appearance.AMOLED;
  ink=light?0xff182c32:0xfff2f4f6;blue=light?0xff056854:0xffa1e3cf;
  base=light?0xfff3f6f8:amoled?Color.BLACK:0xff202226;
  panel=light?Color.WHITE:amoled?0xff101415:0xff2b2e33;
  tile=light?0xffe4edf0:amoled?0xff1b2123:0xff373a40;
  muted=light?0xff52666f:0xffbac0ca;
  setTheme(getResources().getIdentifier(light?"NodiDay":"Nodi","style",getPackageName()));
 }
 final ViewTreeObserver.OnGlobalLayoutListener layoutListener=this::checkKeyboard;
 void installChrome(){
  root=box(false);syncUnifiedBackdrop(true);root.setFocusableInTouchMode(true);setContentView(root);applySystemBarInsets(root);root.requestFocus();
  bars=new BrowserBars(this,false,()->go(bar.getText().toString()),()->{if(!flow.stop()){flow.state(web).cancelled=false;withPage(web::reload);}});
  top=bars.top;bar=bars.entry;root.addView(top);
  urlSuggestions=new UrlSuggestions(this);
  bar.setOnFocusChangeListener((v,focused)->{
   if(focused){
    addressActivity();
    if(urlSuggestions!=null)urlSuggestions.update(bar,false);
   }else{
    finishAddressEdit.run();
    if(urlSuggestions!=null)urlSuggestions.hide();
   }
   if(!focused&&web!=null){
    if(homeDockedSearch&&(url(web).isEmpty()||homeOverlay.contains(web)))undockHomeSearch();
    else{bar.setText(url(web));bar.setSelection(0);}
   }
  });
  bar.addTextChangedListener(new Watch(){
   public void afterTextChanged(android.text.Editable s){
    if(bar.hasFocus()){
     addressActivity();
     if(urlSuggestions!=null)urlSuggestions.update(bar,false);
    }
   }
  });
  loading=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);loading.setProgressTintList(android.content.res.ColorStateList.valueOf(blue));
  root.addView(loading,-1,dp(2));loading.setVisibility(View.INVISIBLE);
  frame=new FrameLayout(this);root.addView(frame,new LinearLayout.LayoutParams(-1,0,1));
  nav=bars.nav;bars.attachNav(root);
  root.getViewTreeObserver().addOnGlobalLayoutListener(layoutListener);
  bars.addKey("back","Back",false,this::onBackPressed);
  bars.addKey("next","Forward",false,()->{
   if(flow.stop())return;
   if(homeOverlay.remove(web))select(web);
   else if(web.canGoForward())web.goForward();
  });
  bars.addKey("menu","Menu",true,this::menu);
  bars.tabs(this::tabList);
  bars.addKey("home","Home",false,flow::home);
  nav.getChildAt(3).setOnLongClickListener(v->{select(newTab());return true;});
  for(int i=0;i<nav.getChildCount();i++)press(nav.getChildAt(i));
  attachTabSwipe();
 }
 void changeMode(int mode,int scroll){
  if(mode==displayMode)return;
  prefs.edit().putInt("displayMode",mode).apply();
  root.getViewTreeObserver().removeOnGlobalLayoutListener(layoutListener);
  urlSuggestions.hide();frame.removeAllViews();previews.clear();
  palette();installChrome();
  for(WebView tab:tabs)tab.setBackgroundColor(base);
  select(web);
  SettingsPanel next=new SettingsPanel(this,false);
  next.sc.post(()->next.sc.scrollTo(0,scroll));
 }
 String localOwner;
 boolean changingProfile;
 final SharedPreferences.OnSharedPreferenceChangeListener identityChanged=(p,k)->{
  if(!changingProfile&&!isDestroyed()&&!isFinishing()&&!LocalProfile.current(this).equals(localOwner)){
   changingProfile=true;
   if(urlSuggestions!=null)urlSuggestions.hide();
   session.save();session.destroy();flow.exit=0;
   root.setVisibility(View.INVISIBLE);this.previews.clear();
   for(Dialog dialog:new ArrayList<>(openDialogs))if(dialog.isShowing())dialog.dismiss();
   for(WebView tab:tabs){tab.stopLoading();tab.onPause();}
   setIntent(new Intent(this,Browser.class));recreate();
  }
 };
 public void onCreate(Bundle state){
  palette();
  super.onCreate(state);init(this);HostRules.ensureLoaded(this);NetworkShield.applySavedProxy(null);
  localOwner=LocalProfile.current(this);LocalProfile.activate(localOwner);
  CloudAccount.store(this).registerOnSharedPreferenceChangeListener(identityChanged);
  if(state!=null&&!localOwner.equals(state.getString("localOwner",localOwner)))state=null;
  installChrome();
  try(java.io.InputStream in=getAssets().open("player.js");java.util.Scanner scanner=new java.util.Scanner(in,"UTF-8")){
   playerScript=scanner.useDelimiter("\\A").next();
  }catch(IOException e){throw new IllegalStateException(e);}
  session.prepare(state);
  if(state==null&&motion()){
   intro=new WaveIntro(this);
   addContentView(intro,new ViewGroup.LayoutParams(-1,-1));
   intro.start(()->{intro=null;session.ready();});
  }else session.ready();
  if(UpdateJob.available(this)){
   UpdateJob.schedule(this);
   if(state==null)UpdateJob.permission(this,false);
  }
 }
 protected void onNewIntent(Intent i){
  super.onNewIntent(i);
  if("io.nodi.browser.NORMAL_GRID".equals(i.getAction())&&getPackageName().equals(i.getPackage())){
   privateBehind=true;tabList();return;
  }
  session.incoming(i);
 }
 void openInNewTab(String target){
  WebView next=newTab();
  if(next==null)return;
  select(next);
  go(target);
 }
 void handleIntent(Intent i){
  if("io.nodi.browser.UPDATE".equals(i.getAction()))UpdateJob.check(this);
  if(i.getBooleanExtra("files",false))downloads();
  if(i.getBooleanExtra("quickSearch",false)){
   exitVideo();
   if(!url(web).isEmpty()){
    WebView t=newTab();
    if(t==null)return;
    select(t);
   }
   EditText field=homeSearch;
   if(field!=null){
    if(motion())dockHomeSearchToTop();
    else{
     field.requestFocus();
     field.post(()->getSystemService(InputMethodManager.class).showSoftInput(field,InputMethodManager.SHOW_IMPLICIT));
    }
   }
  }
  if(Intent.ACTION_VIEW.equals(i.getAction())&&safe(i.getDataString())){
   exitVideo();
   if(!url(web).isEmpty())openInNewTab(i.getDataString());
   else go(i.getDataString());
  }
 }
 protected void onSaveInstanceState(Bundle out){
  super.onSaveInstanceState(out);session.mark(out);out.putString("localOwner",localOwner);if(changingProfile)return;
  if(web==null||!prefs.getBoolean("restore",true)||!safe(web.getUrl())||MediaLinks.transientUrl(web.getUrl()))return;
  Bundle snapshot=new Bundle();Parcel size=Parcel.obtain();
  try{
   if(web.saveState(snapshot)==null)return;
   size.writeBundle(snapshot);
   if(size.dataSize()<192*1024){out.putBundle("navigation",snapshot);out.putString("activeUrl",web.getUrl());}
  }catch(RuntimeException ignored){}finally{size.recycle();}
 }
 protected void onResume(){
  super.onResume();
  appVisible=true;
  if(prefs.getBoolean("resumeInterrupted",true))resumePaused(this,true);
  flow.drain();
  if(web!=null){
   web.resumeTimers();
   if(!homeOverlay.contains(web))web.onResume();
  }
  syncTabBadge();
  if(activeVideoPanel!=null)activeVideoPanel.refresh();
  if(library!=null&&library.isShowing()&&libraryRefresh!=null)libraryRefresh.run();
 }
 protected void onPause(){
  flow.exit=0;
  appVisible=false;
  if(libraryRefresh!=null)clock.removeCallbacks(libraryRefresh);
  if(activeVideoPanel!=null)activeVideoPanel.stopPolling();
  if(urlSuggestions!=null)urlSuggestions.cancelPending();
  if(web!=null&&!isInPictureInPictureMode()){
   web.onPause();
   web.pauseTimers();
  }
  super.onPause();
 }
 protected void onStop(){
  if(!isChangingConfigurations()&&!isInPictureInPictureMode()&&!continueOnExit&&!prefs.getBoolean("backgroundDownloads",true))
   pauseAll(false);
  HostRules.flushStats();if(!changingProfile)session.save();
  if(!isInPictureInPictureMode())previews.clear();
  super.onStop();
 }
 public void onTrimMemory(int level){
  super.onTrimMemory(level);
  if(level>=TRIM_MEMORY_UI_HIDDEN){
   previews.clear();
   for(WebView w:tabs)if(w!=web)try{w.freeMemory();}catch(Throwable ignored){}
  }
 }
 void syncTabBadge(){
  if(bars==null)return;
  int idx=web==null?0:Math.max(0,tabs.indexOf(web));
  bars.updateTabs(idx+1,tabs.size());
 }
 String url(WebView w){return w.getUrl()!=null?w.getUrl():w.getTag()==null?"":w.getTag().toString();}
 static int option(String key,int fallback,int length){
  int index=prefs.getInt(key,fallback);
  return index>=0&&index<length?index:fallback;
 }
 String modeScript(){
  return ";if(typeof window.__nodiMode==='function')window.__nodiMode('"+new String[]{"auto","always","off"}[option("player_mode",1,3)]+"',"+!motion()+")";
 }
 void injectPlayer(WebView v){
  if(HostRules.isPlayStoreBuild(this)&&HostRules.isRestrictedMediaHost(v.getUrl()))return;
  BrowseFlow.Page state=flow.state(v);
  String resume=state.resume>0?";window.__nodiSeekOnPlay="+state.resume+";":"";
  v.evaluateJavascript(playerScript+modeScript()+resume,null);state.resume=0;
 }
 Context websiteContext(){
  int site=prefs.getInt("websiteMode",0);
  return Appearance.website(this,site);
 }
 WebView newTab(){return newTab(true);}
 WebView newTab(boolean animate){
  return createTab(animate,false);
 }
 WebView createTab(boolean animate,boolean replacing){
  int limit=TabSession.limit();
  if(!replacing&&tabs.size()>=limit){if(animate)flow.notice(UiText.local(this,"Tab limit")+" · "+limit,"Manage",this::tabList);return null;}
  WebView w=new WebView(websiteContext());w.setBackgroundColor(base);tabs.add(w);
  if(animate){syncTabBadge();animateTab();}
  boolean fillOn=prefs.getBoolean("fill",true);
  w.setImportantForAutofill(fillOn?View.IMPORTANT_FOR_AUTOFILL_YES:View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
  WebSettings s=w.getSettings();s.setSaveFormData(fillOn);s.setTextZoom(prefs.getInt("zoom",100));s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);
  s.setLoadsImagesAutomatically(prefs.getBoolean("images",true));s.setBuiltInZoomControls(true);s.setDisplayZoomControls(false);
  s.setSupportMultipleWindows(true);s.setJavaScriptCanOpenWindowsAutomatically(false);
  PageCache.configure(s,prefs.getBoolean("fastBack",true));
  w.setOnLongClickListener(v->longPress(w));
  final float[] pullStart={0,0};
  final boolean[] pullArmed={false};
  w.setOnTouchListener((v,e)->{
   if(web!=w||full!=null||homeOverlay.contains(w)||url(w).isEmpty())return false;
   int act=e.getActionMasked();
   if(act==MotionEvent.ACTION_DOWN){
    flow.state(w).scroll=0;pullStart[0]=e.getRawX();pullStart[1]=e.getRawY();pullArmed[0]=w.getScrollY()==0;
   }else if(act==MotionEvent.ACTION_MOVE&&pullArmed[0]){
    if(w.getScrollY()>0){pullArmed[0]=false;if(w.getTranslationY()>0)w.setTranslationY(0);return false;}
    float dy=e.getRawY()-pullStart[1],dx=Math.abs(e.getRawX()-pullStart[0]);
    if(dy>dp(32)&&dy>dx*1.8f){
     float pull=Math.min(dp(64),(dy-dp(32))*0.42f);
     w.setTranslationY(pull);
    }else if(dy<=0&&w.getTranslationY()>0){w.setTranslationY(0);}
   }else if(act==MotionEvent.ACTION_UP||act==MotionEvent.ACTION_CANCEL){
    float pulled=w.getTranslationY();
    if(pulled>0)w.animate().translationY(0).setDuration(motion()?160:0).start();
    if(act==MotionEvent.ACTION_UP&&pullArmed[0]&&pulled>=dp(56)){
     w.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
     w.reload();
     toast("Reloading…");
    }
    pullArmed[0]=false;
   }
   return false;
  });
  final int[] travel={0};
  w.setOnScrollChangeListener((v,x,y,oldX,oldY)->{
   if(web!=w||full!=null||isInPictureInPictureMode())return;
   int delta=y-oldY;
   if(Math.abs(delta)<2)return;
   if(y<=dp(24)){travel[0]=0;top.setVisibility(View.VISIBLE);top.animate().cancel();top.setTranslationY(0f);top.setAlpha(1f);flow.state(w).collapsed=false;toolbar(true);return;}
   if((delta>0)!=(travel[0]>0))travel[0]=0;
   travel[0]+=delta;
   if(Math.abs(travel[0])>=dp(48)){
    boolean down=travel[0]>0;
    if(flow.enabled()&&prefs.getBoolean("autobar",true)&&!addressEditing){
     flow.state(w).collapsed=down;
    }
    toolbar(!down);
    travel[0]=0;
   }
  });
  MediaLinks media=new MediaLinks();
  w.setWebViewClient(new FilteredClient(prefs.getBoolean("block",true)){
   public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){
    String next=r.getUrl().toString();
    if(!safe(next))return true;
    if(r.isForMainFrame()&&r.hasGesture())flow.state(v).cancelled=false;
    if(enabled&&prefs.getBoolean("blockPopups",true)&&r.isForMainFrame()&&!r.hasGesture()){
     if(HostRules.blockedRequest(r.getUrl(),lastPageUrl,true,true,true))return true;
    }
    return false;
   }
   public void onLoadResource(WebView v,String u){media.add(v.getUrl(),u);}
   public void doUpdateVisitedHistory(WebView v,String u,boolean reload){
    if(v==web&&tabs.contains(v)&&!changingProfile&&!homeOverlay.contains(v)&&safe(u)&&u.equals(v.getUrl())){
     if(!bar.hasFocus())bar.setText(u);flow.sync();
    }
   }
   public void onPageCommitVisible(WebView v,String u){
    if(motion()&&v==web&&v.getAlpha()<1f)v.animate().alpha(1f).setDuration(150).setInterpolator(SMOOTH_OUT).start();
   }
   public void onPageStarted(WebView v,String u,Bitmap icon){
    if(changingProfile||!tabs.contains(v))return;
    BrowseFlow.Page before=flow.state(v);if(before.cancelled&&before.expected.equals(u))return;
    flow.begin(v,u==null?"":u);if(v==web&&v.getParent()==frame&&!homeOverlay.contains(v))flow.sync();
    lastPageUrl=u==null?"":u;
    if(web==v)bars.loadedPage(null);
    previews.remove(v);
    media.reset(u);travel[0]=0;
    if(motion()&&v==web)v.setAlpha(.92f);
    injectCosmeticFallback(v,u);
    if(web==v&&!homeOverlay.contains(v)&&!bar.hasFocus()){bar.setText(u);bar.setSelection(0);}
   }
   public boolean onRenderProcessGone(WebView dead,RenderProcessGoneDetail reason){
    int index=tabs.indexOf(dead);if(index<0)return true;
    boolean selected=dead==web,home=homeOverlay.remove(dead);
    BrowseFlow.Page old=flow.state(dead);String target=old.expected;
    if(dead.getParent() instanceof ViewGroup)((ViewGroup)dead.getParent()).removeView(dead);
    tabs.remove(index);flow.removed(dead);previews.remove(dead);FramePlayer.clear(dead);
    if(selected)web=null;dead.destroy();
    WebView replacement=createTab(false,true);
    if(replacement==null){if(selected&&!tabs.isEmpty())select(tabs.get(0));return true;}
    tabs.remove(replacement);tabs.add(index,replacement);
    BrowseFlow.Page fresh=flow.state(replacement);fresh.id=old.id;fresh.title=old.title;fresh.restoring=true;
    if(safe(target)&&!MediaLinks.transientUrl(target)){replacement.setTag(target);if(home)homeOverlay.add(replacement);}
    if(selected){select(replacement);toast("Page process stopped. Restoring tab.");}else syncTabBadge();
    return true;
   }
   public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){
    if(!r.isForMainFrame()||flow.stale(v,r.getUrl().toString()))return;
    BrowseFlow.Page p=flow.state(v);p.cancelled=true;p.loading=false;flow.sync();
    if(flow.speculative==v){flow.speculative=null;flow.drain();}super.onReceivedError(v,r,e);
   }
   public void onPageFinished(WebView v,String u){
    if(changingProfile||flow.stale(v,u))return;flow.finished(v,u);
    lastPageUrl=u==null?"":u;
    if(web==v&&!homeOverlay.contains(v)&&u!=null&&u.equals(v.getUrl()))bars.loadedPage(u);
    if(v.getAlpha()<1f)v.animate().alpha(1f).setDuration(140).start();
    if(v.getSettings().getUseWideViewPort()){
     v.evaluateJavascript("(()=>{var m=document.querySelector('meta[name=viewport]');if(!m){m=document.createElement('meta');m.name='viewport';if(document.head)document.head.appendChild(m);}m.content='width=1280';})();",null);
    }
    if(safe(u)){injectCosmeticFallback(v,u);injectPlayer(v);injectVisitedStyle(v);}
    if(web==v&&!homeOverlay.contains(v)&&!bar.hasFocus()){bar.setText(u);bar.setSelection(0);}
   }
  });
  FilteredClient.attachDocumentStartShield(w);
  FramePlayer.attach(this,w,media);
  w.setWebChromeClient(new WebChromeClient(){
   public void onReceivedTitle(WebView v,String title){
    if(changingProfile||!tabs.contains(v)||title==null||title.isEmpty())return;
    BrowseFlow.Page p=flow.state(v);p.title=title;
    if(p.seen&&p.expected.equals(v.getUrl())&&prefs.contains("visit:"+p.expected))prefs.edit().putString("pageTitle:"+p.expected,title).apply();
   }
   public boolean onCreateWindow(WebView view,boolean isDialog,boolean isUserGesture,Message resultMsg){
    if(view!=web||!isUserGesture){if(view==web)toast("Popup blocked");return false;}
    WebView.HitTestResult hit=view.getHitTestResult();
    String target=hit!=null?hit.getExtra():null;
    if(resultMsg!=null&&resultMsg.obj instanceof WebView.WebViewTransport){
     if(safe(target)&&HostRules.blocked(Uri.parse(target).getHost(),false,prefs.getBoolean("block",true)))return false;
     WebView child=newTab();if(child==null)return false;
     select(child);attach();((WebView.WebViewTransport)resultMsg.obj).setWebView(child);
     resultMsg.sendToTarget();return true;
    }
    if(safe(target)){
     if(HostRules.blocked(Uri.parse(target).getHost(),false,prefs.getBoolean("block",true)))return false;
     openInNewTab(target);
     return true;
    }
    return false;
   }
   public boolean onShowFileChooser(WebView view,ValueCallback<Uri[]> cb,FileChooserParams params){
    if(view!=web||!safe(view.getUrl()))return false;
    return extras.pick(cb,params);
   }
   public void onShowCustomView(View view,CustomViewCallback cb){
    if(w!=web||full!=null){cb.onCustomViewHidden();return;}
    full=view;exit=cb;topVisibility=top.getVisibility();
    top.setVisibility(View.GONE);nav.setVisibility(View.GONE);
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
    view.setBackgroundColor(Color.BLACK);frame.addView(view,new FrameLayout.LayoutParams(-1,-1));
   }
   public void onHideCustomView(){exitVideo();}
   public void onProgressChanged(WebView v,int progress){
    if(!tabs.contains(v)||flow.state(v).cancelled)return;
    if(v==web&&!homeOverlay.contains(v)){loading.setVisibility(progress>=100?View.INVISIBLE:View.VISIBLE);loading.setProgress(progress,motion()&&progress>loading.getProgress());}
    if(progress>=30&&safe(v.getUrl()))injectPlayer(v);
   }
   public boolean onJsPrompt(WebView v,String page,String message,String u,JsPromptResult result){
    if("nodi:watch-progress".equals(message)){
     result.cancel();
     if(v!=web||!appVisible||flow.covered(v)||!safe(page)||!page.equals(v.getUrl())||u==null||u.length()>80)return true;
     try{
      JSONArray info=new JSONArray(u);long elapsed=info.getLong(0),duration=info.getLong(1);
      if(duration>0&&duration<604800&&elapsed>=Math.min(5,duration)&&elapsed<=duration)
       VisitLog.record(page,v.getTitle(),true,elapsed,duration);
     }catch(JSONException ignored){}
     return true;
    }
    if("nodi:pair-unavailable".equals(message)){
     result.cancel();
     if(v==web&&appVisible&&PairedVideo.supports(page)&&page.equals(v.getUrl()))
      v.post(()->{if(web==v&&page.equals(v.getUrl())&&appVisible)missingSource(v,()->resolvePair(v));});
     return true;
    }
    if("nodi:paired-video".equals(message)){
     result.cancel();
     if(v==web&&appVisible&&safe(page)&&page.equals(v.getUrl()))v.post(()->PairedVideo.choose(Browser.this,v,page,u));
     return true;
    }
    boolean candidates="nodi:playlist-options".equals(message);
    boolean protectedVideo="nodi:protected".equals(message);
    if("nodi:blob-download".equals(message)){
     result.cancel();
     if(v==web&&u!=null&&u.startsWith("data:")&&u.length()<=36000000)v.post(()->saveDataUrl(u,null));
     return true;
    }
    if(!candidates&&!protectedVideo&&!"nodi:download-video".equals(message))return false;
    result.cancel();
    if(v!=web||!safe(page)||!safe(v.getUrl()))return true;
    Uri from=Uri.parse(page),current=Uri.parse(v.getUrl());
    if(!from.getScheme().equals(current.getScheme())||!java.util.Objects.equals(from.getAuthority(),current.getAuthority())){
     toast("Open the video in its own tab first");return true;
    }
    v.post(()->{
     if(v!=web||isFinishing()||isDestroyed())return;
     if(HostRules.isPlayStoreBuild(Browser.this)&&(HostRules.isRestrictedMediaHost(v.getUrl())||HostRules.isRestrictedMediaHost(u))){
      toast("Downloading from this streaming platform is disabled");return;
     }
     if(protectedVideo){toast("Protected playback cannot be downloaded");return;}
     if(candidates||!MediaLinks.secure(u)){
      LinkedHashSet<String> choices=new LinkedHashSet<>();
      if(candidates&&u!=null&&u.length()<110000)try{
       JSONArray options=new JSONArray(u);
       for(int k=0;k<Math.min(12,options.length());k++){
        String link=options.optString(k);if(MediaLinks.secure(link))choices.add(link);
       }
      }catch(Exception ignored){}
      choices.addAll(media.current(v.getUrl()));
      choices.removeIf(link->MediaLinks.initSegment(link));
      showMedia(v,new ArrayList<>(choices));return;
     }
     String type="video/unknown";
     offer(u,null,type,-1,v.getTitle());
    });return true;
   }
  });
  w.setDownloadListener((u,agent,cd,m,len)->{
   if(w!=web||u==null)return;
   if(u.startsWith("data:")){saveDataUrl(u,cd);return;}
   if(u.startsWith("blob:")){
    w.evaluateJavascript("(function(){fetch("+JSONObject.quote(u)+").then(r=>r.blob()).then(b=>{if(b.size>26214400)return;var f=new FileReader();f.onloadend=function(){if(typeof f.result==='string')window.prompt('nodi:blob-download',f.result);};f.readAsDataURL(b);}).catch(function(){});})()",null);
    return;
   }
   offer(u,cd,m,len,null);
  });
  return w;
 }
 void resolvePair(WebView owner){
  if(web!=owner||!appVisible||!PairedVideo.supports(owner.getUrl()))return;
  owner.evaluateJavascript("if(typeof window.__nodiResolvePair==='function')window.__nodiResolvePair();else window.prompt('nodi:pair-unavailable','')",null);
 }
 void missingSource(WebView owner,Runnable rescan){
   new Prompt.Builder(this).setTitle("No downloadable source yet")
    .setMessage("Play for a few seconds and scan again, or enter a direct HTTPS link. Some players only provide protected or temporary media.")
    .setPositiveButton("Scan again",(dialog,i)->{if(web==owner)rescan.run();})
    .setNeutralButton("Enter link",(dialog,i)->manualDownload()).setNegativeButton("Close",null).show();
 }
 void showMedia(WebView owner,ArrayList<String> links){
  showMedia(owner,links,()->owner.evaluateJavascript("if(typeof window.__nodiRescan==='function')window.__nodiRescan()",null));
 }
 void showMedia(WebView owner,ArrayList<String> links,Runnable rescan){
  if(links.isEmpty()){
   if(PairedVideo.supports(owner.getUrl()))resolvePair(owner);else missingSource(owner,rescan);
   return;
  }
  LinearLayout l=box(false);l.setPadding(dp(14),dp(10),dp(14),dp(14));
  LinearLayout head=box(true);cell(head,label("Media on this page",19,ink));l.addView(head);
  ScrollView sc=new ScrollView(this);sc.addView(l);Dialog d=sheet(sc);
  head.addView(glyph("close","Close",d::dismiss));
  line(l,label("Check the source. Other videos may be listed.",13,muted));
  LinearLayout sources=box(false);sources.setBackground(bg(panel,18));l.addView(sources);
  String pageTitle=owner.getTitle();int pageSerial=flow.state(owner).serial;
  java.util.concurrent.ExecutorService probes=java.util.concurrent.Executors.newFixedThreadPool(3);
  d.setOnDismissListener(x->probes.shutdownNow());
  int index=0;
  for(String link:links){
   Uri address=Uri.parse(link);
   String kind=Playlist.matches(link)?"HLS":StreamArchive.dash(link)?"DASH":"Video";
   String file=address.getLastPathSegment();
   String summary=kind+"  ·  "+address.getHost()+"   #"+(++index);
   String hint=MediaInfo.hint(file);
   LinearLayout card=ListUi.row(this,sources,kind.equals("Video")?blue:SettingsPanel.LAVENDER,kind.equals("Video")?"play":"waves",summary+"\n"+(file==null?"":file),
    (hint.isEmpty()?"Resolution …":hint)+"   ·   Size …   ·   Duration …");
   card.setTag("media"+index);ListUi.end(this,card,"next",muted);
   TextView item=ListUi.title(card);item.setContentDescription(item.getText());item.setMaxLines(largeText()?5:3);item.setEllipsize(android.text.TextUtils.TruncateAt.END);
   TextView details=(TextView)ListUi.text(card).getChildAt(1);details.setTextColor(blue);details.setTag("meta"+index);
   MediaInfo info=new MediaInfo();
   card.setOnClickListener(v->{
    d.dismiss();
    if(owner!=web){toast("Open the source tab first");return;}
    long bytes=info.approximate||info.hlsSource||!kind.equals("Video")?-1:info.bytes;
    offer(link,null,info.hlsSource?"application/vnd.apple.mpegurl":"video/unknown",bytes,pageTitle);
   });
   probes.execute(()->{
    try{info.inspect(new java.net.URL(link),0,0);}catch(Exception unavailable){}
    if(Thread.currentThread().isInterrupted())return;
    runOnUiThread(()->{
     if(!d.isShowing()||isDestroyed()||owner!=web||flow.state(owner).serial!=pageSerial)return;
     String amount=info.bytes>0?(info.approximate?"≈ ":"")+size(info.bytes):"Unknown size";
     if(info.hlsSource&&kind.equals("Video")){item.setText("HLS"+summary.substring(5)+"\n"+(file==null?"":file));item.setContentDescription(item.getText());}
     String pixels=info.resolution.isEmpty()?hint:info.resolution;
     details.setText((pixels.isEmpty()?"Unknown resolution":pixels)+"   ·   "+amount+"   ·   "+info.duration());
    });
   });
  }
  probes.shutdown();
 }
  void manualDownload(){
  EditText link=input("https://…");link.setInputType(17);
  new Prompt.Builder(this).setTitle("Download from URL").setView(link).setPositiveButton("Continue",(d,i)->{
   String u=link.getText().toString().trim();
   if(MediaLinks.secure(u))offer(u,null,null,-1,null);else toast("Enter a valid HTTPS file link");
  }).setNegativeButton("Cancel",null).show();
 }
 protected void onDestroy(){
  CloudAccount.store(this).unregisterOnSharedPreferenceChangeListener(identityChanged);
  appVisible=false;
  if(urlSuggestions!=null)urlSuggestions.cancelPending();
  if(root!=null&&root.getViewTreeObserver().isAlive())root.getViewTreeObserver().removeOnGlobalLayoutListener(layoutListener);
  if(googleRequest!=null){googleRequest.cancel();googleRequest=null;}
  if(intro!=null)intro.stop();
  session.destroy();
  extras.cancelFiles();
  clock.removeCallbacksAndMessages(null);
  for(Dialog d:new ArrayList<>(openDialogs)){
   try{if(d!=null&&d.isShowing())d.dismiss();}catch(Exception ignored){}
  }
  openDialogs.clear();
  activePanel=null;
  library=null;
  previews.clear();
  frame.removeAllViews();
  for(WebView w:tabs){FramePlayer.clear(w);w.destroy();}
  super.onDestroy();
 }
 void injectVisitedStyle(WebView v){
  v.evaluateJavascript("(function(){if(document.getElementById('__nodi_visited'))return;var s=document.createElement('style');s.id='__nodi_visited';s.textContent='@media(prefers-reduced-motion:no-preference){@view-transition{navigation:auto}::view-transition-old(root){animation-duration:150ms}::view-transition-new(root){animation-duration:170ms}}a:visited,a[data-nodi-visited=\"1\"]{background-color:rgba(161,227,207,0.18)!important;border-radius:3px!important;}';(document.head||document.documentElement).appendChild(s);})()",null);
 }
 void markLinkVisited(WebView v,String link){
  if(v==null||link==null)return;
  v.evaluateJavascript("(function(u){document.querySelectorAll('a[href]').forEach(function(a){if(a.href===u)a.setAttribute('data-nodi-visited','1');});})("+JSONObject.quote(link)+")",null);
 }
 static final int[][] HOME_THEMES={
  {0xff181d24,0xff232f33,0xff181d24},
  {0xff1c1d28,0xff312e40,0xff1c1d28},
  {0xff201f21,0xff38312c,0xff201f21},
  {0xff0f1219,0xff1c2230,0xff0f1219},
  {0xff0f202e,0xff1b4143,0xff0f2028},
  {0xff12232d,0xff223f4d,0xff11222b}
 };
 int[] currentThemeColors(){
  if(amoled)return Appearance.BLACK;
  return (light?Appearance.DAY:HOME_THEMES)[Math.max(0,Math.min(HOME_THEMES.length-1,prefs.getInt("theme",0)))];
 }
 void syncSystemBars(){
  Appearance.bars(getWindow(),light);int[] c=currentThemeColors();
  getWindow().setStatusBarColor(c[0]);
  getWindow().setNavigationBarColor(c[2]);
 }
 void syncUnifiedBackdrop(boolean onHome){
  Appearance.bars(getWindow(),light);int[] c=currentThemeColors();
  if(root!=null)root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,c));
  if(frame!=null)frame.setBackgroundColor(Color.TRANSPARENT);
  if(top!=null)top.setBackgroundColor(Color.TRANSPARENT);
  if(getWindow()!=null){
   getWindow().setStatusBarColor(c[0]);
   getWindow().setNavigationBarColor(c[2]);
  }
 }
 final Map<WebView,Bitmap> previews=new HashMap<>();
 void snapshot(){
  if(web==null||frame.getWidth()==0||frame.getHeight()==0||full!=null)return;
  int width=Math.min(320,frame.getWidth());
  int height=Math.min(640,width*frame.getHeight()/frame.getWidth());
  if(height<1)return;
  Bitmap thumb=Bitmap.createBitmap(width,height,Bitmap.Config.RGB_565);
  Canvas canvas=new Canvas(thumb);
  canvas.drawColor(base);
  float scale=(float)width/frame.getWidth();
  canvas.scale(scale,scale);
  frame.draw(canvas);
  previews.put(web,thumb);
 }
 void animateTab(){
  if(!motion()||web==null||!bars.count.isShown())return;
  bars.count.post(()->{
   if(!motion()||isDestroyed()||!bars.count.isShown())return;
   int[] point=new int[2];
   bars.count.getLocationInWindow(point);
   ViewGroup decor=(ViewGroup)getWindow().getDecorView();
   ImageView tile=new ImageView(this);
   tile.setBackground(control(panel,12));
   tile.setImageDrawable(icon("tabs",24,blue));
   tile.setPadding(dp(10),dp(10),dp(10),dp(10));
   int side=dp(64);
   tile.layout(0,0,side,side);
   tile.setTranslationX((decor.getWidth()-side)/2f);
   tile.setTranslationY(decor.getHeight()*.42f);
   decor.getOverlay().add(tile);
   tile.animate().translationX(point[0]+bars.count.getWidth()/2f-side/2f)
    .translationY(point[1]+bars.count.getHeight()/2f-side/2f)
    .scaleX(.36f).scaleY(.36f).alpha(.35f).setDuration(480)
    .setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator())
    .withEndAction(()->decor.getOverlay().remove(tile)).start();
  });
 }
 void select(WebView w){select(w,0);}
 void select(WebView w,int direction){
  if(w==null)return;
  frame.animate().cancel();
  frame.setTranslationX(0);frame.setAlpha(1);
  if(w==web&&w.getParent()==frame&&!homeOverlay.contains(w)){syncTabBadge();toolbar(true);return;}
  snapshot();
  boolean sliding=direction!=0&&motion();
  if(sliding){
   frame.setTranslationX(direction*Math.min(dp(88),frame.getWidth()*.22f));
   frame.setAlpha(.83f);
   frame.animate().translationX(0).alpha(1).setDuration(265).setInterpolator(SMOOTH_OUT).start();
  }
  root.requestFocus();toolbar(true);loading.setVisibility(View.INVISIBLE);if(web!=null)web.onPause();web=w;syncTabBadge();web.resumeTimers();web.onResume();frame.removeAllViews();bar.setText(url(w));flow.selected(w);
  bars.loadedPage(!homeOverlay.contains(w)&&w.getProgress()==100?w.getUrl():null);
  if(homeOverlay.contains(w)){bar.setText("");w.onPause();}
  else if(!url(w).isEmpty()){
   attach();if(flow.state(w).collapsed)top.setVisibility(View.GONE);if(w.getUrl()==null&&!flow.state(w).loading){flow.begin(w,url(w));w.loadUrl(url(w));}return;
  }
  top.animate().cancel();top.setAlpha(1f);top.setTranslationY(0f);top.setScaleX(1f);top.setScaleY(1f);
  homeDockedSearch=false;
  top.setVisibility(View.GONE);
  syncUnifiedBackdrop(true);
  frame.addView(new Horizon(this));
  ScrollView sc=new ScrollView(this);sc.setFillViewport(true);sc.setVerticalScrollBarEnabled(false);
  LinearLayout h=box(false);h.setGravity(Gravity.CENTER_HORIZONTAL);
  int width=Math.min(dp(440),getResources().getDisplayMetrics().widthPixels-dp(32));
  h.setPadding(0,dp(6),0,dp(18));
  LinearLayout signalsWrap=box(true);signalsWrap.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
  LinearLayout signals=box(true);
  signals.setBackground(bars.glassSurface(0xdd1e2831,0x246df2ce,22));
  signals.setPadding(dp(4),dp(3),dp(4),dp(3));
  signals.addView(new ShieldLight(this,false,this::blocking),dp(40),dp(40));
  View sigGap=new View(this);
  signals.addView(sigGap,dp(4),dp(1));
  signals.addView(new ShieldLight(this,true,()->new VpnPanel(this)),dp(40),dp(40));
  signalsWrap.addView(signals,-2,-2);
  h.addView(signalsWrap,width,dp(46));
  // Top flexible spacer balances with bottom spacer so Home content sits comfortably centered vertically
  h.addView(new Space(this),new LinearLayout.LayoutParams(1,0,0.92f));
  TextView brand=label("Nodi Browser",28,ink);brand.setGravity(Gravity.CENTER);brand.setAutoSizeTextTypeUniformWithConfiguration(18,28,1,android.util.TypedValue.COMPLEX_UNIT_SP);brand.setMaxLines(1);brand.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));brand.setLetterSpacing(.035f);
  Drawable brandLogo=getDrawable(getResources().getIdentifier("ic_brand_mark","drawable",getPackageName()));
  if(light&&brandLogo!=null){
   brandLogo=new LayerDrawable(new Drawable[]{bg(0xff1b323c,13),new InsetDrawable(brandLogo,dp(5))});
  }
  if(brandLogo!=null){brandLogo=brandLogo.mutate();brandLogo.setBounds(0,0,dp(52),dp(45));}
  brand.setCompoundDrawables(brandLogo,null,null,null);brand.setCompoundDrawablePadding(dp(11));h.addView(brand,-2,-2);h.setFocusableInTouchMode(true);h.requestFocus();
  GradientDrawable searchGlass=bg(0xff233039,28);searchGlass.setStroke(Math.max(1,dp(1)),(light?0x76056854:0x306df2ce));
  LinearLayout searchBox=box(true);homeSearchBox=searchBox;searchBox.setBackground(searchGlass);searchBox.setPadding(dp(3),dp(2),dp(5),dp(2));
  EditText search=input(largeText()?"Search":"Search or enter URL");homeSearch=search;search.setBackground(null);search.setPadding(dp(12),dp(8),dp(6),dp(8));search.setInputType(17);
  search.setCompoundDrawables(icon("search",19,0xff6df2ce),null,null,null);search.setCompoundDrawablePadding(dp(9));
  search.setImeOptions(EditorInfo.IME_ACTION_GO);search.setOnEditorActionListener((v,a,k)->{go(search.getText().toString());return true;});
  searchBox.addView(search,new LinearLayout.LayoutParams(0,-2,1));
  ImageButton submit=bars.roundGoButton(()->{if(search.length()>0)go(search.getText().toString());});
  submit.setVisibility(View.GONE);
  Runnable syncHomeGo=()->{
   boolean show=search.hasFocus()&&search.getText()!=null&&search.getText().toString().trim().length()>0;
   submit.setVisibility(show?View.VISIBLE:View.GONE);
  };
  search.setOnClickListener(v->{addressActivity();if(motion())dockHomeSearchToTop();});
  searchBox.setOnClickListener(v->{if(motion())dockHomeSearchToTop();else{search.requestFocus();addressActivity();}});
  search.setOnFocusChangeListener((v,f)->{
   if(f)addressActivity();else{finishAddressEdit.run();if(urlSuggestions!=null&&!homeDockedSearch)urlSuggestions.hide();}
   searchGlass.setStroke(Math.max(1,dp(1)),f?fg(0xff6df2ce):(light?0x76056854:0x306df2ce));
   searchGlass.setColor(surface(f?0xff19333b:0xff233039));
   syncHomeGo.run();
   if(f&&motion()&&search.isShown()&&!homeDockedSearch&&search.getText().length()==0)dockHomeSearchToTop();
   else if(f&&urlSuggestions!=null&&!homeDockedSearch)urlSuggestions.update(search,true);
  });
  submit.setImageDrawable(icon("go",16,0xff80f7d5));
  submit.setBackground(null);
  search.addTextChangedListener(new Watch(){public void afterTextChanged(android.text.Editable s){
   if(search.hasFocus()){
    addressActivity();
    if(urlSuggestions!=null&&!homeDockedSearch)urlSuggestions.update(search,true);
   }
   syncHomeGo.run();
  }});
  searchBox.addView(submit,new LinearLayout.LayoutParams(dp(48),dp(48)));
  LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(width,-2);p.topMargin=dp(14);h.addView(searchBox,p);
  if(urlSuggestions!=null)urlSuggestions.attachInlineSlot(h,width);
  LinearLayout groups=box(false);h.addView(groups,width,-2);
  ListUi.section(this,groups,"SHORTCUTS",blue).addView(new RecentSites(this),-1,-2);
  shortcuts(groups,"LIBRARY",blue,
   shortcut("download","Downloads",blue,this::downloads),
   shortcut("book","Bookmarks",0xffbad1d5,()->{if(prefs.getBoolean("flowBooks",true))new FolderPanel(this);else links("marks");}),
   shortcut("history","History",0xffbad1d5,()->{if(prefs.getBoolean("flowHistory",true))new VisitLog(this);else links("history");}),
   shortcut("play","Watch later",0xffbad1d5,()->links("later")));
  shortcuts(groups,"BROWSER",blue,
   shortcut("private","Private",0xffbad1d5,this::privateWindow),
   shortcut("shield","Ad block",0xffbad1d5,this::blocking),
   shortcut("tools","Tools",0xffbad1d5,this::tools),
   shortcut("settings","Settings",blue,this::settings));
  h.addView(new Space(this),new LinearLayout.LayoutParams(1,0,1.08f));
  TextView mark=label("jABER-IT™",12,muted);mark.setLetterSpacing(.12f);mark.setPadding(0,dp(16),0,0);h.addView(mark,-2,-2);
  sc.addView(h);frame.addView(sc);
  if(!sliding){reveal(signals,0);reveal(brand,25);reveal(searchBox,55);reveal(groups,95);}
 }

 void dockHomeSearchToTop(){
  if(homeDockedSearch||homeSearchBox==null||!homeSearchBox.isAttachedToWindow())return;
  homeDockedSearch=true;
  String draft=homeSearch!=null&&homeSearch.getText()!=null?homeSearch.getText().toString():"";
  int[] srcPos=new int[2],rootPos=new int[2];
  homeSearchBox.getLocationInWindow(srcPos);
  root.getLocationInWindow(rootPos);
  float startY=Math.max(dp(44),srcPos[1]-rootPos[1]);
  float startScale=homeSearchBox.getWidth()>0&&root.getWidth()>0
   ?Math.max(0.84f,Math.min(1f,(float)homeSearchBox.getWidth()/root.getWidth())):0.92f;

  top.animate().cancel();
  top.setVisibility(View.VISIBLE);
  bar.setText(draft);
  bar.requestFocus();
  bar.setSelection(bar.getText().length());
  if(urlSuggestions!=null)urlSuggestions.update(bar,false);
  InputMethodManager imm=getSystemService(InputMethodManager.class);
  if(imm!=null)imm.showSoftInput(bar,InputMethodManager.SHOW_IMPLICIT);

  if(!motion()){
   homeSearchBox.setVisibility(View.INVISIBLE);
   return;
  }
  homeSearchBox.animate().cancel();
  homeSearchBox.animate().alpha(0f).translationY(-dp(18)).scaleX(0.97f).scaleY(0.97f)
   .setDuration(150).setInterpolator(SMOOTH_OUT)
   .withEndAction(()->{if(homeDockedSearch&&homeSearchBox!=null)homeSearchBox.setVisibility(View.INVISIBLE);}).start();
  top.setAlpha(0.35f);
  top.setTranslationY(startY);
  top.setScaleX(startScale);
  top.setScaleY(0.96f);
  top.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
   .setDuration(240).setInterpolator(SMOOTH_OUT).start();
 }

 void undockHomeSearch(){
  if(!homeDockedSearch)return;
  homeDockedSearch=false;
  if(urlSuggestions!=null)urlSuggestions.hide();
  String draft=bar.getText()!=null?bar.getText().toString():"";
  if(homeSearch!=null&&homeSearch.isAttachedToWindow())homeSearch.setText(draft);
  if(!motion()||homeSearchBox==null||!homeSearchBox.isAttachedToWindow()){
   top.setVisibility(View.GONE);
   top.setAlpha(1f);top.setTranslationY(0f);top.setScaleX(1f);top.setScaleY(1f);
   if(homeSearchBox!=null){homeSearchBox.setVisibility(View.VISIBLE);homeSearchBox.setAlpha(1f);homeSearchBox.setTranslationY(0f);homeSearchBox.setScaleX(1f);homeSearchBox.setScaleY(1f);}
   return;
  }
  int[] srcPos=new int[2],rootPos=new int[2];
  homeSearchBox.getLocationInWindow(srcPos);
  root.getLocationInWindow(rootPos);
  float targetY=Math.max(dp(44),srcPos[1]-rootPos[1]);
  top.animate().cancel();
  top.animate().alpha(0f).translationY(targetY*0.42f).scaleX(0.94f).scaleY(0.96f)
   .setDuration(185).setInterpolator(SMOOTH_OUT).withEndAction(()->{
    if(!homeDockedSearch&&(url(web).isEmpty()||homeOverlay.contains(web))){
     top.setVisibility(View.GONE);
     top.setAlpha(1f);top.setTranslationY(0f);top.setScaleX(1f);top.setScaleY(1f);
    }
   }).start();
  homeSearchBox.animate().cancel();
  homeSearchBox.setVisibility(View.VISIBLE);
  homeSearchBox.setAlpha(0f);
  homeSearchBox.setTranslationY(-dp(16));
  homeSearchBox.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
   .setDuration(210).setInterpolator(SMOOTH_OUT).start();
 }
 void reveal(View v,int delay){
  if(!motion())return;
  v.setAlpha(0);v.setTranslationY(dp(12));
  v.animate().alpha(1).translationY(0).setDuration(210).setStartDelay(Math.min(delay,90)).setInterpolator(SMOOTH_OUT).start();
 }
 void attach(){
  homeDockedSearch=false;
  syncUnifiedBackdrop(false);
  toolbar(true);
  boolean wasGone=top.getVisibility()!=View.VISIBLE;
  top.animate().cancel();top.setTranslationY(0f);top.setScaleX(1f);top.setScaleY(1f);
  top.setVisibility(View.VISIBLE);
  if(wasGone&&motion()){top.setAlpha(0f);top.animate().alpha(1f).setDuration(170).setInterpolator(SMOOTH_OUT).start();}
  else top.setAlpha(1f);
  if(web.getParent()==frame)return;
  frame.removeAllViews();frame.setBackgroundColor(Color.TRANSPARENT);frame.addView(web);
  if(motion()){
   web.setAlpha(0f);web.setTranslationY(dp(8));
   web.animate().alpha(1f).translationY(0f).setDuration(195).setInterpolator(SMOOTH_OUT).start();
  }
 }
 void go(String text){
  if(prefs.getBoolean("flowHistory",true)&&(!text.contains(".")||text.contains(" ")))VisitLog.query(text.trim());
  String u=text.trim();if(u.isEmpty())return;
  if(urlSuggestions!=null)urlSuggestions.hide();
  if(u.startsWith("http://"))u="https://"+u.substring(7);
  if(!safe(u))u=u.contains(".")&&!u.contains(" ")&&!u.contains("://")?"https://"+u:new String[]{"https://www.google.com/search?q=","https://duckduckgo.com/?q=","https://www.bing.com/search?q="}[option("engine",0,3)]+Uri.encode(u);
  if(getCurrentFocus()!=null)getSystemService(InputMethodManager.class).hideSoftInputFromWindow(getCurrentFocus().getWindowToken(),0);bar.clearFocus();getSystemService(InputMethodManager.class).hideSoftInputFromWindow(bar.getWindowToken(),0);
  if(flow.enabled()&&homeOverlay.contains(web)){
   WebView previous=web;int at=tabs.indexOf(previous);String id=flow.state(previous).id;
   WebView fresh=createTab(false,true);tabs.remove(fresh);tabs.set(at,fresh);
   flow.state(fresh).id=id;web=fresh;homeOverlay.remove(previous);
   flow.removed(previous);previews.remove(previous);FramePlayer.clear(previous);previous.destroy();syncTabBadge();
  }
  bars.loadedPage(null);homeOverlay.remove(web);root.requestFocus();web.onResume();web.setTag(u);bar.setText(u);bar.setSelection(0);attach();flow.state(web).restoring=false;flow.begin(web,u);web.loadUrl(u);
 }
 interface Pick{void run(int n);}
 void choose(String title,String[] values,Pick pick){
  ListUi.pick(this,title,"menu",values,-1,pick);
 }
 boolean longPress(WebView w){
  WebView.HitTestResult hit=w.getHitTestResult();
  if(hit==null)return false;
  int type=hit.getType();
  String extra=hit.getExtra();
  if(type==WebView.HitTestResult.SRC_ANCHOR_TYPE&&safe(extra)){
   showWebMenu(extra,null);return true;
  }
  if(type==WebView.HitTestResult.IMAGE_TYPE&&safe(extra)){
   showWebMenu(null,extra);return true;
  }
  if(type==WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE){
   Message msg=Message.obtain(new Handler(Looper.getMainLooper(),m->{
    Bundle data=m.getData();
    String link=data==null?null:data.getString("url");
    String img=data!=null&&safe(data.getString("src"))?data.getString("src"):extra;
    if(safe(link)||safe(img))showWebMenu(safe(link)?link:null,safe(img)?img:null);
    return true;
   }));
   w.requestFocusNodeHref(msg);
   return true;
  }
  return false;
 }
 void showWebMenu(String link,String image){
  if(isFinishing()||isDestroyed())return;
  ArrayList<String> labels=new ArrayList<>();
  ArrayList<Runnable> actions=new ArrayList<>();
  if(link!=null){
   labels.add("Open in new tab");actions.add(()->{
    flow.background(link);markLinkVisited(web,link);
   });
   labels.add("Copy link");actions.add(()->{
    getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Link",link));toast("Copied");
   });
   labels.add("Share link");actions.add(()->{
    try{startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,link),null));}
    catch(Exception e){toast("Share unavailable");}
   });
   labels.add("Download link");actions.add(()->offer(link,null,null,-1,null));
  }
  if(image!=null){
   labels.add("View image");actions.add(()->openInNewTab(image));
   labels.add("Save image");actions.add(()->offer(image,null,null,-1,null));
   labels.add("Copy image link");actions.add(()->{
    getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Image",image));toast("Copied");
   });
  }
  if(labels.isEmpty())return;
  String heading=displayLink(link!=null?link:image);
  choose(heading,labels.toArray(new String[0]),i->actions.get(i).run());
 }
 void tabList(){new TabPanel(this);}
 String temporaryClosed;
 void closeAllTabs(){
  String lastSafe=null;
  for(WebView t:tabs){
   String link=url(t);
   if(safe(link)&&!MediaLinks.transientUrl(link))lastSafe=link;
  }
  if(prefs.getBoolean("saveHistory",true)&&lastSafe!=null){
   temporaryClosed=null;
   prefs.edit().putString("closed",lastSafe).apply();
  }
  ArrayList<WebView> old=new ArrayList<>(tabs);
  tabs.clear();flow.waiting.clear();flow.speculative=null;flow.pages.clear();
  previews.clear();
  frame.removeAllViews();
  web=null;
  select(newTab());session.save();
  for(WebView t:old)try{FramePlayer.clear(t);t.destroy();}catch(Exception ignored){}
 }
 void closeTab(WebView target){
  int i=tabs.indexOf(target);if(i<0)return;
  String link=url(target);
  if(prefs.getBoolean("saveHistory",true)&&safe(link)){
   temporaryClosed=MediaLinks.transientUrl(link)?link:null;
   if(temporaryClosed==null)prefs.edit().putString("closed",link).apply();
   else prefs.edit().remove("closed").apply();
  }
  tabs.remove(i);flow.removed(target);syncTabBadge();
  if(target==web)select(tabs.isEmpty()?newTab():tabs.get(Math.max(0,i-1)));
  previews.remove(target);
  FramePlayer.clear(target);
  target.destroy();session.save();
 }
 public void onBackPressed(){
  if(full!=null){exitVideo();return;}
  if(keyboardVisible&&getCurrentFocus()!=null){getSystemService(InputMethodManager.class).hideSoftInputFromWindow(getCurrentFocus().getWindowToken(),0);keyboardChanged(false);return;}
  toolbar(true);
  if(top.getVisibility()==View.GONE&&web.getParent()==frame)top.setVisibility(View.VISIBLE);
  if(urlSuggestions!=null&&(urlSuggestions.overlayCard.getVisibility()==View.VISIBLE||(urlSuggestions.inlineCard!=null&&urlSuggestions.inlineCard.getVisibility()==View.VISIBLE))){
   urlSuggestions.hide();
   if(homeDockedSearch){root.requestFocus();undockHomeSearch();return;}
  }
  if(homeDockedSearch||bar.hasFocus()||(homeSearch!=null&&homeSearch.hasFocus()&&homeSearch.isAttachedToWindow()&&addressEditing)){
   root.requestFocus();
   if(homeDockedSearch)undockHomeSearch();
   return;
  }
  boolean onWeb=web.getParent()==frame;
  if(onWeb&&web.canGoBack()){web.goBack();return;}
  if(onWeb){
   homeOverlay.add(web);select(web);return;
  }
  flow.leave();
 }
 void finishBrowsing(){if(privateBehind)finishAffinity();else finish();}
 void confirmExit(){
  int active=0,queued=0;long speed=0;
  for(Task t:tasks)if(canPause(t)){
   if(t.running){active++;speed+=t.speed;}else queued++;
  }
  if(active+queued>0&&prefs.getBoolean("askDownloadExit",true)){
   new Prompt.Builder(this).centered().setAppLogo().setTitle("Exit Nodi Browser?")
    .setMessage(active+" active • "+queued+" queued • "+android.text.format.Formatter.formatFileSize(this,speed)+"/s\n\nKeep downloading in the background?")
    .setNegativeButton("Cancel",null)
    .setNeutralButton("Pause & exit",(d,i)->{pauseAll(false);finishBrowsing();})
    .setPositiveButton("Exit & continue downloads",(d,i)->{continueOnExit=true;finishBrowsing();}).show();
   return;
  }
  new Prompt.Builder(this).centered().setAppLogo().setTitle("Exit Nodi Browser?")
   .setMessage("Ready to end this browsing session?")
   .setNegativeButton("Cancel",null).setPositiveButton("Exit",(d,i)->finishBrowsing()).show();
 }
 void remember(String k,String u){
  if(k.equals("history")&&(!prefs.getBoolean("saveHistory",true)||MediaLinks.transientUrl(u)))return;
  ArrayList<String> a=new ArrayList<>(Arrays.asList(prefs.getString(k,"").split("\n")));
  a.remove("");a.remove(u);a.add(0,u);
  int cap=k.equals("marks")?5000:300;
  final ArrayList<String> evicted=new ArrayList<>();
  for(int i=cap;i<a.size();i++)evicted.add(a.get(i));
  final String joined=String.join("\n",a.subList(0,Math.min(a.size(),cap)));
  final long stamp=System.currentTimeMillis();
  SharedPreferences.Editor edit=prefs.edit();
  if(k.equals("history"))edit.putLong("visit:"+u,stamp);
  for(String old:evicted)LibraryInfo.forget(edit,k,old);
  if(k.equals("history")&&!evicted.isEmpty())VisitLog.forget(edit,new HashSet<>(evicted));
  edit.putString(k,joined).apply();
 }
 void links(String key){
  String data=prefs.getString(key,"");if(data.isEmpty()){toast("Nothing saved yet");return;}
  ArrayList<String> all=new ArrayList<>(Arrays.asList(data.split("\n")));
  all.remove("");
  if(key.equals("history")){
   Collections.sort(all,(x,y)->Long.compare(prefs.getLong("visit:"+y,0L),prefs.getLong("visit:"+x,0L)));
  }
  final LinkedHashSet<String> picked=new LinkedHashSet<>();
  final boolean[] selectMode={false};
  final Runnable[] refreshBar={()->{}};
  final java.util.function.Consumer<String>[] openRowMenu=new java.util.function.Consumer[]{null};
  ArrayAdapter<String> adapter=new ArrayAdapter<String>(this,android.R.layout.simple_list_item_1,new ArrayList<>(all)){
   public View getView(int position,View old,ViewGroup parent){
    String link=getItem(position);
    Uri u=Uri.parse(link);
    LinearLayout r=ListUi.row(Browser.this,null,blue,key.equals("marks")?"book":key.equals("later")?"play":"history",
      u.getHost()==null?link:u.getHost(),u.getPath()==null||u.getPath().isEmpty()?"/":u.getPath());
    TextView host=ListUi.title(r),path=(TextView)ListUi.text(r).getChildAt(1);
    boolean historyRow=key.equals("history");
    if(historyRow){
     r.setMinimumHeight(dp(42));r.setPadding(dp(10),dp(2),dp(5),dp(2));
     View badge=r.getChildAt(0);badge.getLayoutParams().width=badge.getLayoutParams().height=dp(22);
     badge.setPadding(dp(5),dp(5),dp(5),dp(5));
     path.setPadding(0,0,0,0);
    }
    boolean isPicked=picked.contains(link);
    if(selectMode[0]){
     View chk=selectionBadge(isPicked);
     LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(dp(18),dp(18));
     cp.rightMargin=dp(9);
     r.addView(chk,0,cp);
    }
    if(key.equals("marks")){
     String name=LibraryInfo.name(link),folder=LibraryInfo.folder(link);
     String address=host.getText()+path.getText().toString();
     if(!name.isEmpty())host.setText(name);
     String prettyFolder=folder.replace(" / "," › ");
     path.setText((prettyFolder.isEmpty()?"":"📁 "+prettyFolder+"  ·  ")+(name.isEmpty()?path.getText():address));
    }else if(key.equals("history")){
     String date=LibraryInfo.date(link);
     if(!date.isEmpty())path.setText(date+"  ·  "+path.getText());
    }
    for(TextView text:new TextView[]{host,path}){
     text.setMaxLines(historyRow&&!largeText()?1:2);text.setContentDescription(text.getText());text.setEllipsize(android.text.TextUtils.TruncateAt.END);
    }
    ImageButton more=new ImageButton(Browser.this);
    more.setTag("rowMore");
    more.setContentDescription("Options for "+link);
    more.setBackground(control(Color.TRANSPARENT,16));
    more.setImageDrawable(threeDotDrawable(historyRow?13:16,muted));
    more.setScaleType(ImageView.ScaleType.CENTER);
    more.setVisibility(selectMode[0]?View.INVISIBLE:View.VISIBLE);
    more.setOnClickListener(v->{if(openRowMenu[0]!=null)openRowMenu[0].accept(link);});
    r.addView(more,dp(34),dp(36));
    r.setFocusable(true);
    r.setSelected(isPicked);
    if(isPicked)r.setBackground(pillControl(0x206df2ce,0x3c6df2ce,13));
    r.setOnClickListener(v->{
     if(selectMode[0]){
      if(!picked.add(link))picked.remove(link);
      if(picked.isEmpty())selectMode[0]=false;
      notifyDataSetChanged();refreshBar[0].run();
     }else{
      ((ListView)parent).performItemClick(r,position,getItemId(position));
     }
    });
    // Standard Android UX: long-press on any row activates multi-select and checks that item!
    r.setOnLongClickListener(v->{
     v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
     selectMode[0]=true;
     if(!picked.add(link))picked.remove(link);
     if(picked.isEmpty())selectMode[0]=false;
     notifyDataSetChanged();refreshBar[0].run();
     return true;
    });
    return r;
   }
  };
  String[] selected={null};
  Runnable[] applyFilter={null};
  EditText q=input(largeText()?"Search":key.equals("marks")?"Search name, folder or URL":"Search URLs");
  applyFilter[0]=()->{
   adapter.setNotifyOnChange(false);adapter.clear();String needle=q.getText().toString().toLowerCase(Locale.ROOT);
   for(String link:all){
    if(selected[0]!=null){
     String f=LibraryInfo.folder(link);
     if(selected[0].isEmpty()){if(!f.isEmpty())continue;}
     else if(!f.equals(selected[0])&&!f.startsWith(selected[0]+" / "))continue;
    }
    String meta=key.equals("marks")?LibraryInfo.name(link)+" "+LibraryInfo.folder(link):key.equals("history")?LibraryInfo.date(link):"";
    if((meta+" "+Uri.decode(link)+" "+link).toLowerCase(Locale.ROOT).contains(needle))adapter.add(link);
   }
   adapter.notifyDataSetChanged();
   ArrayList<String> vis=new ArrayList<>();
   for(int j=0;j<adapter.getCount();j++)vis.add(adapter.getItem(j));
   picked.retainAll(vis);
   if(picked.isEmpty())selectMode[0]=false;
   refreshBar[0].run();
  };
  q.addTextChangedListener(new Watch(){public void afterTextChanged(android.text.Editable e){applyFilter[0].run();}});
  ListView list=new ListView(this);list.setItemsCanFocus(true);list.setAdapter(adapter);list.setBackground(bg(panel,18));list.setDivider(new InsetDrawable(new ColorDrawable(divider()),dp(56),0,dp(14),0));list.setDividerHeight(1);
  LinearLayout l=box(false);l.setPadding(dp(12),dp(10),dp(12),dp(10));
  LinearLayout head=box(true);
  cell(head,label(key.equals("marks")?"Bookmarks":key.equals("later")?"Watch later":"History",19,ink));
  l.addView(head);
  q.setCompoundDrawables(icon("search",16,muted),null,null,null);q.setCompoundDrawablePadding(dp(8));line(l,q);

  // Unified compact contextual toolbar for Bookmarks, History & Watch later (wrap_content slim pills)
  LinearLayout hBar=box(true);hBar.setGravity(Gravity.CENTER_VERTICAL);hBar.setPadding(dp(4),dp(2),dp(2),dp(5));
  TextView selCount=label("",12,ink);
  selCount.setTypeface(Typeface.create("sans-serif-medium",0));
  selCount.setPadding(dp(4),0,dp(6),0);

  Button foldersBtn=key.equals("marks")?compactPillBtn("folder",blue,0x1e6df2ce,0x386df2ce,"All folders",()->{}):null;
  if(foldersBtn!=null){
   foldersBtn.setOnClickListener(v->{
    String active=web==null||homeOverlay.contains(web)?"":url(web);
    new BookmarkTree(this,all,active,selected[0],path->{
     selected[0]=path;
     String shortName=selected[0]==null?"All folders":selected[0].isEmpty()?"Unfiled":
      (selected[0].contains(" / ")?selected[0].substring(selected[0].lastIndexOf(" / ")+3):selected[0]);
     foldersBtn.setText(shortName);
     applyFilter[0].run();
    }).show();
   });
  }

  TextView empty=label("No matching links",14,muted);l.addView(empty);list.setEmptyView(empty);l.addView(list);
  Dialog d=key.equals("history")?present(new HistoryDialog(),l,false):librarySheet(l);
  head.addView(glyph("close","Close",d::dismiss));
  d.setOnDismissListener(x->{unregisterDialog(d);});

  Button byTime=key.equals("history")?compactPillBtn("history",0xffffdfa8,0x20ffcf94,0x3affcf94,"By time",()->{
   String[] opts={"Last 7 days","Last 15 days","Last 30 days","All history"};
   long[] days={7L,15L,30L,0L};
   choose("Delete history by time",opts,i->{
    long cutoff=days[i]==0L?0L:System.currentTimeMillis()-(days[i]*86400000L);
    ArrayList<String> keep=new ArrayList<>(),drop=new ArrayList<>();
    for(String u:all){
     long t=prefs.getLong("visit:"+u,0L);
     if(days[i]==0L||t>=cutoff||t==0L)drop.add(u);
     else keep.add(u);
    }
    all.clear();all.addAll(keep);picked.clear();selectMode[0]=false;
    { // apply() updates the in-memory list before another edit and queues disk I/O.
     SharedPreferences.Editor ed=prefs.edit();
     for(String u:drop)LibraryInfo.forget(ed,"history",u);VisitLog.forget(ed,new HashSet<>(drop));
     if(keep.isEmpty())ed.remove("history");else ed.putString("history",String.join("\n",keep));
     ed.apply();
    }
    applyFilter[0].run();
    toast(drop.isEmpty()?"No history in selected range":("Deleted "+drop.size()+" item"+(drop.size()==1?"":"s")));
    if(all.isEmpty())d.dismiss();
   });
  }):null;

  Button selAll=compactPillBtn("tick",blue,0x1e6df2ce,0x386df2ce,"Select all",()->{
   int visCount=adapter.getCount();
   if(visCount==0)return;
   if(selectMode[0]&&picked.size()==visCount){
    picked.clear();selectMode[0]=false;
   }else{
    selectMode[0]=true;
    for(int j=0;j<visCount;j++)picked.add(adapter.getItem(j));
   }
   adapter.notifyDataSetChanged();refreshBar[0].run();
  });
  selAll.setTag("librarySelectAll");

  Button delSel=compactPillBtn("trash",0xffff8b82,0x24ff7b72,0x44ff7b72,"Delete",()->{
   if(picked.isEmpty())return;
   final ArrayList<String> toRemove=new ArrayList<>(picked);
   final int n=toRemove.size();
   Runnable doDelete=()->{
    HashSet<String> dropSet=new HashSet<>(toRemove);
    all.removeIf(dropSet::contains);
    picked.clear();selectMode[0]=false;
    { // apply() updates the in-memory list before another edit and queues disk I/O.
     SharedPreferences.Editor ed=prefs.edit();
     for(String u:toRemove)LibraryInfo.forget(ed,key,u);if(key.equals("history"))VisitLog.forget(ed,new HashSet<>(toRemove));
     if(all.isEmpty())ed.remove(key);else ed.putString(key,String.join("\n",all));
     ed.apply();
    }
    applyFilter[0].run();
    if(urlSuggestions!=null)urlSuggestions.hide();
    toast("Deleted "+n+" item"+(n==1?"":"s"));
    if(all.isEmpty())d.dismiss();
   };
   if(n>1){
    new Prompt.Builder(this).setTitle("Delete "+n+" selected items?")
     .setMessage("This permanently removes the selected items from "+(key.equals("marks")?"Bookmarks":key.equals("later")?"Watch later":"History")+".")
     .setNegativeButton("Cancel",null).setPositiveButton("Delete",(dlg,w)->doDelete.run()).show();
   }else{
    doDelete.run();
   }
  });
  delSel.setTag("libraryDeleteSelected");

  ImageButton cancelSel=glyph("close","Cancel selection",()->{
   picked.clear();selectMode[0]=false;adapter.notifyDataSetChanged();refreshBar[0].run();
  });
  cancelSel.setMinimumWidth(dp(30));cancelSel.setMinimumHeight(dp(30));
  cancelSel.setPadding(dp(6),dp(6),dp(6),dp(6));

  if(foldersBtn!=null)hBar.addView(foldersBtn,wrapPillParams(4));
  if(byTime!=null)hBar.addView(byTime,wrapPillParams(4));
  hBar.addView(selCount,new LinearLayout.LayoutParams(0,-2,1));
  hBar.addView(selAll,wrapPillParams(4));
  hBar.addView(delSel,wrapPillParams(2));
  hBar.addView(cancelSel,dp(30),dp(30));

  refreshBar[0]=()->{
   int n=picked.size(),vis=adapter.getCount();
   boolean sel=selectMode[0];
   if(foldersBtn!=null)foldersBtn.setVisibility(sel?View.GONE:View.VISIBLE);
   if(byTime!=null)byTime.setVisibility(sel?View.GONE:View.VISIBLE);
   selCount.setText(sel?(n+" selected"):(vis+" "+(vis==1?"item":"items")));
   selCount.setTextColor(sel?blue:muted);
   selAll.setVisibility(vis==0?View.GONE:View.VISIBLE);
   selAll.setText(sel&&n==vis&&vis>0?"None":"All");
   delSel.setVisibility(sel?View.VISIBLE:View.GONE);
   delSel.setText(n>0?("Delete ("+n+")"):"Delete");
   cancelSel.setVisibility(sel?View.VISIBLE:View.GONE);
  };
  refreshBar[0].run();
  l.addView(hBar,2);

  d.getWindow().setBackgroundDrawable(bg(base,22));
  list.setOnItemClickListener((v,x,i,id)->{
   String link=adapter.getItem(i);
   if(selectMode[0]){
    if(!picked.add(link))picked.remove(link);
    if(picked.isEmpty())selectMode[0]=false;
    adapter.notifyDataSetChanged();refreshBar[0].run();
   }else{
    d.dismiss();go(link);
   }
  });
  openRowMenu[0]=link->choose("Saved link",key.equals("marks")?new String[]{"Open in new tab","Copy","Remove","Edit bookmark"}:new String[]{"Open in new tab","Copy","Remove"},n->{
    if(n==0){d.dismiss();openInNewTab(link);}
    if(n==1)getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("URL",link));
    if(n==3){
     EditText field=input("https://…");field.setInputType(17);field.setText(link);field.setSelectAllOnFocus(true);
     LinearLayout fields=box(false);fields.setPadding(dp(14),0,dp(14),0);
     EditText title=input("Bookmark name"),folder=input("Folder name");
     title.setText(LibraryInfo.name(link));folder.setText(LibraryInfo.folder(link));
     title.setTag("title");folder.setTag("folder");line(fields,field);line(fields,title);line(fields,folder);
     Prompt editor=new Prompt.Builder(this).setTitle("Edit bookmark").setView(fields)
      .setNegativeButton("Cancel",null).setPositiveButton("Save",null).show();
     editor.getButton(-1).setOnClickListener(button->{
      String next=field.getText().toString().trim();
      try{
       java.net.URI uri=new java.net.URI(next);
       if(!safe(next)||uri.getHost()==null||uri.getUserInfo()!=null)throw new IllegalArgumentException();
      }catch(Exception invalid){field.setError("Enter a valid HTTP or HTTPS address");return;}
      if(!next.equals(link)&&all.contains(next)){field.setError("Already bookmarked");return;}
      all.set(all.indexOf(link),next);
      SharedPreferences.Editor changes=prefs.edit();
      LibraryInfo.forget(changes,key,link);
      LibraryInfo.store(changes,next,title.getText().toString(),folder.getText().toString());
      changes.putString(key,String.join("\n",all)).apply();
      q.setText("");editor.dismiss();
     });
    }
    if(n==2)new Prompt.Builder(this).setTitle("Remove saved link?").setMessage(displayLink(link))
     .setNegativeButton("Cancel",null).setPositiveButton("Remove",(dialog,which)->{all.remove(link);adapter.remove(link);SharedPreferences.Editor erase=prefs.edit();LibraryInfo.forget(erase,key,link);if(key.equals("history"))VisitLog.forget(erase,Collections.singleton(link));if(all.isEmpty())erase.remove(key);else erase.putString(key,String.join("\n",all));erase.apply();refreshBar[0].run();}).show();
   });
  list.setOnItemLongClickListener((v,x,i,id)->{
   String link=adapter.getItem(i);
   if(x!=null){
    x.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
    selectMode[0]=true;
    if(!picked.add(link))picked.remove(link);
    if(picked.isEmpty())selectMode[0]=false;
    adapter.notifyDataSetChanged();refreshBar[0].run();
    return true;
   }
   openRowMenu[0].accept(link);
   return true;
  });
 }
 abstract class Watch implements android.text.TextWatcher{
  public void beforeTextChanged(CharSequence s,int a,int b,int c){}
  public void onTextChanged(CharSequence s,int a,int b,int c){}
 }
 final class HistoryDialog extends Dialog{
  boolean closing;
  HistoryDialog(){super(Browser.this);}
  @Override public boolean dispatchTouchEvent(MotionEvent e){return closing||super.dispatchTouchEvent(e);}
  @Override public void show(){
   super.show();
   if(!motion())return;
   View decor=getWindow().getDecorView();
   decor.setTranslationY(dp(34));decor.setAlpha(0f);
   decor.animate().translationY(0).alpha(1).setDuration(255).setInterpolator(SMOOTH_OUT).start();
  }
  @Override public void dismiss(){
   View decor=getWindow().getDecorView();
   if(!appVisible||isFinishing()||isDestroyed()||!motion()||!decor.isAttachedToWindow()){
    decor.animate().cancel();super.dismiss();return;
   }
   if(closing)return;
   closing=true;
   decor.animate().cancel();
   decor.animate().translationY(dp(28)).alpha(0).setDuration(175)
    .setInterpolator(new android.view.animation.AccelerateInterpolator())
    .withEndAction(()->super.dismiss()).start();
  }
 }
 Dialog librarySheet(View v){
  return present(new Dialog(this),v,false,true);
 }
 Dialog sheet(View v){
  return present(new Dialog(this),v,false);
 }
 Dialog present(Dialog d,View v,boolean centered){return present(d,v,centered,false);}
 Dialog present(Dialog d,View v,boolean centered,boolean page){
  registerDialog(d);
  d.requestWindowFeature(Window.FEATURE_NO_TITLE);d.setContentView(v);
  Window win=d.getWindow();
  Appearance.bars(win,light);win.setBackgroundDrawable(bg(centered?panel:base,centered?26:22));
  win.setWindowAnimations(d instanceof HistoryDialog?0:page?panelAnimStyle():!motion()?0:centered?android.R.style.Animation_Dialog:getResources().getIdentifier("Slide","style",getPackageName()));
  win.setGravity(centered?Gravity.CENTER:Gravity.BOTTOM);
  win.setDimAmount(centered?.58f:.48f);
  win.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
  d.show();win.setLayout(Math.min(dp(centered?360:440),getResources().getDisplayMetrics().widthPixels-dp(centered?40:16)),-2);
  if(!centered){WindowManager.LayoutParams p=win.getAttributes();p.y=dp(8);win.setAttributes(p);}
  return d;
 }
 void menu(){
  LinearLayout l=box(false);l.setPadding(dp(14),dp(10),dp(14),dp(14));
  ScrollView scroll=new ScrollView(this);scroll.addView(l);Dialog d=sheet(scroll);
  LinearLayout header=box(true);cell(header,label("Menu",21,ink));header.addView(glyph("close","Close",d::dismiss));l.addView(header);
  boolean isDesktop=web!=null&&web.getSettings().getUseWideViewPort();
  View desktopItem=menuItem(d,"desktop","Desktop site",isDesktop?blue:SettingsPanel.SKY,()->{
   desktop();
   toast(web.getSettings().getUseWideViewPort()?"Desktop site enabled":"Mobile site restored");
  });
  if(isDesktop){
   desktopItem.setBackground(control(0xff2c403a,14));
   desktopItem.setSelected(true);
  }
  shortcuts(l,"QUICK TOOLS",blue,
   desktopItem,
   menuItem(d,"shield","Ad Shield",SettingsPanel.LAVENDER,this::blocking),
   menuItem(d,"private","Private",SettingsPanel.SKY,this::privateWindow),
   menuItem(d,"tools","Tools",SettingsPanel.AMBER,this::tools));
  shortcuts(l,"CURRENT PAGE",SettingsPanel.LAVENDER,
   menuItem(d,"add","Add bookmark",blue,()->withPage(()->{remember("marks",url(web));toast("Saved");})),
   menuItem(d,"search","Find in page",SettingsPanel.AMBER,()->withPage(this::findText)),
   menuItem(d,"share","Share",SettingsPanel.SKY,()->withPage(()->startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,url(web)),null)))),
   menuItem(d,"translate","Translate",SettingsPanel.LAVENDER,()->withPage(extras::translate)));
  shortcuts(l,"LIBRARY & APP",SettingsPanel.SKY,
   menuItem(d,"download","Downloads",blue,this::downloads),
   menuItem(d,"book","Bookmarks",SettingsPanel.LAVENDER,()->{if(prefs.getBoolean("flowBooks",true))new FolderPanel(this);else links("marks");}),
   menuItem(d,"history","History",SettingsPanel.AMBER,()->{if(prefs.getBoolean("flowHistory",true))new VisitLog(this);else links("history");}),
   menuItem(d,"settings","Settings",SettingsPanel.SKY,this::settings));
 }
 View menuItem(Dialog d,String key,String title,int color,Runnable run){
  return shortcut(key,title,color,()->{d.dismiss();run.run();});
 }
 void findText(){
  EditText term=input("Find in page");
  new Prompt.Builder(this).setTitle("Find in page").setView(term).setPositiveButton("Find",(d,i)->{
   WebView owner=web;owner.setFindListener((index,total,done)->{if(done&&total==0)toast("No matches");});
   web.findAllAsync(term.getText().toString());
   LinearLayout row=box(true);row.setPadding(dp(10),dp(10),dp(10),dp(10));Dialog panel=sheet(row);
   if(largeText()){
    cell(row,glyph("back","Previous",()->web.findNext(false)));
    cell(row,glyph("go","Next",()->web.findNext(true)));
   }else{cell(row,btn("Previous",()->web.findNext(false)));cell(row,btn("Next",()->web.findNext(true)));}
   cell(row,btn("Done",panel::dismiss));
   panel.setOnDismissListener(x->{owner.setFindListener(null);owner.clearMatches();});
  }).setNegativeButton("Cancel",null).show();
 }
 void withPage(Runnable action){
  if(safe(url(web)))action.run();else toast("Open a page first");
 }
 void tools(){new ToolsPanel(this);}
 void saveForm(){
    android.view.autofill.AutofillManager manager=getSystemService(android.view.autofill.AutofillManager.class);
    if(!prefs.getBoolean("fill",true)||manager==null||!manager.isEnabled()){toast("Enable an Android autofill service first");return;}
    if(!MediaLinks.secure(web.getUrl())){toast("Open a secure HTTPS form first");return;}
    new Prompt.Builder(this).setTitle("Save form?").setMessage("Ask Android to save this form for "+Uri.parse(web.getUrl()).getHost()+"? Your provider decides whether to show a save prompt.")
     .setNegativeButton("Cancel",null).setPositiveButton("Ask Android",(dialog,n)->manager.commit()).show();
 }
 void desktop(){
    WebSettings settings=web.getSettings();boolean desktop=!settings.getUseWideViewPort();
    settings.setUseWideViewPort(desktop);settings.setLoadWithOverviewMode(desktop);
    settings.setUserAgentString(desktop?"Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36":null);
    web.setInitialScale(desktop?38:0);
    String cur=url(web);
    if(desktop&&cur.startsWith("https://m.")){web.loadUrl("https://"+cur.substring(10));return;}
    if(desktop&&cur.startsWith("http://m.")){web.loadUrl("http://"+cur.substring(9));return;}
    web.reload();
 }
 void saveOffline(){
    if(!safe(url(web))){toast("Open a page first");return;}
    web.saveWebArchive(new java.io.File(getFilesDir(),"page-"+System.currentTimeMillis()+".mht").getPath(),false,path->{
     if(path==null){toast("Save failed");return;}
     Task t=new Task(this,"",new java.io.File(path).getName(),"multipart/related",url(web));
     if(!new java.io.File(path).renameTo(t.part)){toast("Save failed");return;}
     t.done=t.total=t.part.length();t.status="Saving";t.running=true;tasks.add(0,t);
     new Thread(()->{
      try{Transfers.publish(this,t);t.part.delete();t.status="Completed";}catch(Exception e){t.status="Failed to save";t.part.delete();}
      runOnUiThread(()->{t.running=false;if(!t.uri.isEmpty())t.save();else tasks.remove(t);toast(t.status);});
     }).start();
    });
 }
 void openCopied(){
    ClipData clip=getSystemService(ClipboardManager.class).getPrimaryClip();
    if(clip==null||clip.getItemCount()==0||clip.getItemAt(0).getText()==null){toast("No copied URL");return;}
    String u=clip.getItemAt(0).getText().toString().trim();
    if(!safe(u)){toast("Copy an HTTPS link first");return;}
    new Prompt.Builder(this).setTitle("Open copied link?").setMessage(u).setPositiveButton("Open",(d,k)->go(u)).setNegativeButton("Cancel",null).show();
 }
 void reopen(){
  String u=temporaryClosed!=null?temporaryClosed:prefs.getString("closed","");
  if(!safe(u)){toast("No closed tab");return;}
  WebView next=newTab();
  if(next==null)return;
  temporaryClosed=null;prefs.edit().remove("closed").apply();select(next);go(u);
 }
 void copyPage(){
  getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Page URL",url(web)));toast("Copied");
 }
 void videoControl(int action,double rate){
  web.evaluateJavascript("typeof window.__nodiControl==='function' && window.__nodiControl("+action+","+rate+")",
   result->{if(!"true".equals(result))toast("Play a video first");});
 }
 void clear(){
  boolean[] enabled={false,true,true};
  LinearLayout root=box(false);root.setPadding(dp(14),dp(10),dp(14),dp(14));
  LinearLayout head=box(true);
  cell(head,label("Clear browsing data",19,ink));
  root.addView(head);
  LinearLayout group=box(false);group.setBackground(bg(panel,18));root.addView(group);
  String[] titles={"Cookies & site storage","Browsing history","Cached images & files"};
  String[] hints={"Signs you out of websites & clears local storage","Clears visited URLs (bookmarks & pinned shortcuts stay)","Frees temporary page files"};
  String[] icons={"lock","history","file"};
  for(int n=0;n<titles.length;n++){
   final int i=n;
   LinearLayout row=ListUi.row(this,group,blue,icons[i],titles[i],hints[i]);
   SettingsPanel.attachKnob(this,row,"clearOpt"+i,titles[i],hints[i],enabled[i],on->enabled[i]=on);
  }
  LinearLayout buttons=box(true);buttons.setPadding(0,dp(8),0,0);root.addView(buttons);
  ScrollView scroll=new ScrollView(this);scroll.addView(root);Dialog dialog=sheet(scroll);
  head.addView(glyph("close","Close",dialog::dismiss));
  dialog.getWindow().setBackgroundDrawable(bg(base,22));
  cell(buttons,iconBtn("close",15,ink,"Cancel",dialog::dismiss));
  Button clearBtn=iconBtn("trash",15,base,"Clear",()->{
   if(!enabled[0]&&!enabled[1]&&!enabled[2]){toast("Select data to clear");return;}
   if(enabled[0]){
    CookieManager cm=CookieManager.getInstance();
    cm.removeAllCookies(v->cm.flush());
    try{WebStorage.getInstance().deleteAllData();}catch(Exception ignored){}
   }
   if(enabled[1]){
    temporaryClosed=null;
    LibraryInfo.clearHistory();
    prefs.edit().remove(RecentSites.HIDDEN_KEY).apply();
    for(WebView w:tabs)w.clearHistory();
    if(urlSuggestions!=null)urlSuggestions.hide();
   }
   if(enabled[2]){
    for(WebView w:tabs)w.clearCache(true);
   }
   dialog.dismiss();toast("Browsing data cleared");
  });
  clearBtn.setBackground(control(0xffffbca9,12));
  clearBtn.setTextColor(base);
  cell(buttons,clearBtn);
 }
 void settings(){new SettingsPanel(this,library!=null&&library.isShowing());}
 String size(long n){return n<0?"Unknown size":android.text.format.Formatter.formatFileSize(this,n);}
 void offer(String u,String cd,String mime,long len,String title){
  boolean detected=Playlist.matches(u)||mime!=null&&Filespec.mediaType(mime).endsWith("mpegurl");
  offer(u,cd,mime,len,title,detected);
 }
 static final java.util.concurrent.ExecutorService dataSaveWorker=java.util.concurrent.Executors.newSingleThreadExecutor();
 void saveDataUrl(String dataUrl,String cd){
  if(dataUrl==null||dataUrl.length()>36000000){toast("File too large for inline download");return;}
  int comma=dataUrl.indexOf(',');
  if(comma<5){toast("Invalid file data");return;}
  String meta=dataUrl.substring(5,comma);
  boolean b64=meta.endsWith(";base64");
  String rawMime=Filespec.mediaType(meta);
  final String mime=rawMime.isEmpty()?"application/octet-stream":rawMime;
  String name=Filespec.name("https://local/download",cd,mime,"download");
  String payload=dataUrl.substring(comma+1);
  new Prompt.Builder(this).setTitle("Save file?")
   .setMessage("Save "+name+" to Downloads?")
   .setNegativeButton("Cancel",null)
   .setPositiveButton("Download",(dlg,w)->{
    Task t=new Task(this,"",name,mime,url(web));
    t.status="Saving";t.running=true;tasks.add(0,t);
    dataSaveWorker.execute(()->{
     try{
      byte[] bytes=b64?android.util.Base64.decode(payload,android.util.Base64.DEFAULT):Uri.decode(payload).getBytes("UTF-8");
      if(bytes.length>26214400)throw new IOException("Too large");
      try(java.io.FileOutputStream out=new java.io.FileOutputStream(t.part)){out.write(bytes);}
      t.done=t.total=bytes.length;
      Transfers.publish(this,t);t.part.delete();t.status="Completed";
     }catch(Exception e){t.status="Failed to save";t.part.delete();}
     runOnUiThread(()->{t.running=false;if(!t.uri.isEmpty())t.save();else tasks.remove(t);if(!isDestroyed())toast(t.status);});
    });
   }).show();
 }
 void offer(String u,String cd,String mime,long len,String title,boolean hls){offer(u,cd,mime,len,title,hls,"");}
 void offer(String u,String cd,String mime,long len,String title,boolean hls,String audio){
  if(!safe(u)){toast("Open a direct web link first");return;}
  if(u.startsWith("http://")){toast("Use a secure HTTPS download link");return;}
  if(hls&&!"application/zip".equals(mime)&&!"video/mp2t".equals(mime)){
   int selected=option("hls_choice",0,3);
   if(selected!=0){offer(u,cd,selected==1?"application/zip":"video/mp2t",-1,title,true);return;}
   new HlsPicker(this,-1,i->offer(u,cd,i==1?"application/zip":"video/mp2t",-1,title,true));return;
  }
  boolean archive=StreamArchive.dash(u)||hls&&"application/zip".equals(mime);
  String format=archive?"application/zip":mime;
  String name=audio.isEmpty()?Filespec.submitted(Filespec.name(u,cd,format,title),"",archive,hls):Filespec.replace(Filespec.clean(title==null||title.isEmpty()?"Video":title),"mp4");
  String guessed=URLConnectionType(name);
  String mimeType=Filespec.mediaType(format);
  String type=mimeType.isEmpty()||mimeType.equals("application/octet-stream")||mimeType.equals("video/unknown")?guessed:mimeType;
  LinearLayout l=box(false);l.setPadding(dp(12),dp(14),dp(12),dp(16));
  LinearLayout heading=box(true);line(l,heading);
  TextView caption=label(archive?"Save archive":hls?"Save stream":"Save to device",18,ink);
  caption.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));cell(heading,caption);
  TextView formatTag=label(archive?"ZIP":hls?"TS":Filespec.extension(name).toUpperCase(Locale.ROOT),12,blue);
  if(formatTag.length()==0)formatTag.setVisibility(View.GONE);
  formatTag.setMaxWidth(dp(72));formatTag.setSingleLine();formatTag.setBackground(bg(0xff354641,10));heading.addView(formatTag);
  LinearLayout info=box(false);info.setBackground(bg(panel,18));line(l,info);
  String amount=archive||hls||!audio.isEmpty()?"Size updates during download":size(len);
  LinearLayout source=ListUi.row(this,info,blue,"link",Uri.parse(u).getHost(),amount);
  source.setFocusable(false);
  TextView nameLabel=label("FILE NAME",12,SettingsPanel.LAVENDER);nameLabel.setLetterSpacing(.08f);line(info,nameLabel);
  EditText edit=input("File name");edit.setImeOptions(EditorInfo.IME_ACTION_DONE);edit.setText(name);edit.setSelection(0);line(info,edit);
  TextView preview=label("",12,blue);line(info,preview);
  edit.addTextChangedListener(new Watch(){public void afterTextChanged(android.text.Editable s){
   String proposed=Filespec.submitted(s.toString(),name,archive,hls);
   String suffix=Filespec.extension(proposed).toUpperCase(Locale.ROOT);
   formatTag.setText(suffix);formatTag.setVisibility(suffix.isEmpty()?View.GONE:View.VISIBLE);
   preview.setText(proposed.equals(s.toString())?"":"Save as  "+proposed);
   preview.setVisibility(proposed.equals(s.toString())?View.GONE:View.VISIBLE);
  }});preview.setVisibility(View.GONE);
  String folder="Download/"+prefs.getString("folder","Nodi")+(type.startsWith("video/")?"/video":"");
  ListUi.row(this,info,SettingsPanel.SKY,"folder","Save location",folder).setFocusable(false);
  ScrollView form=new ScrollView(this);form.addView(l);
  Dialog d=sheet(form);
  Button save=iconBtn("download",15,base,"Download",()->{
   if(edit.getText().toString().trim().isEmpty()){edit.setError("Enter a file name");return;}
   String clean=Filespec.submitted(edit.getText().toString(),name,archive,hls);
   d.dismiss();
   if(!audio.isEmpty())clean=Filespec.replace(clean,"mp4");
   Task task=new Task(this,u,clean,type,url(web));task.audio=audio;task.hls=hls;task.agent=web.getSettings().getUserAgentString();task.total=len;task.edited=!clean.equals(name);
   enqueue(task);
  });edit.setOnEditorActionListener((v,a,e)->{if(a!=EditorInfo.IME_ACTION_DONE)return false;save.performClick();return true;});save.setMinHeight(dp(42));save.setTextColor(base);save.setBackground(control(blue,12));LinearLayout buttons=box(!largeText());
  Button cancel=iconBtn("close",15,ink,"Cancel",d::dismiss);cancel.setMinHeight(dp(42));
  if(largeText()){line(buttons,cancel);line(buttons,save);}
  else{cell(buttons,cancel);cell(buttons,save);}
  line(l,buttons);
 }
 void enqueue(Task task){
  for(Task old:tasks)if(old.name.equalsIgnoreCase(task.name)){
   if(needsLink(old)&&old.part.length()>0&&!old.running&&!task.url.equals(old.url)){
    new Prompt.Builder(this).setTitle("Keep partial download?")
     .setMessage("Start a separate download from the new link? The existing "+size(old.part.length())+" will stay untouched.")
     .setNegativeButton("Cancel",null).setPositiveButton("Start new copy",(dialog,n)->{
      task.name=Filespec.clean("new-"+task.name);task.edited=true;enqueue(task);
     }).show();return;
   }
   if(needsLink(old)&&old.done==0&&old.part.length()==0&&!old.running&&!task.url.equals(old.url)){
    new Prompt.Builder(this).setTitle("Use new link?").setMessage("Replace the failed 0-byte entry for "+old.name+" and start a new download?")
     .setNegativeButton("Cancel",null).setPositiveButton("Use new link",(dialog,n)->{
      if(old.running||old.part.length()!=0||!needsLink(old))return;
      old.remove=true;tasks.remove(old);prefs.edit().remove("job"+old.id).apply();old.part.delete();PairedVideo.cleanup(old.part);submit(task);
     }).show();return;
   }
   String[] choices=old.uri.isEmpty()?new String[]{"Rename","Skip","Show task"}:new String[]{"Rename","Skip","Overwrite after download"};
   choose("File already listed",choices,i->{
    if(i==0){
     EditText input=input("New name");input.setText("copy-"+task.name);
     new Prompt.Builder(this).setTitle("Rename").setView(input).setPositiveButton("Save",(d,k)->{
      task.name=Filespec.clean(input.getText().toString());task.edited=true;enqueue(task);
     }).setNegativeButton("Cancel",null).show();
    }else if(i==2){
     if(old.uri.isEmpty())actions(old);
     else {task.replaceId=old.id;task.edited=true;submit(task);}
    }
   });return;
  }
  submit(task);
 }
 void submit(Task task){
   tasks.add(0,task);
   if(Build.VERSION.SDK_INT>=33&&(prefs.getBoolean("notify",true)||prefs.getBoolean("downloadControls",true))&&!prefs.getBoolean("notificationAsked",false)&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0)
    {prefs.edit().putBoolean("notificationAsked",true).apply();requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},3);}
   start(this,task);if(libraryRefresh!=null)libraryRefresh.run();toast("Download started: "+task.name);
 }
 String URLConnectionType(String name){
  String m=java.net.URLConnection.guessContentTypeFromName(name);return m==null?"application/octet-stream":m;
 }
 void downloads(){
  if(library!=null&&library.isShowing())return;
  LinearLayout l=box(false),head=box(true);l.setPadding(dp(12),dp(8),dp(12),dp(12));
  boolean compact=getResources().getConfiguration().screenHeightDp<500||largeText();
  LinearLayout body=box(false);
  TextView heading=label("Downloads",17,ink);heading.setSingleLine();heading.setEllipsize(android.text.TextUtils.TruncateAt.END);heading.setPadding(dp(2),0,dp(4),0);
  if(largeText()&&getResources().getConfiguration().screenWidthDp<450){
   body.addView(heading);head.setGravity(Gravity.END);
  }else cell(head,heading);
  ImageButton btnAdd=glyph("plus","Download from URL",this::manualDownload);
  ImageButton btnSet=glyph("settings","Settings",()->{
   if(library!=null&&library.isShowing())library.dismiss();
   new SettingsPanel(this,true);
  });
  ImageButton btnMore=glyph("menu","Download actions",()->choose("Downloads",new String[]{"Pause all","Resume paused","Watch later","Clear completed records"},action->{
   if(action==0||action==1){
    if(action==0)pauseAll(false);else resumePaused(this,false);
    if(libraryRefresh!=null)libraryRefresh.run();
   }
   if(action==2){if(library!=null&&library.isShowing())library.dismiss();links("later");}
   if(action==3)new Prompt.Builder(this).setTitle("Clear downloads?").setMessage("Remove completed records? Saved files will stay in Downloads.")
    .setPositiveButton("Clear",(dlg,index)->{
     for(Task t:new ArrayList<>(tasks))if(!t.running&&!t.deleting&&!t.uri.isEmpty()){
      tasks.remove(t);prefs.edit().remove("job"+t.id).apply();
     }
     if(libraryRefresh!=null)libraryRefresh.run();
    }).setNegativeButton("Cancel",null).show();
  }));
  ImageButton closeDl=glyph("close","Close",()->{if(library!=null)library.dismiss();});
  for(ImageButton hb:new ImageButton[]{btnAdd,btnSet,btnMore,closeDl}){
   hb.setMinimumWidth(dp(44));
   hb.setPadding(dp(7),dp(9),dp(7),dp(9));
   head.addView(hb);
  }
  body.addView(head);
  EditText filter=input("Search files");line(body,filter);
  LinearLayout filters=box(true);filters.setBaselineAligned(false);line(body,filters);
  String[] groups={"All","Active","Saved","Videos","Audio","Images","Archives","Documents"};
  int[] mode={0};
  Button category=iconBtn("folder",14,blue,"All ▾",()->{});category.setMinHeight(dp(38));cell(filters,category);
  if(largeText())category.getLayoutParams().height=-1;
  Button openFolderBtn=iconBtn("download",14,ink,"Open folder",()->{
   try{startActivity(new Intent(android.app.DownloadManager.ACTION_VIEW_DOWNLOADS));}
   catch(Exception ignored){toast("Open Downloads in Files");}
  });
  openFolderBtn.setMinHeight(dp(38));
  cell(filters,openFolderBtn);
  LinearLayout items=box(false);items.setBackground(bg(panel,18));ScrollView sc=new ScrollView(this);
  if(compact){sc.addView(body);body.addView(items);}else{l.addView(body);sc.addView(items);}
  LinearLayout selectionBar=box(false);
  DownloadSelection selection=new DownloadSelection(this,selectionBar);
  if(!compact)l.addView(selectionBar);
  l.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
  if(compact)l.addView(selectionBar);
  l.setFocusableInTouchMode(true);l.requestFocus();
  Dialog d=librarySheet(l);d.getWindow().setBackgroundDrawable(bg(base,22));library=d;
  if(compact)d.getWindow().setLayout(-1,-1);
  else d.getWindow().setLayout(Math.min(dp(460),getResources().getDisplayMetrics().widthPixels-dp(16)),(int)(getResources().getDisplayMetrics().heightPixels*.82f));
  Runnable update=new Runnable(){
   String previous="";
   final Map<Task,Runnable> progressUpdates=new HashMap<>();
   public void run(){
   clock.removeCallbacks(this);
   if(!d.isShowing()||isFinishing())return;
   if(!appVisible)return;
   boolean anyActive=false;
   String q=filter.getText().toString().toLowerCase(Locale.ROOT);
   StringBuilder state=new StringBuilder(q).append('/').append(mode[0]).append('/').append(selection.revision);
   for(Task t:tasks){
    anyActive|=t.live();
    state.append(t.id).append(t.uri).append(t.type).append(t.deleting).append(t.status).append(t.name).append(t.total>0).append(t.running).append(t.cancel);
   }
   String key=state.toString();
   if(previous.equals(key)){
    if(anyActive){
     for(Runnable refresh:progressUpdates.values())refresh.run();
     clock.postDelayed(this,750);
    }
    return;
   }
   progressUpdates.clear();
   previous=key;items.removeAllViews();selection.visible.clear();
   ArrayList<Task> matches=new ArrayList<>();
   for(Task t:tasks){
    if(mode[0]==1&&!t.uri.isEmpty()||mode[0]==2&&t.uri.isEmpty()||
       mode[0]==3&&!t.type.startsWith("video/")||mode[0]==4&&!t.type.startsWith("audio/")||
       mode[0]==5&&!t.type.startsWith("image/")||mode[0]==6&&!t.type.contains("zip")||
       mode[0]==7&&!t.name.matches("(?i).*[.](pdf|docx?|xlsx?|pptx?|txt|mht|csv)"))continue;
    if(!t.name.toLowerCase(Locale.ROOT).contains(q))continue;
    matches.add(t);
    if(!t.deleting&&!t.cancel)selection.visible.add(t);
   }
   selection.update();
   for(Task t:matches){
    LinearLayout row=ListUi.row(Browser.this,items,blue,t.type.startsWith("video/")?"play":t.uri.isEmpty()?"download":"file",t.name,null);
    LinearLayout card=ListUi.text(row);
    TextView title=ListUi.title(row);title.setMaxLines(2);title.setEllipsize(android.text.TextUtils.TruncateAt.END);title.setContentDescription(t.name);
    if(t.total>0&&t.uri.isEmpty()){
     ProgressBar progress=new ProgressBar(Browser.this,null,android.R.attr.progressBarStyleHorizontal);
     progress.setProgressTintList(android.content.res.ColorStateList.valueOf(blue));card.addView(progress,-1,dp(5));progress.setTag("progress");
    }
    boolean failed=t.status.startsWith("Stopped");
    if(t.running&&t.total<=0){
     ProgressBar busy=new ProgressBar(Browser.this,null,android.R.attr.progressBarStyleHorizontal);
     busy.setIndeterminate(true);line(card,busy);
    }
    TextView status=label("",12,failed?0xffffbca9:blue);status.setPadding(0,dp(3),0,0);card.addView(status);
    ProgressBar meter=card.findViewWithTag("progress");
    Runnable refresh=()->{
     long total=t.total,done=t.done,speed=t.speed;
     int percent=total>0?(int)(100.0*done/total):0;
     if(meter!=null)meter.setProgress(percent);
     String amount=meter!=null?size(done)+" / "+size(total):size(done);
     String next=t.status+(meter!=null?"  "+percent+"%":"")+" · "+amount.replace(" ","\u00a0");
     if(speed>0){
      next+=" · "+size(speed)+"/s";
      if(total>done)next+=" · "+android.text.format.DateUtils.formatElapsedTime((total-done+speed-1)/speed)+" left";
     }
     if(!next.contentEquals(status.getText()))status.setText(next);
    };
    refresh.run();if(t.live())progressUpdates.put(t,refresh);
    if(!selection.selecting&&!t.deleting&&!t.cancel){
    if(needsLink(t))line(card,btn("Get a fresh link",()->recover(t)));
    else if(t.status.contains("HLS playlist detected"))line(card,btn("Choose HLS format",()->offer(t.url,null,null,-1,t.name,true)));
    else if(failed&&t.hls&&!"application/zip".equals(t.type)){
     line(card,btn("Try original archive instead",()->offer(t.url,null,"application/zip",-1,t.name,true)));
    }
    }
    selection.bind(row,t);
   }
   if(items.getChildCount()==0)line(items,label("No downloads found",14,ink));
   if(anyActive&&appVisible)clock.postDelayed(this,850);
  }};
  libraryRefresh=update;
  selection.redraw=()->{clock.removeCallbacks(update);update.run();};
  category.setOnClickListener(v->ListUi.pick(this,"Show downloads","folder",groups,mode[0],n->{
   if(mode[0]!=n)selection.clear();mode[0]=n;category.setText(groups[n]+" ▾");clock.removeCallbacks(update);update.run();
  }));
  filter.addTextChangedListener(new Watch(){public void afterTextChanged(android.text.Editable e){
   selection.clear();selection.redraw.run();
  }});
  update.run();d.setOnDismissListener(x->{selection.redraw=null;clock.removeCallbacks(update);if(libraryRefresh==update)libraryRefresh=null;unregisterDialog(d);if(library==d)library=null;});
 }
 boolean needsLink(Task t){
  return t.uri.isEmpty()&&t.status.startsWith("Stopped")&&
   (t.status.matches(".*HTTP (401|403|404|410).*")||t.status.contains("Web page")||t.status.contains("expired segment")||t.status.contains("fresh link"));
 }
 void recover(Task t){
  boolean page=MediaLinks.secure(t.page)&&!t.page.equals(t.url);
  Prompt.Builder dialog=new Prompt.Builder(this).setTitle("Get a fresh link")
   .setMessage("The server did not provide this file. Play the video again on the original page and select a current source, or paste a new HTTPS download link. Partial data will not be mixed with the new file.")
   .setNegativeButton("Cancel",null).setNeutralButton("Enter link",(d,i)->manualDownload());
  if(page)dialog.setPositiveButton("Open source page",(d,i)->{
   if(library!=null)library.dismiss();openInNewTab(t.page);
  });
  dialog.show();
 }
 void actions(Task t){
  boolean complete=!t.uri.isEmpty();
  if(t.running||t.status.equals("Queued")){
   choose(t.name,new String[]{"Pause","Details","Cancel download"},i->{
    if(i==1){details(t);return;}
    if(!t.uri.isEmpty()||t.status.equals("Saving")){toast("Already saving");return;}
    t.cancel=i==2;t.interrupted=false;t.pause=true;t.status="Pausing";t.save();
    if(!t.running){
     if(t.cancel){tasks.remove(t);t.part.delete();PairedVideo.cleanup(t.part);prefs.edit().remove("job"+t.id).apply();}
     else {t.status="Paused";t.save();}
    }
    if(libraryRefresh!=null)libraryRefresh.run();
   });return;
  }
  if(!complete){
   if(t.status.contains("HLS playlist detected")){
    choose(t.name,new String[]{"Choose HLS format","Details","Delete"},i->{
     if(i==0)offer(t.url,null,null,-1,t.name,true);else if(i==1)details(t);else remove(t);
    });return;
   }
   if(needsLink(t)){
    choose(t.name,new String[]{"Get a fresh link","Details","Delete"},i->{if(i==0)recover(t);else if(i==1)details(t);else remove(t);});return;
   }
   choose(t.name,new String[]{t.ready?"Save again":t.status.equals("Restart?")?"Restart from zero":t.status.startsWith("Stopped")?"Retry":"Resume","Details","Delete"},i->{
    if(i==1)details(t);else if(i==2)remove(t);else if(t.status.equals("Restart?"))
     new Prompt.Builder(this).setTitle("Restart download?").setMessage("Resume unavailable. Discard "+size(t.done)+" and download again ("+size(t.total)+")?")
     .setPositiveButton("Restart",(d,j)->{if(t.part.delete()||!t.part.exists()){PairedVideo.cleanup(t.part);t.done=0;t.tag="";start(this,t);if(libraryRefresh!=null)libraryRefresh.run();}}).setNegativeButton("Cancel",null).show();
    else{start(this,t);if(libraryRefresh!=null)libraryRefresh.run();}
   });return;
  }
  choose(t.name,new String[]{"Open","Share","Rename","Re-Download","Details","Delete","Save a copy to…"},i->{
   Uri u=Uri.parse(t.uri);
   try{
    if(i==0)startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(u,t.type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
    if(i==1)startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType(t.type).putExtra(Intent.EXTRA_STREAM,u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),null));
    if(i==2){
     EditText e=input("Name");e.setText(t.name);
     new Prompt.Builder(this).setTitle("Rename").setView(e).setPositiveButton("Save",(dlg,k)->{
      ContentValues vals=new ContentValues();vals.put("_display_name",Filespec.clean(e.getText().toString()));
      if(t.deleting||t.remove||t.running)return;
      t.deleting=true;
      storage.execute(()->{
       String result=null;
       try{
        if(getContentResolver().update(u,vals,null,null)==1){
         result=vals.getAsString("_display_name");
         try(android.database.Cursor c=getContentResolver().query(u,new String[]{"_display_name"},null,null,null)){
          if(c!=null&&c.moveToFirst()&&!c.isNull(0))result=c.getString(0);
         }
        }
       }catch(RuntimeException ignored){}
       final String name=result;
       runOnUiThread(()->{
        t.deleting=false;
        if(name!=null&&!t.remove){t.name=name;t.save();}
        if(isFinishing()||isDestroyed())return;
        if(name==null)toast("Rename failed");
        if(libraryRefresh!=null)libraryRefresh.run();
       });
      });
     }).setNegativeButton("Cancel",null).show();
    }
    if(i==3)offer(t.url.isEmpty()?t.page:t.url,null,t.type,t.total,"copy-"+t.name,t.hls,t.audio);
    if(i==4)details(t);
    if(i==5)remove(t);
    if(i==6)extras.export(t);
   }catch(Exception e){toast("File or viewer unavailable");}
  });
 }
 static String displayLink(String link){
  return link==null?"":link.replaceFirst("[?#].*$","…");
 }
 static final java.util.concurrent.ExecutorService storage=java.util.concurrent.Executors.newSingleThreadExecutor();
 void details(Task t){
  LinearLayout l=box(false);l.setPadding(dp(14),dp(10),dp(14),dp(14));
  LinearLayout head=box(true);cell(head,label("Details",20,ink));l.addView(head);
  LinearLayout group=box(false);group.setBackground(bg(panel,18));l.addView(group);
  LinearLayout folder=ListUi.row(this,group,blue,"folder",size(t.total),t.status);
  if(!t.uri.isEmpty())storage.execute(()->{
   try(android.database.Cursor c=getContentResolver().query(Uri.parse(t.uri),new String[]{"relative_path"},null,null,null)){
    if(c==null||!c.moveToFirst())return;
    String path=c.getString(0);
    if(path!=null&&!path.isEmpty())runOnUiThread(()->{
     if(!isDestroyed()&&folder.isAttachedToWindow())((TextView)ListUi.text(folder).getChildAt(1)).setText(path);
    });
   }catch(RuntimeException ignored){}
  });
  for(String[] value:new String[][]{{"File name",t.name},{"File URL",t.url},{"Page URL",t.page}}){
   if(value[1]==null||value[1].isEmpty())continue;
   boolean file=value[0].equals("File name");
   String shown=file?value[1]:displayLink(value[1]);
   LinearLayout row=ListUi.row(this,group,SettingsPanel.SKY,file?"file":"link",
    "Copy "+value[0]+(value[1].equals(shown)?"":" (full link)"),shown);
   ((TextView)ListUi.text(row).getChildAt(1)).setTextIsSelectable(true);
   ListUi.end(this,row,"tabs",muted);
   row.setOnClickListener(v->{
    ClipData clip=ClipData.newPlainText(value[0],value[1]);
    if(!value[1].equals(displayLink(value[1]))){
     PersistableBundle flags=new PersistableBundle();flags.putBoolean("android.content.extra.IS_SENSITIVE",true);
     clip.getDescription().setExtras(flags);
    }
    getSystemService(ClipboardManager.class).setPrimaryClip(clip);toast("Copied");
   });
  }
  ScrollView scroll=new ScrollView(this);scroll.addView(l);Dialog d=sheet(scroll);
  head.addView(glyph("close","Close",d::dismiss));
 }
 void remove(Task t){
  CheckBox file=new CheckBox(this);file.setText("Also delete saved file");
  Prompt.Builder prompt=new Prompt.Builder(this).setTitle("Delete "+t.name+"?");
  if(t.uri.isEmpty())prompt.setMessage("This removes the download and discards any partial file.");
  else prompt.setView(file);
  prompt.setPositiveButton("Delete",(d,i)->{
   if(t.running||t.deleting||t.remove)return;
   if(file.isChecked()&&!t.uri.isEmpty()){
    t.deleting=true;
    storage.execute(()->{
     boolean deleted=false;
     try{deleted=getContentResolver().delete(Uri.parse(t.uri),null,null)>0;}catch(RuntimeException ignored){}
     final boolean success=deleted;
     runOnUiThread(()->{
      t.deleting=false;
      boolean removed=success&&DownloadSelection.forget(t);
      if(isFinishing()||isDestroyed())return;
      if(!removed)toast("File could not be deleted");
      if(libraryRefresh!=null)libraryRefresh.run();
     });
    });
   }else{
    if(!DownloadSelection.forget(t))toast("Partial file could not be deleted");
    if(libraryRefresh!=null)libraryRefresh.run();
   }
  }).setNegativeButton("Cancel",null).show();
 }
}
