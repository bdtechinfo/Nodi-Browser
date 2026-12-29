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
 final int ink=0xfff2f4f6, blue=0xffa1e3cf, base=0xff202226, panel=0xff2b2e33, tile=0xff373a40, muted=0xffbac0ca;
 ProgressBar loading;
 final Extras extras=new Extras(this);
 final TabSession session=new TabSession(this);
 WaveIntro intro;
 EditText homeSearch;
 LinearLayout homeSearchBox;
 boolean homeDockedSearch;
 UrlSuggestions urlSuggestions;
 void privateWindow(){
  startActivity(new Intent(this,PrivateWindow.class).putExtra("filter",prefs.getBoolean("block",true)));
 }
 protected void onActivityResult(int code,int result,Intent data){
  super.onActivityResult(code,result,data);
  if(code==180&&getPackageManager().canRequestPackageInstalls())UpdateJob.install(this);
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
  glyph.setTint(color);glyph.setBounds(0,0,dp(size),dp(size));return glyph;
 }
 boolean motion(){return android.animation.ValueAnimator.areAnimatorsEnabled()&&!prefs.getBoolean("reduce",false);}
 boolean largeText(){return getResources().getConfiguration().fontScale>=1.3f;}
 int wash(int color,int overlay,int alpha){
  if(color==0)return Color.argb(alpha,255,255,255);
  return (int)new android.animation.ArgbEvaluator().evaluate(alpha/255f,color,overlay);
 }
 Drawable control(int color,int radius){
  StateListDrawable states=new StateListDrawable();
  GradientDrawable focus=bg(color,radius);
  focus.setStroke(dp(2),color==blue||color==0xffffbca9?base:blue);
  states.addState(new int[]{android.R.attr.state_focused},focus);
  int overlay=color==blue||color==0xffffbca9?Color.BLACK:Color.WHITE;
  states.addState(new int[]{android.R.attr.state_pressed},bg(wash(color,overlay,38),radius));
  states.addState(new int[]{android.R.attr.state_hovered},bg(wash(color,overlay,22),radius));
  states.addState(new int[]{},bg(color,radius));
  int tint=color==blue||color==0xffffbca9?0x30000000:0x30ffffff;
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
  row.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x27ffffff),null,bg(Color.WHITE,14)));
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
    View divider=new View(this);divider.setBackgroundColor(0xff3b3e43);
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
 boolean appVisible=true;
 void registerDialog(Dialog d){if(d!=null)openDialogs.add(d);}
 void unregisterDialog(Dialog d){if(d!=null)openDialogs.remove(d);}
 int panelAnimStyle(){return motion()?getResources().getIdentifier("PanelSlide","style",getPackageName()):0;}
 void openFullPanel(Dialog panel){openPanel(panel,false,null);}
 void openPanel(Dialog panel,boolean nested,Runnable refreshParent){
  final Dialog previous=activePanel;
  registerDialog(panel);
  panel.setOnDismissListener(d->{
   unregisterDialog(panel);
   if(activePanel!=panel)return;
   activePanel=nested&&previous!=null&&previous.isShowing()?previous:null;
   if(activePanel!=null&&refreshParent!=null&&!isFinishing()&&!isDestroyed())refreshParent.run();
  });
  Window win=panel.getWindow();
  win.setStatusBarColor(base);win.setNavigationBarColor(base);
  win.setBackgroundDrawable(new ColorDrawable(base));
  win.setWindowAnimations(panelAnimStyle());
  panel.show();win.setLayout(-1,-1);
  activePanel=panel;
  if(!nested&&previous!=null&&previous!=panel&&previous.isShowing())previous.dismiss();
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
      int next=dx>0?cur+1:cur-1;
      if(next>=0&&next<tabs.size()){
       select(tabs.get(next));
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
  nav.setOnTouchListener(swipe);
  for(int i=0;i<nav.getChildCount();i++)nav.getChildAt(i).setOnTouchListener(swipe);
 }
 void exitVideo(){
  if(full==null)return;
  frame.removeView(full);full=null;
  nav.setTag(null);toolbar(true);top.setVisibility(topVisibility);
  getWindow().clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
  WebChromeClient.CustomViewCallback cb=exit;exit=null;cb.onCustomViewHidden();
 }
 int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
 LinearLayout box(boolean row){
  LinearLayout l=new LinearLayout(this);l.setOrientation(row?0:1);
  if(row)l.setGravity(Gravity.CENTER_VERTICAL);return l;
 }
 GradientDrawable bg(int color,int radius){
  GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));return g;
 }
 TextView label(String s,int size,int color){
  TextView v=new TextView(this);v.setText(s);v.setTextColor(color);v.setTextSize(size);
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
 public void onCreate(Bundle state){
  setTheme(getResources().getIdentifier("Nodi","style",getPackageName()));
  super.onCreate(state);init(this);HostRules.ensureLoaded(this);NetworkShield.applySavedProxy(null);
  root=box(false);syncUnifiedBackdrop(true);root.setFocusableInTouchMode(true);setContentView(root);root.requestFocus();
  bars=new BrowserBars(this,false,()->go(bar.getText().toString()),()->withPage(web::reload));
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
  root.getViewTreeObserver().addOnGlobalLayoutListener(this::checkKeyboard);
  bars.addKey("back","Back",false,this::onBackPressed);
  bars.addKey("next","Forward",false,()->{
   if(homeOverlay.remove(web))select(web);
   else if(web.canGoForward())web.goForward();
  });
  bars.addKey("menu","Menu",true,this::menu);
  bars.tabs(this::tabList);
  bars.addKey("home","Home",false,()->select(newTab()));
  for(int i=0;i<nav.getChildCount();i++)press(nav.getChildAt(i));
  attachTabSwipe();
  try(java.io.InputStream in=getAssets().open("player.js");java.util.Scanner scanner=new java.util.Scanner(in,"UTF-8")){
   playerScript=scanner.useDelimiter("\\A").next();
  }catch(IOException e){throw new IllegalStateException(e);}
  session.prepare(state);
  if(state==null&&motion()){
   intro=new WaveIntro(this);
   addContentView(intro,new ViewGroup.LayoutParams(-1,-1));
   intro.start(()->{intro=null;session.ready();});
  }else session.ready();
  if(getPackageManager().resolveContentProvider(getPackageName()+".update",0)!=null){
   UpdateJob.schedule(this);
   if(state==null)UpdateJob.permission(this,false);
  }
 }
 protected void onNewIntent(Intent i){super.onNewIntent(i);session.incoming(i);}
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
  super.onSaveInstanceState(out);session.mark(out);
  if(!prefs.getBoolean("restore",true)||!safe(web.getUrl())||MediaLinks.transientUrl(web.getUrl()))return;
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
  if(web!=null)web.onResume();
  if(library!=null&&library.isShowing()&&libraryRefresh!=null)libraryRefresh.run();
 }
 protected void onPause(){
  appVisible=false;
  if(web!=null&&!isInPictureInPictureMode())web.onPause();
  super.onPause();
 }
 protected void onStop(){HostRules.flushStats();session.save();super.onStop();}
 public void onTrimMemory(int level){
  super.onTrimMemory(level);
  if(level>=TRIM_MEMORY_UI_HIDDEN)previews.clear();
 }
 String url(WebView w){return w.getUrl()!=null?w.getUrl():w.getTag()==null?"":w.getTag().toString();}
 String modeScript(){
  return ";if(typeof window.__nodiMode==='function')window.__nodiMode('"+new String[]{"auto","always","off"}[prefs.getInt("player_mode",1)]+"',"+!motion()+")";
 }
 void injectPlayer(WebView v){
  if(HostRules.isPlayStoreBuild(this)&&HostRules.isRestrictedMediaHost(v.getUrl()))return;
  v.evaluateJavascript(playerScript+modeScript(),null);
 }
 WebView newTab(){
  if(tabs.size()>=30){toast("Maximum 30 tabs open");return null;}
  WebView w=new WebView(this);w.setBackgroundColor(base);tabs.add(w);bars.updateTabs(tabs.size());animateTab();
  boolean fillOn=prefs.getBoolean("fill",true);
  w.setImportantForAutofill(fillOn?View.IMPORTANT_FOR_AUTOFILL_YES:View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
  WebSettings s=w.getSettings();s.setSaveFormData(fillOn);s.setTextZoom(prefs.getInt("zoom",100));s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);
  s.setLoadsImagesAutomatically(prefs.getBoolean("images",true));s.setBuiltInZoomControls(true);s.setDisplayZoomControls(false);
  s.setSupportMultipleWindows(true);s.setJavaScriptCanOpenWindowsAutomatically(false);
  PageCache.configure(s,prefs.getBoolean("fastBack",true));
  w.setOnLongClickListener(v->longPress(w));
  final int[] travel={0};
  w.setOnScrollChangeListener((v,x,y,oldX,oldY)->{
   if(web!=w||full!=null||isInPictureInPictureMode())return;
   int delta=y-oldY;
   if(y<=dp(24)){travel[0]=0;toolbar(true);return;}
   if((delta>0)!=(travel[0]>0))travel[0]=0;
   travel[0]+=delta;
   if(Math.abs(travel[0])>=dp(20)){toolbar(delta<0);travel[0]=0;}
  });
  MediaLinks media=new MediaLinks();
  w.setWebViewClient(new FilteredClient(prefs.getBoolean("block",true)){
   public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){
    String next=r.getUrl().toString();
    if(!safe(next))return true;
    if(enabled&&prefs.getBoolean("blockPopups",true)&&r.isForMainFrame()&&!r.hasGesture()){
     if(HostRules.blockedRequest(r.getUrl(),lastPageUrl,true,true,true))return true;
    }
    return false;
   }
   public void onLoadResource(WebView v,String u){media.add(v.getUrl(),u);}
   public void onPageCommitVisible(WebView v,String u){
    if(motion()&&v==web&&v.getAlpha()<1f)v.animate().alpha(1f).setDuration(150).setInterpolator(SMOOTH_OUT).start();
   }
   public void onPageStarted(WebView v,String u,Bitmap icon){
    lastPageUrl=u==null?"":u;
    previews.remove(v);
    media.reset(u);travel[0]=0;
    if(motion()&&v==web)v.setAlpha(.92f);
    injectCosmeticFallback(v,u);
    if(web==v&&!homeOverlay.contains(v)&&!bar.hasFocus()){bar.setText(u);bar.setSelection(0);}
   }
   public void onPageFinished(WebView v,String u){
    lastPageUrl=u==null?"":u;
    if(v.getAlpha()<1f)v.animate().alpha(1f).setDuration(140).start();
    if(safe(u)){remember("history",u);injectCosmeticFallback(v,u);injectPlayer(v);injectVisitedStyle(v);}
    if(web==v&&!homeOverlay.contains(v)&&!bar.hasFocus()){bar.setText(u);bar.setSelection(0);}
   }
  });
  FilteredClient.attachDocumentStartShield(w);
  w.setWebChromeClient(new WebChromeClient(){
   public boolean onCreateWindow(WebView view,boolean isDialog,boolean isUserGesture,Message resultMsg){
    if(prefs.getBoolean("block",true)&&prefs.getBoolean("blockPopups",true)&&!isUserGesture)return false;
    WebView.HitTestResult hit=view.getHitTestResult();
    String target=hit!=null?hit.getExtra():null;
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
    if(v==web){loading.setVisibility(progress>=100?View.INVISIBLE:View.VISIBLE);loading.setProgress(progress,motion()&&progress>loading.getProgress());}
    if(progress>=30&&safe(v.getUrl()))injectPlayer(v);
   }
   public boolean onJsPrompt(WebView v,String page,String message,String u,JsPromptResult result){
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
 void showMedia(WebView owner,ArrayList<String> links){
  if(links.isEmpty()){
   new Prompt.Builder(this).setTitle("No downloadable source yet")
    .setMessage("Play for a few seconds and scan again, or enter a direct HTTPS link. Some players only provide protected or temporary media.")
    .setPositiveButton("Scan again",(dialog,i)->{if(web==owner)owner.evaluateJavascript("if(typeof window.__nodiRescan==='function')window.__nodiRescan()",null);})
    .setNeutralButton("Enter link",(dialog,i)->manualDownload()).setNegativeButton("Close",null).show();
   return;
  }
  LinearLayout l=box(false);l.setPadding(dp(14),dp(10),dp(14),dp(14));
  LinearLayout head=box(true);cell(head,label("Media on this page",19,ink));l.addView(head);
  ScrollView sc=new ScrollView(this);sc.addView(l);Dialog d=sheet(sc);
  head.addView(glyph("close","Close",d::dismiss));
  line(l,label("Check the source. Other videos may be listed.",13,muted));
  LinearLayout sources=box(false);sources.setBackground(bg(panel,18));l.addView(sources);
  String pageTitle=owner.getTitle();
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
     if(!d.isShowing()||isDestroyed())return;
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
  appVisible=false;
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
  for(WebView w:tabs)w.destroy();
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
  return HOME_THEMES[Math.max(0,Math.min(HOME_THEMES.length-1,prefs.getInt("theme",0)))];
 }
 void syncSystemBars(){
  int[] c=currentThemeColors();
  getWindow().setStatusBarColor(c[0]);
  getWindow().setNavigationBarColor(c[2]);
 }
 void syncUnifiedBackdrop(boolean onHome){
  int[] c=currentThemeColors();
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
 void select(WebView w){
  if(w==null)return;
  if(w==web&&w.getParent()==frame){toolbar(true);return;}
  snapshot();
  root.requestFocus();toolbar(true);loading.setVisibility(View.INVISIBLE);if(web!=null)web.onPause();web=w;web.onResume();frame.removeAllViews();bar.setText(url(w));
  if(homeOverlay.contains(w)){bar.setText("");w.onPause();}
  else if(!url(w).isEmpty()){
   attach();if(w.getUrl()==null)w.loadUrl(url(w));return;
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
  signals.setBackground(bars.glassSurface(0x9618242e,0x426df2ce,22));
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
  if(brandLogo!=null){brandLogo=brandLogo.mutate();brandLogo.setBounds(0,0,dp(52),dp(45));}
  brand.setCompoundDrawables(brandLogo,null,null,null);brand.setCompoundDrawablePadding(dp(11));h.addView(brand,-2,-2);h.setFocusableInTouchMode(true);h.requestFocus();
  GradientDrawable searchGlass=bg(0xee24363f,32);searchGlass.setStroke(Math.max(1,dp(1)),0x546df2ce);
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
   searchGlass.setStroke(Math.max(1,dp(1)),f?0xff6df2ce:0x546df2ce);
   searchGlass.setColor(f?0xff19333b:0xee24363f);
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
   shortcut("book","Bookmarks",0xffc7bdf2,()->links("marks")),
   shortcut("history","History",0xffffcf94,()->links("history")),
   shortcut("play","Watch later",0xff9cc5ff,()->links("later")));
  shortcuts(groups,"BROWSER",SettingsPanel.LAVENDER,
   shortcut("private","Private",0xffb7d1f5,this::privateWindow),
   shortcut("shield","Ad block",0xffdbc6f7,this::blocking),
   shortcut("tools","Tools",0xffecb9ad,this::tools),
   shortcut("settings","Settings",blue,this::settings));
  h.addView(new Space(this),new LinearLayout.LayoutParams(1,0,1.08f));
  TextView mark=label("jABER-IT™",12,muted);mark.setLetterSpacing(.12f);mark.setPadding(0,dp(16),0,0);h.addView(mark,-2,-2);
  sc.addView(h);frame.addView(sc);reveal(signals,0);reveal(brand,25);reveal(searchBox,55);reveal(groups,95);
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
  String u=text.trim();if(u.isEmpty())return;
  if(urlSuggestions!=null)urlSuggestions.hide();
  if(u.startsWith("http://"))u="https://"+u.substring(7);
  if(!safe(u))u=u.contains(".")&&!u.contains(" ")&&!u.contains("://")?"https://"+u:new String[]{"https://www.google.com/search?q=","https://duckduckgo.com/?q=","https://www.bing.com/search?q="}[prefs.getInt("engine",0)]+Uri.encode(u);
  if(getCurrentFocus()!=null)getSystemService(InputMethodManager.class).hideSoftInputFromWindow(getCurrentFocus().getWindowToken(),0);bar.clearFocus();getSystemService(InputMethodManager.class).hideSoftInputFromWindow(bar.getWindowToken(),0);
  homeOverlay.remove(web);root.requestFocus();web.onResume();web.setTag(u);bar.setText(u);bar.setSelection(0);attach();web.loadUrl(u);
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
    WebView bg=newTab();
    if(bg!=null){
     bg.setTag(link);bg.loadUrl(link);bg.onPause();remember("history",link);
     markLinkVisited(web,link);
     toast("Opened in background tab");
    }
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
  tabs.clear();
  previews.clear();
  frame.removeAllViews();
  web=null;
  select(newTab());
  for(WebView t:old)try{t.destroy();}catch(Exception ignored){}
 }
 void closeTab(WebView target){
  int i=tabs.indexOf(target);if(i<0)return;
  String link=url(target);
  if(prefs.getBoolean("saveHistory",true)&&safe(link)){
   temporaryClosed=MediaLinks.transientUrl(link)?link:null;
   if(temporaryClosed==null)prefs.edit().putString("closed",link).apply();
   else prefs.edit().remove("closed").apply();
  }
  tabs.remove(i);bars.updateTabs(tabs.size());
  if(target==web)select(tabs.isEmpty()?newTab():tabs.get(Math.min(i,tabs.size()-1)));
  previews.remove(target);
  target.destroy();
 }
 public void onBackPressed(){
  if(full!=null){exitVideo();return;}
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
  if(!homeOverlay.contains(web)&&web.canGoBack()){web.goBack();return;}
  if(!homeOverlay.contains(web)&&!url(web).isEmpty()){
   homeOverlay.add(web);select(web);return;
  }
  if(tabs.size()>1){closeTab(web);return;}
  new Prompt.Builder(this).centered().setTitle("Exit Nodi Browser?")
   .setMessage("Ready to end this browsing session?")
   .setNegativeButton("Cancel",null).setPositiveButton("Exit",(d,i)->finish()).show();
 }
 void remember(String k,String u){
  if(k.equals("history")&&(!prefs.getBoolean("saveHistory",true)||MediaLinks.transientUrl(u)))return;
  ArrayList<String> a=new ArrayList<>(Arrays.asList(prefs.getString(k,"").split("\n")));
  a.remove("");a.remove(u);a.add(0,u);
  SharedPreferences.Editor edit=prefs.edit();
  if(k.equals("history"))edit.putLong("visit:"+u,System.currentTimeMillis());
  for(int i=300;i<a.size();i++)LibraryInfo.forget(edit,k,a.get(i));
  edit.putString(k,String.join("\n",a.subList(0,Math.min(a.size(),300)))).apply();
 }
 void links(String key){
  String data=prefs.getString(key,"");if(data.isEmpty()){toast("Nothing saved yet");return;}
  ArrayList<String> all=new ArrayList<>(Arrays.asList(data.split("\n")));
  ArrayAdapter<String> adapter=new ArrayAdapter<String>(this,android.R.layout.simple_list_item_1,new ArrayList<>(all)){
   public View getView(int position,View old,ViewGroup parent){
    Uri u=Uri.parse(getItem(position));
    LinearLayout r=ListUi.row(Browser.this,null,blue,key.equals("marks")?"book":key.equals("later")?"play":"history",
      u.getHost()==null?getItem(position):u.getHost(),u.getPath()==null||u.getPath().isEmpty()?"/":u.getPath());
    TextView host=ListUi.title(r),path=(TextView)ListUi.text(r).getChildAt(1);
    String link=getItem(position);
    if(key.equals("marks")){
     String name=LibraryInfo.name(link),folder=LibraryInfo.folder(link);
     String address=host.getText()+path.getText().toString();
     if(!name.isEmpty())host.setText(name);
     path.setText((folder.isEmpty()?"":folder+"  ·  ")+(name.isEmpty()?path.getText():address));
    }else if(key.equals("history")){
     String date=LibraryInfo.date(link);
     if(!date.isEmpty())path.setText(date+"  ·  "+path.getText());
    }
    for(TextView text:new TextView[]{host,path}){
     text.setMaxLines(2);text.setContentDescription(text.getText());text.setEllipsize(android.text.TextUtils.TruncateAt.END);

    }
    ImageButton more=glyph("menu","Options for "+link,()->{
     ListView lv=(ListView)parent;
     int index=getPosition(link);
     if(index>=0)lv.getOnItemLongClickListener().onItemLongClick(lv,r,index,getItemId(index));
    });
    r.addView(more);
    r.setFocusable(true);
    r.setOnClickListener(v->((ListView)parent).performItemClick(r,position,getItemId(position)));
    r.setOnLongClickListener(v->more.performClick());
    return r;
   }
  };
  String[] selected={null};
  EditText q=input(largeText()?"Search":key.equals("marks")?"Search name, folder or URL":"Search URLs");q.addTextChangedListener(new Watch(){public void afterTextChanged(android.text.Editable e){
   adapter.clear();String needle=e.toString().toLowerCase(Locale.ROOT);
   adapter.setNotifyOnChange(false);
   for(String link:all){
    if(selected[0]!=null&&!selected[0].equals(LibraryInfo.folder(link)))continue;
    String meta=key.equals("marks")?LibraryInfo.name(link)+" "+LibraryInfo.folder(link):key.equals("history")?LibraryInfo.date(link):"";
    if((meta+" "+Uri.decode(link)+" "+link).toLowerCase(Locale.ROOT).contains(needle))adapter.add(link);
   }
   adapter.notifyDataSetChanged();
  }});
  ListView list=new ListView(this);list.setItemsCanFocus(true);list.setAdapter(adapter);list.setBackground(bg(panel,18));list.setDivider(new InsetDrawable(new ColorDrawable(0xff3b3e43),dp(56),0,dp(14),0));list.setDividerHeight(1);
  LinearLayout l=box(false);l.setPadding(dp(12),dp(10),dp(12),dp(10));
  LinearLayout head=box(true);
  cell(head,label(key.equals("marks")?"Bookmarks":key.equals("later")?"Watch later":"History",19,ink));
  l.addView(head);
  q.setCompoundDrawables(icon("search",16,muted),null,null,null);q.setCompoundDrawablePadding(dp(8));line(l,q);
  if(key.equals("marks")){
   Button folders=btn("All folders",()->{});
   folders.setCompoundDrawables(icon("folder",16,blue),null,icon("next",16,muted),null);
   folders.setOnClickListener(v->{
    ArrayList<String> values=new ArrayList<>();values.add(null);values.add("");
    for(String u:all)if(!values.contains(LibraryInfo.folder(u)))values.add(LibraryInfo.folder(u));
    String[] labels=values.toArray(new String[0]);labels[0]="All folders";labels[1]="Unfiled";
    ListUi.pick(this,"Folders","folder",labels,values.indexOf(selected[0]),i->{selected[0]=values.get(i);folders.setText(labels[i]);q.setText(q.getText().toString());});
   });
   line(l,folders);
  }

  TextView empty=label("No matching links",14,muted);l.addView(empty);list.setEmptyView(empty);l.addView(list);
  Dialog d=librarySheet(l);head.addView(glyph("close","Close",d::dismiss));d.getWindow().setBackgroundDrawable(bg(base,22));list.setOnItemClickListener((v,x,i,id)->{d.dismiss();go(adapter.getItem(i));});
  list.setOnItemLongClickListener((v,x,i,id)->{
   String link=adapter.getItem(i);choose("Saved link",key.equals("marks")?new String[]{"Open in new tab","Copy","Remove","Edit bookmark"}:new String[]{"Open in new tab","Copy","Remove"},n->{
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
     .setNegativeButton("Cancel",null).setPositiveButton("Remove",(dialog,which)->{all.remove(link);adapter.remove(link);SharedPreferences.Editor erase=prefs.edit();LibraryInfo.forget(erase,key,link);erase.putString(key,String.join("\n",all)).apply();}).show();
   });return true;
  });
 }
 abstract class Watch implements android.text.TextWatcher{
  public void beforeTextChanged(CharSequence s,int a,int b,int c){}
  public void onTextChanged(CharSequence s,int a,int b,int c){}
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
  win.setBackgroundDrawable(bg(centered?panel:base,centered?26:22));
  win.setWindowAnimations(page?panelAnimStyle():!motion()?0:centered?android.R.style.Animation_Dialog:getResources().getIdentifier("Slide","style",getPackageName()));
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
   menuItem(d,"book","Bookmarks",SettingsPanel.LAVENDER,()->links("marks")),
   menuItem(d,"history","History",SettingsPanel.AMBER,()->links("history")),
   menuItem(d,"settings","Settings",SettingsPanel.SKY,this::settings));
 }
 View menuItem(Dialog d,String key,String title,int color,Runnable run){
  return shortcut(key,title,color,()->{d.dismiss();run.run();});
 }
 void findText(){
  EditText term=input("Find in page");
  new Prompt.Builder(this).setTitle("Find in page").setView(term).setPositiveButton("Find",(d,i)->{
   web.findAllAsync(term.getText().toString());
   LinearLayout row=box(true);row.setPadding(dp(10),dp(10),dp(10),dp(10));Dialog panel=sheet(row);
   if(largeText()){
    cell(row,glyph("back","Previous",()->web.findNext(false)));
    cell(row,glyph("go","Next",()->web.findNext(true)));
   }else{cell(row,btn("Previous",()->web.findNext(false)));cell(row,btn("Next",()->web.findNext(true)));}
   cell(row,btn("Done",panel::dismiss));
   panel.setOnDismissListener(x->web.clearMatches());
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
    settings.setUserAgentString(desktop?"Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36":null);web.reload();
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
  cell(buttons,btn("Cancel",dialog::dismiss));
  Button clearBtn=btn("Clear",()->{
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
  boolean detected=Playlist.matches(u)||mime!=null&&mime.split(";")[0].trim().toLowerCase(Locale.ROOT).endsWith("mpegurl");
  offer(u,cd,mime,len,title,detected);
 }
 static final java.util.concurrent.ExecutorService dataSaveWorker=java.util.concurrent.Executors.newSingleThreadExecutor();
 void saveDataUrl(String dataUrl,String cd){
  if(dataUrl==null||dataUrl.length()>36000000){toast("File too large for inline download");return;}
  int comma=dataUrl.indexOf(',');
  if(comma<5){toast("Invalid file data");return;}
  String meta=dataUrl.substring(5,comma);
  boolean b64=meta.endsWith(";base64");
  String rawMime=meta.replace(";base64","").split(";")[0].trim();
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
 void offer(String u,String cd,String mime,long len,String title,boolean hls){
  if(!safe(u)){toast("Open a direct web link first");return;}
  if(u.startsWith("http://")){toast("Use a secure HTTPS download link");return;}
  if(hls&&!"application/zip".equals(mime)&&!"video/mp2t".equals(mime)){
   int selected=prefs.getInt("hls_choice",0);
   if(selected!=0){offer(u,cd,selected==1?"application/zip":"video/mp2t",-1,title,true);return;}
   new HlsPicker(this,-1,i->offer(u,cd,i==1?"application/zip":"video/mp2t",-1,title,true));return;
  }
  boolean archive=StreamArchive.dash(u)||hls&&"application/zip".equals(mime);
  String format=archive?"application/zip":mime;
  String name=Filespec.submitted(Filespec.name(u,cd,format,title),"",archive,hls);
  String guessed=URLConnectionType(name);
  String type=format==null||format.equals("application/octet-stream")||format.equals("video/unknown")?guessed:format.split(";")[0];
  LinearLayout l=box(false);l.setPadding(dp(12),dp(14),dp(12),dp(16));
  LinearLayout heading=box(true);line(l,heading);
  TextView caption=label(archive?"Save archive":hls?"Save stream":"Save to device",18,ink);
  caption.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));cell(heading,caption);
  TextView formatTag=label(archive?"ZIP":hls?"TS":Filespec.extension(name).toUpperCase(Locale.ROOT),12,blue);
  if(formatTag.length()==0)formatTag.setVisibility(View.GONE);
  formatTag.setMaxWidth(dp(72));formatTag.setSingleLine();formatTag.setBackground(bg(0xff354641,10));heading.addView(formatTag);
  LinearLayout info=box(false);info.setBackground(bg(panel,18));line(l,info);
  String amount=archive||hls?"Size updates during download":size(len);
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
  Button save=btn("Download",()->{
   if(edit.getText().toString().trim().isEmpty()){edit.setError("Enter a file name");return;}
   String clean=Filespec.submitted(edit.getText().toString(),name,archive,hls);
   d.dismiss();
   Task task=new Task(this,u,clean,type,url(web));task.hls=hls;task.agent=web.getSettings().getUserAgentString();task.total=len;task.edited=!clean.equals(name);
   enqueue(task);
  });edit.setOnEditorActionListener((v,a,e)->{if(a!=EditorInfo.IME_ACTION_DONE)return false;save.performClick();return true;});save.setCompoundDrawables(icon("download",17,base),null,null,null);save.setPadding(dp(14),0,dp(14),0);save.setTextColor(base);save.setBackground(control(blue,12));LinearLayout buttons=box(!largeText());
  Button cancel=btn("Cancel",d::dismiss);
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
      old.remove=true;tasks.remove(old);prefs.edit().remove("job"+old.id).apply();old.part.delete();submit(task);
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
   if(Build.VERSION.SDK_INT>=33&&prefs.getBoolean("notify",true)&&!prefs.getBoolean("notificationAsked",false)&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0)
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
   if(action==0){for(Task t:tasks){
    if(t.uri.isEmpty()&&!t.status.equals("Saving")&&(t.running||t.status.equals("Queued"))){
     t.pause=true;t.status=t.running?"Pausing":"Paused";t.save();
    }
   }if(libraryRefresh!=null)libraryRefresh.run();}
   if(action==1){for(Task t:tasks)if(!t.running&&t.status.startsWith("Paused"))start(this,t);if(libraryRefresh!=null)libraryRefresh.run();}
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
  Button category=btn("All ▾",()->{});cell(filters,category);
  if(largeText())category.getLayoutParams().height=-1;
  cell(filters,btn("Open folder",()->{
   try{startActivity(new Intent(android.app.DownloadManager.ACTION_VIEW_DOWNLOADS));}
   catch(Exception ignored){toast("Open Downloads in Files");}
  }));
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
   for(Task t:tasks)if(t.running||"Downloading".equals(t.status)||"Starting".equals(t.status)||"Queued".equals(t.status)||"Pausing".equals(t.status)||"Saving".equals(t.status)){anyActive=true;break;}
   String q=filter.getText().toString().toLowerCase(Locale.ROOT);
   StringBuilder state=new StringBuilder(q).append('/').append(mode[0]).append('/').append(selection.revision);
   for(Task t:tasks)state.append(t.id).append(t.uri).append(t.type).append(t.deleting).append(t.status).append(t.name).append(t.total>0).append(t.running).append(t.cancel);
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
    refresh.run();progressUpdates.put(t,refresh);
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
    t.cancel=i==2;t.pause=true;t.status="Pausing";
    if(!t.running){
     if(t.cancel){tasks.remove(t);t.part.delete();prefs.edit().remove("job"+t.id).apply();}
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
     .setPositiveButton("Restart",(d,j)->{if(t.part.delete()||!t.part.exists()){t.done=0;t.tag="";start(this,t);if(libraryRefresh!=null)libraryRefresh.run();}}).setNegativeButton("Cancel",null).show();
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
      try{
       if(getContentResolver().update(u,vals,null,null)!=1)throw new IOException();
       try(android.database.Cursor c=getContentResolver().query(u,new String[]{"_display_name"},null,null,null)){
        if(c.moveToFirst()){t.name=c.getString(0);t.save();if(libraryRefresh!=null)libraryRefresh.run();}
       }
      }catch(Exception ex){toast("Rename failed");}
     }).setNegativeButton("Cancel",null).show();
    }
    if(i==3)offer(t.url.isEmpty()?t.page:t.url,null,t.type,t.total,"copy-"+t.name,t.hls);
    if(i==4)details(t);
    if(i==5)remove(t);
    if(i==6)extras.export(t);
   }catch(Exception e){toast("File or viewer unavailable");}
  });
 }
 static String displayLink(String link){
  return link==null?"":link.replaceFirst("[?#].*$","…");
 }
 void details(Task t){
  LinearLayout l=box(false);l.setPadding(dp(14),dp(10),dp(14),dp(14));
  LinearLayout head=box(true);cell(head,label("Details",20,ink));l.addView(head);
  String location="";
  if(!t.uri.isEmpty())try(android.database.Cursor c=getContentResolver().query(Uri.parse(t.uri),new String[]{"relative_path"},null,null,null)){
   if(c.moveToFirst())location=c.getString(0);
  }catch(Exception ignored){}
  LinearLayout group=box(false);group.setBackground(bg(panel,18));l.addView(group);
  ListUi.row(this,group,blue,"folder",size(t.total),location.isEmpty()?t.status:location);
  for(String[] value:new String[][]{{"File name",t.name},{"File URL",t.url},{"Page URL",t.page}}){
   if(value[1].isEmpty())continue;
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
   if(t.running)return;
   try{
    if(file.isChecked()&&!t.uri.isEmpty()&&getContentResolver().delete(Uri.parse(t.uri),null,null)==0){toast("File could not be deleted");return;}
    if(!DownloadSelection.forget(t))toast("Partial file could not be deleted");
    if(libraryRefresh!=null)libraryRefresh.run();
   }catch(Exception ex){toast("Delete failed");}
  }).setNegativeButton("Cancel",null).show();
 }
}
