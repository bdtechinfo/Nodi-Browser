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
 private boolean filter;
 protected void onCreate(Bundle state){
  if(!initialized){WebView.setDataDirectorySuffix("private");initialized=true;}
  super.onCreate(state);
  Transfers.init(this);HostRules.ensureLoaded(this);NetworkShield.applySavedProxy(null);
  getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
  filter=getIntent().getBooleanExtra("filter",true);
  CookieManager.getInstance().setAcceptCookie(false);
  CookieManager.getInstance().removeAllCookies(null);
  WebStorage.getInstance().deleteAllData();
  LinearLayout root=new LinearLayout(this);root.setOrientation(1);
  android.graphics.drawable.GradientDrawable privBg=new android.graphics.drawable.GradientDrawable(
   android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
   new int[]{0xff1b1926,0xff262238,0xff181622});
  root.setBackground(privBg);
  getWindow().setStatusBarColor(0xff1b1926);getWindow().setNavigationBarColor(0xff181622);
  bars=new BrowserBars(this,true,this::navigate,()->{
   if(page.getUrl()!=null&&page.getUrl().startsWith("https://"))page.reload();
   else entry.requestFocus();
  });
  entry=bars.entry;root.addView(bars.top);
  container=new FrameLayout(this);root.addView(container,new LinearLayout.LayoutParams(-1,0,1));
  welcome=landing();
  Button[] buttons={key("back","Back",this::onBackPressed),key("plus","New",this::addTab),
   closeTab=key("close","Close",this::close),key("go","Exit",this::finish)};
  for(Button b:buttons)bars.nav.addView(b,new LinearLayout.LayoutParams(0,-2,1));
  bars.attachNav(root);root.setFocusableInTouchMode(true);root.requestFocus();setContentView(root);addTab();
 }
 private Button key(String icon,String name,Runnable run){
  Button b=new Button(this);b.setAllCaps(false);b.setText(name);b.setTextSize(12);b.setTextColor(bars.accent);
  b.setStateListAnimator(null);b.setBackground(bars.navSurface(false));b.setMinWidth(0);b.setMinimumWidth(0);
  b.setPadding(0,bars.dp(6),0,bars.dp(6));b.setCompoundDrawables(null,bars.icon(icon,19,bars.accent),null,null);
  b.setCompoundDrawablePadding(bars.dp(3));b.setOnClickListener(v->run.run());return b;
 }
 private TextView label(String text,int size,int color){
  TextView t=new TextView(this);t.setText(text);t.setTextSize(size);t.setTextColor(color);return t;
 }
 private View landing(){
  ScrollView sc=new ScrollView(this);sc.setBackgroundColor(Color.TRANSPARENT);sc.setFillViewport(true);
  LinearLayout body=new LinearLayout(this);body.setOrientation(1);body.setGravity(Gravity.CENTER);
  int pad=bars.dp(16);body.setPadding(pad,pad,pad,pad);sc.addView(body);
  ImageView mark=new ImageView(this);mark.setImageDrawable(bars.icon("private",32,bars.accent));
  mark.setPadding(pad,pad,pad,pad);mark.setBackground(bars.bg(0xff49435f,22));body.addView(mark,bars.dp(64),bars.dp(64));
  TextView heading=label("Private session",23,0xfff2f4f6);heading.setPadding(0,pad,0,pad);body.addView(heading);
  LinearLayout group=new LinearLayout(this);group.setOrientation(1);group.setBackground(bars.bg(bars.panel,18));body.addView(group,-1,-2);
  String[][] items={{"history","History","Visits stay out of your saved history."},{"shield","Cookies & autofill","Both are off in private tabs."},{"download","Downloads","File downloads are disabled."}};
  for(String[] item:items){
   if(group.getChildCount()>0){
    View line=new View(this);line.setBackgroundColor(0xff49435f);
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,1);lp.setMargins(bars.dp(56),0,pad,0);group.addView(line,lp);
   }
   LinearLayout row=bars.row();row.setPadding(bars.dp(12),bars.dp(11),bars.dp(12),bars.dp(11));
   ImageView image=new ImageView(this);image.setImageDrawable(bars.icon(item[0],18,bars.accent));
   image.setBackground(bars.bg(0xff49435f,11));int inset=bars.dp(7);image.setPadding(inset,inset,inset,inset);row.addView(image,bars.dp(32),bars.dp(32));
   LinearLayout text=new LinearLayout(this);text.setOrientation(1);text.setPadding(bars.dp(12),0,0,0);
   text.addView(label(item[1],15,0xfff2f4f6));text.addView(label(item[2],13,0xffc3bfce));
   row.addView(text,new LinearLayout.LayoutParams(0,-2,1));group.addView(row);
  }
  TextView note=label("Sites and networks can still see your activity. Exit closes all private tabs.",13,0xffc3bfce);
  note.setGravity(Gravity.CENTER);note.setPadding(pad,pad,pad,0);body.addView(note);return sc;
 }
 private void navigate(){
  String s=entry.getText().toString().trim();if(s.isEmpty())return;
  if(!s.startsWith("https://"))s=s.contains(".")&&!s.contains(" ")&&!s.contains(":")?"https://"+s:"https://duckduckgo.com/?q="+Uri.encode(s);
  getSystemService(InputMethodManager.class).hideSoftInputFromWindow(entry.getWindowToken(),0);
  entry.clearFocus();welcome.setVisibility(View.GONE);entry.setText(s);entry.setSelection(0);page.loadUrl(s);
 }
 private void addTab(){
  WebView v=new WebView(this);tabs.add(v);
  v.setSaveEnabled(false);v.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
  WebSettings s=v.getSettings();s.setAllowFileAccess(false);s.setAllowContentAccess(false);
  s.setCacheMode(WebSettings.LOAD_NO_CACHE);s.setDomStorageEnabled(false);s.setJavaScriptEnabled(true);
  s.setGeolocationEnabled(false);s.setSupportMultipleWindows(false);
  v.setWebViewClient(new FilteredClient(filter){
   public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){return !"https".equals(r.getUrl().getScheme());}
   public void onPageStarted(WebView w,String u,android.graphics.Bitmap icon){
    lastPageUrl=u==null?"":u;injectCosmeticFallback(w,u);
    if(w!=page)return;
    boolean site=u.startsWith("https://");welcome.setVisibility(site?View.GONE:View.VISIBLE);
    if(!entry.hasFocus()){entry.setText(site?u:"");entry.setSelection(0);}}
   public void onPageFinished(WebView w,String u){lastPageUrl=u==null?"":u;injectCosmeticFallback(w,u);}
  });
  FilteredClient.attachDocumentStartShield(v);
  v.setDownloadListener((url,agent,cd,mime,size)->Toast.makeText(this,"Downloads are disabled in private mode",Toast.LENGTH_SHORT).show());
  v.setBackgroundColor(Color.TRANSPARENT);
  v.loadUrl("about:blank");
  show(v);
 }
 private void show(WebView w){
  entry.clearFocus();if(page!=null)page.onPause();container.removeAllViews();page=w;container.addView(w);container.addView(welcome);w.onResume();
  String u=w.getUrl();welcome.setVisibility(u!=null&&u.startsWith("https://")?View.GONE:View.VISIBLE);entry.setText(u!=null&&u.startsWith("https://")?u:"");closeTab.setText("Close ("+tabs.size()+")");
 }
 private void close(){
  if(tabs.size()==1){finish();return;}
  WebView old=page;tabs.remove(old);show(tabs.get(tabs.size()-1));old.destroy();
 }
 public void onBackPressed(){if(page.canGoBack())page.goBack();else close();}
 protected void onResume(){super.onResume();if(page!=null)page.onResume();}
 protected void onPause(){if(page!=null)page.onPause();super.onPause();}
 protected void onDestroy(){
  container.removeAllViews();page.clearCache(true);
  for(WebView v:tabs){v.stopLoading();v.clearHistory();v.destroy();}
  CookieManager.getInstance().removeAllCookies(null);WebStorage.getInstance().deleteAllData();
  super.onDestroy();
 }
}
