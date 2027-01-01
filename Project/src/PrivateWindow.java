package io.nodi.browser;
import android.app.Activity;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.view.inputmethod.*;
import android.webkit.*;
import android.widget.*;
import java.util.ArrayList;

/** Isolated renderer profile. Never initializes the normal download/history store. */
public class PrivateWindow extends Activity {
 private static boolean initialized;
 private final ArrayList<WebView> tabs=new ArrayList<>();
 private WebView page;
 private EditText entry;
 private FrameLayout container;
 private BrowserBars bars;
 private View welcome;
 private Button closeTab;
 boolean light,black;
 private boolean filter;
 protected void onCreate(Bundle state){
  boolean isolated=true;
  if(!initialized)try{WebView.setDataDirectorySuffix("private");initialized=true;}catch(RuntimeException failure){isolated=false;}
  int mode=getIntent().getIntExtra("displayMode",Appearance.DARK);
  light=Appearance.light(this,mode);black=mode==Appearance.AMOLED;
  if(light)setTheme(android.R.style.Theme_Material_Light_NoActionBar);
  super.onCreate(state);
  if(!isolated){Toast.makeText(this,"Private storage unavailable",Toast.LENGTH_LONG).show();finish();return;}
  Appearance.bars(getWindow(),light);
  Transfers.init(this);HostRules.ensureLoaded(this);NetworkShield.applySavedProxy(null);
  getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
  filter=getIntent().getBooleanExtra("filter",true);
  CookieManager.getInstance().setAcceptCookie(false);
  CookieManager.getInstance().removeAllCookies(null);
  WebStorage.getInstance().deleteAllData();
  LinearLayout root=new LinearLayout(this);root.setOrientation(1);
  android.graphics.drawable.GradientDrawable privBg=new android.graphics.drawable.GradientDrawable(
   android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
   black?Appearance.BLACK:light?new int[]{0xfff8f6fc,0xffefeaf9,0xfff8f6fc}:new int[]{0xff151320,0xff1c192b,0xff13111c});
  root.setBackground(privBg);
  getWindow().setStatusBarColor(black?0:light?0xfff8f6fc:0xff151320);getWindow().setNavigationBarColor(black?0:light?0xfff8f6fc:0xff13111c);
  bars=new BrowserBars(this,true,this::navigate,()->{
   if(page!=null&&page.getUrl()!=null&&page.getUrl().startsWith("https://"))page.reload();
   else entry.requestFocus();
  });
  entry=bars.entry;entry.setSaveEnabled(false);entry.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);entry.setImeOptions(entry.getImeOptions()|EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);entry.setOnFocusChangeListener((v,focus)->entry.setTransformationMethod(focus?null:android.text.method.PasswordTransformationMethod.getInstance()));entry.setTransformationMethod(android.text.method.PasswordTransformationMethod.getInstance());root.addView(bars.top);
  container=new FrameLayout(this);root.addView(container,new LinearLayout.LayoutParams(-1,0,1));
  welcome=landing();
  Button[] buttons={key("nav_tabs","Private tabs",false,this::manager),key("nav_back","Back",false,this::onBackPressed),key("plus","New",false,this::addTab),
   closeTab=key("close","Close (1)",false,this::close),key("go","Exit",true,this::exitPrivate)};
  for(Button b:buttons){
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,bars.dp(40),1);
   lp.setMargins(bars.dp(4),bars.dp(2),bars.dp(4),bars.dp(2));
   bars.nav.addView(b,lp);
  }
  bars.attachNav(root);root.setFocusableInTouchMode(true);root.requestFocus();setContentView(root);Browser.applySystemBarInsets(root);if(getIntent().getBooleanExtra("grid",false)){empty();manager();}else addTab();
 }
 private Button key(String icon,String desc,boolean accentPill,Runnable run){
  final int s=bars.dp(19);
  final android.graphics.drawable.Drawable ic=bars.icon(icon,19,accentPill?light?Color.WHITE:0xff1a1528:bars.accent);
  if(ic!=null)ic.setBounds(0,0,s,s);
  Button b=new Button(this){
   @Override protected void onDraw(android.graphics.Canvas canvas){
    if(ic!=null){
     canvas.save();
     canvas.translate((getWidth()-s)/2f,(getHeight()-s)/2f);
     ic.setBounds(0,0,s,s);
     ic.draw(canvas);
     canvas.restore();
    }
   }
  };
  b.setAllCaps(false);b.setText(desc);b.setTextSize(0f);b.setTextColor(Color.TRANSPARENT);
  b.setContentDescription(desc);b.setStateListAnimator(null);b.setMinWidth(0);b.setMinimumWidth(0);
  b.setPadding(0,0,0,0);
  android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable();
  bg.setColor(accentPill?bars.accent:0x22dbcbff);bg.setCornerRadius(bars.dp(14));
  bg.setStroke(Math.max(1,bars.dp(1)),accentPill?0x00000000:0x28dbcbff);
  b.setBackground(new android.graphics.drawable.RippleDrawable(
   android.content.res.ColorStateList.valueOf(accentPill?0x381a1528:0x38dbcbff),bg,bars.bg(Color.WHITE,14)));
  b.setOnClickListener(v->run.run());return b;
 }
 private TextView label(String text,int size,int color){
  TextView t=new TextView(this);t.setText(text);t.setTextSize(size);t.setTextColor(light?0xff463953:color);return t;
 }
 private View landing(){
  ScrollView sc=new ScrollView(this);sc.setBackgroundColor(Color.TRANSPARENT);sc.setFillViewport(true);
  LinearLayout body=new LinearLayout(this);body.setOrientation(1);body.setGravity(Gravity.CENTER);
  int pad=bars.dp(18);body.setPadding(pad,pad,pad,pad);sc.addView(body);
  ImageView mark=new ImageView(this);mark.setImageDrawable(bars.icon("private",30,bars.accent));
  mark.setPadding(bars.dp(15),bars.dp(15),bars.dp(15),bars.dp(15));
  android.graphics.drawable.GradientDrawable badgeBg=new android.graphics.drawable.GradientDrawable();
  badgeBg.setColor(light?0xffeee6fb:0xff2a253d);badgeBg.setCornerRadius(bars.dp(20));badgeBg.setStroke(Math.max(1,bars.dp(1)),0x38dbcbff);
  mark.setBackground(badgeBg);body.addView(mark,bars.dp(60),bars.dp(60));
  TextView heading=label("Private Mode",21,0xfff2f4f6);
  heading.setTypeface(android.graphics.Typeface.create("sans-serif-medium",android.graphics.Typeface.BOLD));
  heading.setPadding(0,bars.dp(14),0,bars.dp(4));body.addView(heading);
  TextView sub=label("Separate session • No browsing history",12,0xffa9a2bc);
  sub.setPadding(0,0,0,bars.dp(16));body.addView(sub);
  LinearLayout group=new LinearLayout(this);group.setOrientation(1);
  android.graphics.drawable.GradientDrawable cardBg=new android.graphics.drawable.GradientDrawable();
  cardBg.setColor(light?Color.WHITE:0xe6201d30);cardBg.setCornerRadius(bars.dp(18));cardBg.setStroke(Math.max(1,bars.dp(1)),0x24dbcbff);
  group.setBackground(cardBg);body.addView(group,-1,-2);
  String[][] items={{"history","No history saved","Visited pages stay off your device."},{"shield","Cookies & autofill off","Trackers and form data are blocked."},{"download","Isolated process","Closing Private Mode wipes everything."}};
  for(String[] item:items){
   if(group.getChildCount()>0){
    View line=new View(this);line.setBackgroundColor(0x1edbcbff);
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,1);lp.setMargins(bars.dp(56),0,bars.dp(14),0);group.addView(line,lp);
   }
   LinearLayout row=bars.row();row.setPadding(bars.dp(13),bars.dp(11),bars.dp(13),bars.dp(11));
   ImageView image=new ImageView(this);image.setImageDrawable(bars.icon(item[0],17,bars.accent));
   image.setBackground(bars.bg(light?0xffeee6fb:0xff2e2942,10));int inset=bars.dp(7);image.setPadding(inset,inset,inset,inset);row.addView(image,bars.dp(32),bars.dp(32));
   LinearLayout text=new LinearLayout(this);text.setOrientation(1);text.setPadding(bars.dp(12),0,0,0);
   text.addView(label(item[1],14,0xfff2f4f6));text.addView(label(item[2],12,0xffb5aec7));
   row.addView(text,new LinearLayout.LayoutParams(0,-2,1));group.addView(row);
  }
  TextView note=label("Websites and your network provider can still see your IP.",12,0xff9e97b2);
  note.setGravity(Gravity.CENTER);note.setPadding(pad,bars.dp(14),pad,0);body.addView(note);return sc;
 }
 private void navigate(){
  String s=entry.getText().toString().trim();if(s.isEmpty())return;
  if(page==null)addTab();if(page==null)return;
  if(!s.startsWith("https://"))s=s.contains(".")&&!s.contains(" ")&&!s.contains(":")?"https://"+s:"https://duckduckgo.com/?q="+Uri.encode(s);
  getSystemService(InputMethodManager.class).hideSoftInputFromWindow(entry.getWindowToken(),0);
  bars.loadedPage(null);entry.clearFocus();welcome.setVisibility(View.GONE);entry.setText(s);entry.setSelection(0);page.loadUrl(s);
 }
 private void addTab(){
  int limit=TabSession.validLimit(getIntent().getIntExtra("tabLimit",20));
  if(tabs.size()>=limit){
   android.widget.Toast.makeText(this,"Tab limit · "+limit,android.widget.Toast.LENGTH_SHORT).show();return;
  }
  WebView v=new WebView(Appearance.website(this,getIntent().getIntExtra("websiteMode",0)));tabs.add(v);
  v.setSaveEnabled(false);v.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
  WebSettings s=v.getSettings();s.setAllowFileAccess(false);s.setAllowContentAccess(false);
  s.setCacheMode(WebSettings.LOAD_NO_CACHE);s.setDomStorageEnabled(false);s.setJavaScriptEnabled(true);
  s.setGeolocationEnabled(false);s.setSupportMultipleWindows(false);
  v.setWebViewClient(new FilteredClient(filter){
   public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){return !"https".equals(r.getUrl().getScheme());}
   public void onPageStarted(WebView w,String u,android.graphics.Bitmap icon){
    lastPageUrl=u==null?"":u;injectCosmeticFallback(w,u);
    if(w!=page)return;
    bars.loadedPage(null);
    boolean site=u.startsWith("https://");welcome.setVisibility(site?View.GONE:View.VISIBLE);
    if(!entry.hasFocus()){entry.setText(site?u:"");entry.setSelection(0);}}
   public void onPageFinished(WebView w,String u){if(w==page&&u!=null&&u.equals(w.getUrl()))bars.loadedPage(u);lastPageUrl=u==null?"":u;injectCosmeticFallback(w,u);}
  });
  FilteredClient.attachDocumentStartShield(v);
  v.setDownloadListener((url,agent,cd,mime,size)->Toast.makeText(this,"Downloads are disabled in private mode",Toast.LENGTH_SHORT).show());
  v.setBackgroundColor(Color.TRANSPARENT);
  v.loadUrl("about:blank");
  show(v);
 }
 private void show(WebView w){
  entry.clearFocus();if(page!=null)page.onPause();container.removeAllViews();page=w;container.addView(w);container.addView(welcome);w.onResume();
  String u=w.getUrl();bars.loadedPage(w.getProgress()==100?u:null);welcome.setVisibility(u!=null&&u.startsWith("https://")?View.GONE:View.VISIBLE);entry.setText(u!=null&&u.startsWith("https://")?u:"");closeTab.setText("Close ("+tabs.size()+")");closeTab.setContentDescription("Close ("+tabs.size()+")");
 }
 private void close(){
  if(page==null){manager();return;}
  if(tabs.size()==1){empty();return;}
  WebView old=page;int i=tabs.indexOf(old);tabs.remove(old);show(tabs.get(Math.max(0,i-1)));old.destroy();
 }
 private void empty(){
  container.removeAllViews();if(page!=null)page.clearCache(true);for(WebView v:tabs){v.stopLoading();v.clearHistory();v.destroy();}
  tabs.clear();page=null;entry.setText("");bars.loadedPage(null);closeTab.setContentDescription("Close (0)");
  CookieManager.getInstance().removeAllCookies(null);WebStorage.getInstance().deleteAllData();
  Button plus=key("plus","Create a private tab",true,this::addTab);
  container.addView(plus,new FrameLayout.LayoutParams(bars.dp(60),bars.dp(60),Gravity.CENTER));
  TextView msg=label("No private tabs",16,light?Color.DKGRAY:Color.WHITE);msg.setGravity(Gravity.CENTER);
  container.addView(msg,new FrameLayout.LayoutParams(-1,bars.dp(88),Gravity.TOP));
 }
 void exitPrivate(){
  if(tabs.isEmpty()){finish();return;}
  new android.app.AlertDialog.Builder(this).setTitle("Close "+tabs.size()+" private tabs?").setNegativeButton("Cancel",null)
   .setPositiveButton("Exit",(x,i)->finish()).show();
 }
 @Override protected void onNewIntent(android.content.Intent intent){
  super.onNewIntent(intent);setIntent(intent);
  if(intent.getBooleanExtra("grid",false))manager();else if(page==null)addTab();
 }
 void normal(){
  startActivity(new android.content.Intent(this,Browser.class).setPackage(getPackageName()).setAction("io.nodi.browser.NORMAL_GRID")
    .addFlags(android.content.Intent.FLAG_ACTIVITY_REORDER_TO_FRONT));
 }
 void manager(){
  android.app.Dialog dialog=new android.app.Dialog(this);
  dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
  LinearLayout body=new LinearLayout(this);body.setOrientation(1);body.setBackgroundColor(light?Color.WHITE:0xff202226);
  TextView heading=label("Private tabs · "+tabs.size(),18,light?Color.DKGRAY:Color.WHITE);heading.setMinHeight(bars.dp(48));heading.setOnClickListener(v->{dialog.dismiss();normal();});TabPanel.modeSwipe(heading,false,()->{dialog.dismiss();normal();});body.addView(heading);
  GridLayout grid=new GridLayout(this);grid.setColumnCount(2);
  for(WebView tab:tabs){
   Button tile=key("private","Private tab "+(tabs.indexOf(tab)+1),tab==page,()->{dialog.dismiss();show(tab);});
   tile.setOnLongClickListener(v->{dialog.dismiss();if(tab==page)close();else{tabs.remove(tab);tab.destroy();show(page);}manager();return true;});
   grid.addView(tile,new ViewGroup.LayoutParams(bars.dp(125),bars.dp(92)));
  }
  ScrollView scroll=new ScrollView(this);scroll.addView(grid);body.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  Button normal=new Button(this);normal.setText("Normal tabs");normal.setOnClickListener(v->{dialog.dismiss();normal();});body.addView(normal);
  Button add=new Button(this);add.setText("+ New private tab");add.setOnClickListener(v->{dialog.dismiss();addTab();});body.addView(add);
  if(!tabs.isEmpty()){Button clear=new Button(this);clear.setText("Close all private tabs");clear.setOnClickListener(v->new android.app.AlertDialog.Builder(this)
   .setTitle("Close "+tabs.size()+" private tabs?").setNegativeButton("Cancel",null).setPositiveButton("Close all",(x,i)->{dialog.dismiss();empty();}).show());body.addView(clear);}
  Browser.applySystemBarInsets(body);dialog.setContentView(body);dialog.show();dialog.getWindow().setLayout(-1,-1);
 }
 public void onBackPressed(){if(entry.hasFocus()){entry.clearFocus();return;}if(page!=null&&page.canGoBack())page.goBack();else exitPrivate();}
 protected void onResume(){super.onResume();if(page!=null)page.onResume();}
 protected void onPause(){if(page!=null)page.onPause();super.onPause();}
 protected void onDestroy(){
  if(container==null){super.onDestroy();return;}container.removeAllViews();if(page!=null)page.clearCache(true);
  for(WebView v:tabs){v.stopLoading();v.clearHistory();v.destroy();}
  CookieManager.getInstance().removeAllCookies(null);WebStorage.getInstance().deleteAllData();
  super.onDestroy();
 }
}
