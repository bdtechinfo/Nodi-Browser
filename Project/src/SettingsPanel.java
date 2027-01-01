package io.nodi.browser;
import android.animation.*;
import android.app.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.*;
import java.util.*;
import static io.nodi.browser.Transfers.prefs;

final class SettingsPanel {
 final Browser b;
 boolean hasSelfUpdater(){return UpdateJob.available(b);}
 String appVersion(){
  try{
   String name=b.getPackageManager().getPackageInfo(b.getPackageName(),0).versionName;
   return name==null?"":name;
  }catch(android.content.pm.PackageManager.NameNotFoundException ignored){return "";}
 }
 final LinearLayout body;
 final ScrollView sc;
 final Dialog dialog;
 final Button[] tabs=new Button[2];
 final int[] offset=new int[2];
 LinearLayout group;
 int tint,index=-1;
 static final int LAVENDER=0xffcbbefd,SKY=0xffabcfff,AMBER=0xffffcc97;
 int dp(int n){return b.dp(n);}
 SettingsPanel(Browser owner,boolean downloads){
  b=owner;
  dialog=new Dialog(b,b.panelTheme());
  LinearLayout root=b.box(false);root.setBackgroundColor(b.base);
  LinearLayout head=b.box(true);head.setPadding(dp(6),dp(4),dp(12),dp(4));
  head.addView(b.glyph("back",tr("Back"),dialog::dismiss));
  TextView title=b.label(tr("Settings"),22,b.ink);title.setTypeface(Typeface.create("sans-serif-medium",0));b.cell(head,title);
  TextView version=b.label("NODI  "+appVersion(),12,b.muted);version.setLetterSpacing(.08f);if(!b.largeText())head.addView(version);root.addView(head);
  LinearLayout segment=b.box(true);segment.setBackground(b.bg(0xff17191d,15));segment.setPadding(dp(2),0,dp(2),0);
  LinearLayout.LayoutParams margin=new LinearLayout.LayoutParams(-1,-2);margin.setMargins(dp(16),dp(2),dp(16),dp(2));
  root.addView(segment,margin);
  for(int n=0;n<2;n++){
   final int k=n;
   Button tab=b.btn(tr(n==0?"Browser":"Downloads"),()->select(k));
   tab.setMinHeight(dp(38));tabs[n]=tab;b.cell(segment,tab);
  }
  sc=new ScrollView(b);sc.setVerticalScrollBarEnabled(false);body=b.box(false);
  body.setPadding(dp(16),0,dp(16),dp(24));sc.addView(body);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
  dialog.setContentView(root);
  select(downloads?1:0);
  b.openFullPanel(dialog);

 }
 void select(int selected){
  if(selected==index)return;
  if(index>=0)offset[index]=sc.getScrollY();
  index=selected;
  for(int n=0;n<2;n++){
   boolean on=n==index;
   tabs[n].setBackground(b.control(on?0xff394944:Color.TRANSPARENT,12));
   tabs[n].setTextColor(on?b.blue:b.muted);tabs[n].setSelected(on);
  }
  body.removeAllViews();
  if(index==0)browser();else downloads();
  sc.post(()->sc.scrollTo(0,offset[index]));
  body.animate().cancel();if(!dialog.isShowing()||!b.motion()){body.setAlpha(1);body.setTranslationX(0);return;}
  body.setAlpha(.78f);body.setTranslationX(dp(selected==0?-12:12));
  body.animate().alpha(1).translationX(0).setDuration(185).setInterpolator(Browser.SMOOTH_OUT).start();
 }
 String tr(String s){return UiText.local(b,s);}
 void section(String title,int color){
  tint=color;group=ListUi.section(b,body,tr(title),color);
 }
 LinearLayout row(String key,String title,String hint){
  return ListUi.row(b,group,tint,key,tr(title),tr(hint));
 }
 void link(String icon,String title,String hint,Runnable action){
  LinearLayout r=row(icon,title,hint);ImageView end=new ImageView(b);end.setImageDrawable(b.icon("next",17,b.muted));
  r.addView(end,dp(18),dp(18));r.setOnClickListener(v->action.run());
 }
 void choice(String icon,String title,String[] values,int current,Browser.Pick save){
  LinearLayout r=row(icon,title,null);
  String[] display=values.clone();
  for(int i=0;i<display.length;i++)display[i]=tr(display[i]);
  TextView value=b.label(display[current>=0&&current<display.length?current:0],12,b.blue);value.setMaxWidth(dp(134));value.setPadding(dp(6),dp(4),0,dp(4));
  value.setCompoundDrawables(null,null,b.icon("next",14,b.muted),null);value.setCompoundDrawablePadding(dp(4));if(b.largeText())ListUi.text(r).addView(value);else r.addView(value);
  r.setOnClickListener(v->ListUi.pick(b,tr(title),icon,display,Arrays.asList(display).indexOf(value.getText().toString()),pos->{
   save.run(pos);value.setText(display[pos]);
  }));
 }
 void toggle(String icon,String label,String hint,String key,boolean fallback){
  LinearLayout r=row(icon,label,hint);
  attachKnob(b,r,key,tr(label),hint==null?null:tr(hint),prefs.getBoolean(key,fallback),on->{
   prefs.edit().putBoolean(key,on).apply();
   if(key.equals("reduce")){
    if(on)for(int i=0;i<b.frame.getChildCount();i++)if(b.frame.getChildAt(i) instanceof Horizon)((Horizon)b.frame.getChildAt(i)).finish();
    for(android.webkit.WebView w:b.tabs)if(b.safe(w.getUrl()))w.evaluateJavascript(b.modeScript(),null);
   }
   if(key.equals("fill")){
    android.view.autofill.AutofillManager manager=b.getSystemService(android.view.autofill.AutofillManager.class);
    if(!on&&manager!=null)manager.cancel();
    for(android.webkit.WebView w:b.tabs){
     w.getSettings().setSaveFormData(on);
     w.setImportantForAutofill(on?View.IMPORTANT_FOR_AUTOFILL_YES:View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
    }
   }
   if(key.equals("fastBack"))for(android.webkit.WebView w:b.tabs){
    if(!PageCache.configure(w.getSettings(),on)){b.toast("WebView could not apply this change");break;}
   }
   if(key.equals("autobar"))b.toolbar(true);
   if(key.equals("images"))for(android.webkit.WebView w:b.tabs)w.getSettings().setLoadsImagesAutomatically(on);
   if(key.equals("block")){
    for(android.webkit.WebView w:b.tabs){
     FilteredClient fc=(FilteredClient)w.getWebViewClient();
     fc.enabled=on;fc.syncDocumentStart(w);
    }
    if(b.web!=null&&b.safe(b.url(b.web)))b.web.reload();
   }
   if(key.equals("downloadControls")&&!on)b.getSystemService(android.app.NotificationManager.class).cancel(Transfers.PAUSED_NOTICE);
   if((key.equals("notify")||key.equals("downloadControls"))&&on&&android.os.Build.VERSION.SDK_INT>=33&&b.checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0)
    b.requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},3);
   if(key.equals("updates")){UpdateJob.schedule(b);if(on)UpdateJob.permission(b,true);}
  });
 }
 interface ToggleListener {void onChanged(boolean on);}
 static Knob attachKnob(Browser b,LinearLayout r,String tag,String label,String hint,boolean initial,ToggleListener listener){
  Knob knob=new Knob(b,initial);
  knob.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
  r.addView(knob,b.dp(42),b.dp(25));
  if(tag!=null)r.setTag(tag);
  r.setContentDescription(label+(hint==null?"":", "+hint));
  r.setAccessibilityDelegate(new View.AccessibilityDelegate(){
   public void onInitializeAccessibilityNodeInfo(View v,AccessibilityNodeInfo info){
    super.onInitializeAccessibilityNodeInfo(v,info);
    info.setClassName("android.widget.Switch");
    info.setCheckable(true);
    info.setChecked(knob.on);
   }
  });
  r.setOnClickListener(v->{
   boolean next=!knob.on;
   knob.set(next);
   v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
   if(listener!=null)listener.onChanged(next);
  });
  return knob;
 }
 static final class Knob extends View {
  final Browser b;
  boolean on;float pos;ValueAnimator animator;
  final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
  Knob(Browser owner,boolean start){super(owner);b=owner;on=start;pos=on?1:0;}
  int dp(int n){return b.dp(n);}
  void set(boolean checked){
   on=checked;if(animator!=null)animator.cancel();
   if(!b.motion()){pos=on?1:0;invalidate();return;}
   animator=ValueAnimator.ofFloat(pos,on?1:0);animator.setDuration(175);
   animator.addUpdateListener(a->{pos=(float)a.getAnimatedValue();invalidate();});animator.start();
  }
  protected void onDetachedFromWindow(){
   if(animator!=null){animator.cancel();animator=null;}
   super.onDetachedFromWindow();
  }
  protected void onDraw(Canvas c){
   float h=getHeight(),w=getWidth(),mid=h/2,x=mid+pos*(w-h);
   paint.setStyle(Paint.Style.FILL);paint.setColor((Integer)ArgbEvaluatorHolder.A.evaluate(pos,0xff5c6069,b.blue));
   c.drawRoundRect(0,0,w,h,mid,mid,paint);
   paint.setColor((Integer)ArgbEvaluatorHolder.A.evaluate(pos,0xffe6e8ed,b.light?Color.WHITE:0xff183e33));
   c.drawCircle(x,mid,mid-dp(3),paint);
   paint.setStrokeWidth(dp(2));paint.setStrokeCap(Paint.Cap.ROUND);paint.setColor(pos>.5?b.blue:0xff686d75);
   if(pos>.5){c.drawLine(x-dp(4),mid,x-dp(1),mid+dp(3),paint);c.drawLine(x-dp(1),mid+dp(3),x+dp(4),mid-dp(3),paint);}
   else c.drawLine(x-dp(3),mid,x+dp(3),mid,paint);
  }
 }
 static final class ArgbEvaluatorHolder {static final ArgbEvaluator A=new ArgbEvaluator();}
 void browser(){
  section("BROWSING",b.blue);
  link("home","Default browser","Choose in Android settings",b::defaultBrowser);
  if(PageCache.supported())toggle("history","Fast back & forward","Keep eligible pages in memory","fastBack",true);
  choice("tabs","Tab limit",TabSession.LIMITS,(TabSession.limit()-10)/5,
    i->prefs.edit().putInt("tabLimit",Integer.parseInt(TabSession.LIMITS[i])).apply());
  choice("tabs","Tab restore window",TabSession.OPTIONS,TabSession.choice(),TabSession::set);
  toggle("image","Load page images",null,"images",true);
  choice("search","Search engine",new String[]{"Google","DuckDuckGo","Bing"},prefs.getInt("engine",0),i->prefs.edit().putInt("engine",i).apply());
  section("APPEARANCE",LAVENDER);
  choice("moon","Display mode",new String[]{"System default","Light","Dark","AMOLED"},b.displayMode,i->b.changeMode(i,sc.getScrollY()));
  choice("image","Website appearance",new String[]{"Follow app","Light","Dark"},Math.max(0,Math.min(2,prefs.getInt("websiteMode",0))),i->{
   prefs.edit().putInt("websiteMode",i).apply();b.toast(tr("Applies to new tabs on supported sites"));
  });
  choice("moon","Home theme",new String[]{"Graphite","Smoky lilac","Warm stone","Midnight","Tidal mint","Harbor slate"},prefs.getInt("theme",0),i->{
   prefs.edit().putInt("theme",i).apply();
   b.syncUnifiedBackdrop(b.url(b.web).isEmpty()||b.homeOverlay.contains(b.web));
   if(b.url(b.web).isEmpty()||b.homeOverlay.contains(b.web))b.select(b.web);
  });
  choice("text","Page text size",new String[]{"85%","100%","115%","130%"},(prefs.getInt("zoom",100)-85)/15,i->{
   prefs.edit().putInt("zoom",85+i*15).apply();for(android.webkit.WebView w:b.tabs)w.getSettings().setTextZoom(85+i*15);
  });
  toggle("speed","Reduce motion","Minimize browser animations","reduce",false);
  toggle("menu","Auto-hide bottom bar",null,"autobar",true);
  section("PRIVACY & DATA",SKY);
  link("tabs","Browsing controls","Navigation, tabs, history and bookmarks",()->{
   String[] keys={"flowNavigation","flowTabs","flowHistory","flowBooks"},names={"Navigation","Tab layout","History and queries","Bookmark folders"};
   for(int i=0;i<names.length;i++)names[i]+=prefs.getBoolean(keys[i],true)?" · On":" · Off";
   b.choose("Browsing controls",names,i->{prefs.edit().putBoolean(keys[i],!prefs.getBoolean(keys[i],true)).apply();b.flow.sync();});
  });
  toggle("history","Save browsing history","Record new visits and recently closed pages","saveHistory",true);
  toggle("shield","Ad & tracker filter",java.text.NumberFormat.getIntegerInstance().format(HostRules.activeRuleCount())+" active host rules","block",true);
  Runnable refreshBrowserTab=()->{int y=sc.getScrollY();body.removeAllViews();browser();sc.post(()->sc.scrollTo(0,y));};
  link("bolt","Nodi Ad Shield dashboard","Per-site pause, strict mode, pop-ups & live updates",()->new AdShieldPanel(b,refreshBrowserTab));
  link("wifi","VPN, Proxy & DNS Shield","Kill-Switch, SOCKS5/HTTP proxy & AdGuard Private DNS",()->new VpnPanel(b,refreshBrowserTab));
  link("vpn","System VPN settings","Open Android network settings",()->{
   try{b.startActivity(new android.content.Intent(android.provider.Settings.ACTION_VPN_SETTINGS));}
   catch(Exception e){
    try{b.startActivity(new android.content.Intent(android.provider.Settings.ACTION_WIRELESS_SETTINGS));}
    catch(Exception ex){b.toast("VPN settings unavailable");}
   }
  });
  toggle("text","Form autofill","Use the Android provider","fill",true);
  link("lock","Passwords & autofill","Android service settings",()->{
   try{
    b.startActivity(new android.content.Intent(android.provider.Settings.ACTION_REQUEST_SET_AUTOFILL_SERVICE,
     android.net.Uri.parse("package:"+b.getPackageName())));
   }catch(Exception first){
    try{b.startActivity(new android.content.Intent("android.settings.AUTOFILL_SETTINGS"));}
    catch(Exception second){
     try{b.startActivity(new android.content.Intent(android.provider.Settings.ACTION_SETTINGS));}
     catch(Exception third){b.toast("Autofill settings unavailable");}
    }
   }
  });
  int bmCount=b.extras.savedBookmarkCount();
  link("book","Bookmark backup",(bmCount>0?(bmCount+" saved • "):"")+"Import or export JSON & HTML",()->b.extras.backups(refreshBrowserTab));
  link("history","Delete history by time","Last 7, 15, 30 days or all history",this::clearHistoryByRange);
  link("trash","Clear browsing data","Cookies, site storage, history & cache",b::clear);
  link("file","Privacy policy & user guide","How Nodi protects your data & how to use",()->{
   dialog.dismiss();
   b.openInNewTab(CloudAccount.PRIVACY_URL);
  });
  section("ACCOUNT & CLOUD",LAVENDER);
  link("shield",CloudAccount.signedIn(b)?CloudAccount.email(b):"Sign in or create account",
   CloudAccount.signedIn(b)?CloudAccount.lastBackupText(b):"Back up bookmarks, history & settings",
   ()->CloudAccount.open(b,()->{int cur=index;if(cur>=0)offset[cur]=sc.getScrollY();index=-1;select(cur);}));
  if(hasSelfUpdater()){
   section("UPDATES",AMBER);
   toggle("bell","Automatic update checks","Check GitHub releases in background","updates",true);
   link("download","Check for updates","GitHub releases · v"+appVersion(),()->UpdateJob.check(b));
   String ready=UpdateJob.readyVersion(b);
   if(!ready.isEmpty())
    link("tick","Install downloaded update","Nodi Browser "+ready,()->UpdateJob.install(b));
  }
  TextView info=b.label("Nodi "+appVersion()+"   •   QR by ZXing (Apache 2.0)",12,b.muted);info.setGravity(Gravity.CENTER);info.setPadding(0,dp(20),0,0);body.addView(info);
 }
 void downloads(){
  section("VIDEO PLAYER",b.blue);
  toggle("download","Direct downloads from other apps","Allow NodiDM video links","externalDownloads",false);
  choice("play","Download button",new String[]{"Auto-hide · 3s","Always show","Hidden"},prefs.getInt("player_mode",1),i->{
   prefs.edit().putInt("player_mode",i).apply();
   for(android.webkit.WebView w:b.tabs){
    FramePlayer.broadcastMode(b,w);
    if(b.safe(w.getUrl()))w.evaluateJavascript(b.modeScript(),null);
   }
  });
  String[] formats={"Ask every time","Original files (.zip)","Single video (.ts)"};
  for(int i=0;i<formats.length;i++)formats[i]=tr(formats[i]);
  LinearLayout formatRow=row("file","HLS format",null);
  TextView formatValue=b.label(formats[Browser.option("hls_choice",0,3)],12,b.blue);
  formatValue.setMaxWidth(dp(145));formatValue.setCompoundDrawables(null,null,b.icon("next",14,b.muted),null);
  formatValue.setCompoundDrawablePadding(dp(4));if(b.largeText())ListUi.text(formatRow).addView(formatValue);else formatRow.addView(formatValue);
  formatRow.setOnClickListener(v->new HlsPicker(b,Browser.option("hls_choice",0,3),i->{
   prefs.edit().putInt("hls_choice",i).apply();formatValue.setText(formats[i]);
  }));
  section("FILES & QUEUE",SKY);
  String[] folders={"Nodi","Nodi/Media","Nodi/Work"};
  choice("folder","Save folder",folders,Math.max(0,Arrays.asList(folders).indexOf(prefs.getString("folder","Nodi"))),i->prefs.edit().putString("folder",folders[i]).apply());
  choice("download","Parallel downloads",new String[]{"1","2","3","4","5"},prefs.getInt("limit",3)-1,i->prefs.edit().putInt("limit",i+1).apply());
  int[] rates={0,128,256,512,1024,2048,4096};
  choice("speed","Speed per file",new String[]{"Unlimited","128 KB/s","256 KB/s","512 KB/s","1 MB/s","2 MB/s","4 MB/s"},Math.max(0,Arrays.binarySearch(rates,prefs.getInt("speedKB",0))),i->prefs.edit().putInt("speedKB",rates[i]).apply());
  toggle("bell","Completion notification",null,"notify",true);
  section("BACKGROUND DOWNLOADS",SKY);
  toggle("download","Continue in background","Pause when leaving the browser if off","backgroundDownloads",true);
  toggle("pause","Ask before exiting","Choose whether to pause active downloads","askDownloadExit",true);
  toggle("refresh","Resume on launch","Only interrupted downloads, not manual pauses","resumeInterrupted",true);
  toggle("bell","Notification controls","Pause or resume all downloads","downloadControls",true);
  section("NETWORK & POWER",AMBER);
  toggle("refresh","Auto reconnect","Retry interrupted transfers","reconnect",true);
  toggle("wifi","Wi-Fi only",null,"wifi",false);
  toggle("bolt","Only when charging",null,"charging",false);
 }

 private void clearHistoryByRange(){
  String[] opts={tr("Last 7 days"),tr("Last 15 days"),tr("Last 30 days"),tr("All history")};
  long[] days={7L,15L,30L,0L};
  b.choose(tr("Delete browsing history"),opts,i->{
   String raw=prefs.getString("history","");
   if(raw.isEmpty()){b.toast("History is already empty");return;}
   ArrayList<String> list=new ArrayList<>(Arrays.asList(raw.split("\n")));
   list.remove("");
   android.content.SharedPreferences.Editor ed=prefs.edit();
   int removed=0;
   if(days[i]==0L){
    removed=list.size();
    for(String u:list)LibraryInfo.forget(ed,"history",u);
    ed.remove("history").remove("visits1");
   }else{
    long cutoff=System.currentTimeMillis()-(days[i]*86400000L);
    ArrayList<String> keep=new ArrayList<>();
    for(String u:list){
     long t=prefs.getLong("visit:"+u,0L);
     if(t>=cutoff||t==0L){LibraryInfo.forget(ed,"history",u);removed++;}
     else keep.add(u);
    }
    list.removeAll(keep);VisitLog.forget(ed,new java.util.HashSet<>(list));
    if(keep.isEmpty())ed.remove("history");
    else ed.putString("history",String.join("\n",keep));
   }
   ed.apply();
   if(b.urlSuggestions!=null)b.urlSuggestions.hide();
   b.toast(removed==0?"No history in selected range":("Deleted "+removed+" history item"+(removed==1?"":"s")));
  });
 }
}
