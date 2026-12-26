package io.nodi.browser;
import android.app.Dialog;
import android.graphics.Typeface;
import android.net.Uri;
import android.view.*;
import android.webkit.WebView;
import android.widget.*;
import java.text.NumberFormat;
import java.util.Locale;
import static io.nodi.browser.Transfers.prefs;

final class AdShieldPanel {
 final Browser b;
 final Dialog dialog;
 final ScrollView sc;
 final LinearLayout body;
 final Runnable onReturn;
 boolean firstRender=true;

 AdShieldPanel(Browser owner){this(owner,null);}
 AdShieldPanel(Browser owner,Runnable backAction){
  b=owner;onReturn=backAction;
  HostRules.ensureLoaded(b);
  dialog=new Dialog(b,android.R.style.Theme_Material_NoActionBar);
  dialog.setOnCancelListener(d->{if(onReturn!=null)onReturn.run();});
  LinearLayout root=b.box(false);root.setBackgroundColor(b.base);
  LinearLayout head=b.box(true);head.setPadding(b.dp(6),b.dp(4),b.dp(12),b.dp(4));
  head.addView(b.glyph("back",tr("Back"),()->{dialog.dismiss();if(onReturn!=null)onReturn.run();}));
  TextView title=b.label(tr("Nodi Ad Shield"),21,b.ink);
  title.setTypeface(Typeface.create("sans-serif-medium",0));
  b.cell(head,title);root.addView(head);
  sc=new ScrollView(b);sc.setVerticalScrollBarEnabled(false);
  body=b.box(false);body.setPadding(b.dp(16),0,b.dp(16),b.dp(28));
  sc.addView(body);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
  dialog.setContentView(root);
  Window w=dialog.getWindow();w.setStatusBarColor(b.base);w.setNavigationBarColor(b.base);
  w.setWindowAnimations(b.panelAnimStyle());
  render();
  b.openFullPanel(dialog);
 }

 String tr(String s){return UiText.local(b,s);}

 void render(){
  final int savedScroll=sc.getScrollY();
  body.removeAllViews();
  boolean enabled=prefs.getBoolean("block",true);
  boolean aggressive=prefs.getBoolean("blockAggressive",true);
  boolean popups=prefs.getBoolean("blockPopups",true);
  FilteredClient client=(FilteredClient)b.web.getWebViewClient();
  int tabCount=client!=null?client.count.get():0;
  long total=HostRules.totalBlocked.get();
  NumberFormat nf=NumberFormat.getIntegerInstance(Locale.US);

  // Frosted Glass Hero Stats Card
  LinearLayout hero=b.box(false);
  android.graphics.drawable.GradientDrawable glass=new android.graphics.drawable.GradientDrawable(
   android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
   enabled?new int[]{0xee1c3730,0xee162629}:new int[]{0xee2e272b,0xee23252a});
  glass.setCornerRadius(b.dp(20));
  glass.setStroke(Math.max(1,b.dp(1)),enabled?0x486df2ce:0x2fffffff);
  hero.setBackground(glass);
  hero.setPadding(b.dp(16),b.dp(16),b.dp(16),b.dp(16));
  LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(-1,-2);
  hp.topMargin=b.dp(10);
  body.addView(hero,hp);

  TextView badge=b.label(enabled?"PREMIUM SHIELD ACTIVE":"SHIELD PAUSED",11,enabled?b.blue:0xffffbca9);
  badge.setLetterSpacing(.09f);badge.setPadding(0,0,0,b.dp(4));
  badge.setTypeface(Typeface.create("sans-serif-medium",0));
  hero.addView(badge);

  TextView bigStats=b.label(nf.format(tabCount)+" blocked in this tab  •  "+nf.format(total)+" total",18,b.ink);
  bigStats.setPadding(0,0,0,b.dp(4));
  bigStats.setTypeface(Typeface.create("sans-serif-medium",0));
  hero.addView(bigStats);

  TextView ruleInfo=b.label(nf.format(HostRules.activeRuleCount())+" official filter rules (AdGuard Mobile, EasyList, EasyPrivacy, Peter Lowe)",12,b.muted);
  ruleInfo.setPadding(0,0,0,0);
  hero.addView(ruleInfo);

  // Section 1: Protection Controls
  LinearLayout prot=ListUi.section(b,body,tr("PROTECTION"),b.blue);

  LinearLayout masterRow=ListUi.row(b,prot,b.blue,"shield",tr("Ad & tracker shield"),
   enabled?tr("Blocking banners, video ads & trackers"):tr("Protection is currently off"));
  addStatePill(masterRow,enabled?"ON":"OFF",enabled);
  masterRow.setOnClickListener(v->{
   boolean next=!enabled;
   prefs.edit().putBoolean("block",next).apply();
   for(WebView tab:b.tabs){
    FilteredClient fc=(FilteredClient)tab.getWebViewClient();
    fc.enabled=next;fc.syncDocumentStart(tab);
   }
   if(b.safe(b.url(b.web)))b.web.reload();
   render();
  });

  String currentUrl=b.url(b.web);
  String host=b.safe(currentUrl)?HostRules.normalizeHost(Uri.parse(currentUrl).getHost()):"";
  if(host.startsWith("www."))host=host.substring(4);
  if(!host.isEmpty()){
   boolean allowed=HostRules.isSiteAllowed(host);
   final String siteHost=host;
   LinearLayout siteRow=ListUi.row(b,prot,SettingsPanel.AMBER,"home",
    allowed?("Protection paused on "+siteHost):("Pause shield on "+siteHost),
    allowed?"Tap to resume ad blocking on this site":"Allow ads only on this website if layout breaks");
   addStatePill(siteRow,allowed?"ALLOWED":"FILTERED",!allowed);
   siteRow.setOnClickListener(v->{
    HostRules.setSiteAllowed(siteHost,!allowed);
    for(WebView tab:b.tabs)((FilteredClient)tab.getWebViewClient()).syncDocumentStart(tab);
    if(b.safe(b.url(b.web)))b.web.reload();
    render();
   });
  }

  LinearLayout modeRow=ListUi.row(b,prot,SettingsPanel.LAVENDER,"bolt",tr("Filtering mode"),
   aggressive?"Aggressive (Ads + Trackers + YouTube Ad-Skip + Popunders)":"Standard (Balanced Ads & Trackers)");
  addStatePill(modeRow,aggressive?"STRICT":"STANDARD",aggressive);
  modeRow.setOnClickListener(v->{
   prefs.edit().putBoolean("blockAggressive",!aggressive).apply();
   for(WebView tab:b.tabs)((FilteredClient)tab.getWebViewClient()).syncDocumentStart(tab);
   if(b.safe(b.url(b.web)))b.web.reload();
   render();
  });

  LinearLayout popRow=ListUi.row(b,prot,SettingsPanel.SKY,"close",tr("Block pop-up & redirect tabs"),
   "Prevent script-triggered ad windows and popunders");
  addStatePill(popRow,popups?"ON":"OFF",popups);
  popRow.setOnClickListener(v->{
   prefs.edit().putBoolean("blockPopups",!popups).apply();
   for(WebView tab:b.tabs)((FilteredClient)tab.getWebViewClient()).syncDocumentStart(tab);
   render();
  });

  // Section 2: Filter Database & Network Shield
  LinearLayout db=ListUi.section(b,body,tr("FILTER LISTS & VPN"),SettingsPanel.SKY);
  long updatedAt=prefs.getLong("adblockUpdatedAt",0L);
  String sub=updatedAt>0?("Active rules: "+nf.format(HostRules.activeRuleCount())+" • Synced")
   :("Built-in rules: "+nf.format(HostRules.activeRuleCount())+" • Tap to check live updates");
  LinearLayout updRow=ListUi.row(b,db,b.blue,"refresh",tr("Update official filter lists"),sub);
  ListUi.end(b,updRow,"next",b.muted);
  updRow.setOnClickListener(v->{
   b.toast("Checking official filter servers…");
   HostRules.updateLiveFilters(b,(ok,rules,msg)->b.runOnUiThread(()->{
    b.toast(msg);
    if(dialog.isShowing())render();
   }));
  });

  NetworkShield.Status net=NetworkShield.inspect(b);
  String vpnHint=net.vpnActive?"System VPN active"+(net.proxyEnabled?" • Proxy ON":"")
   :(net.proxyEnabled?("Proxy active: "+net.proxySpec):"Configure VPN Kill-Switch, SOCKS5/HTTP Proxy & Private DNS");
  LinearLayout vpnRow=ListUi.row(b,db,SettingsPanel.LAVENDER,"wifi",tr("VPN, Proxy & DNS Shield"),vpnHint);
  ListUi.end(b,vpnRow,"next",b.muted);
  vpnRow.setOnClickListener(v->new VpnPanel(b,()->new AdShieldPanel(b,onReturn)));
  animateSections(savedScroll);
 }

 void animateSections(int savedScroll){
  if(firstRender){
   firstRender=false;
   if(b.motion()){
    for(int i=0;i<body.getChildCount();i++){
     View child=body.getChildAt(i);
     child.setAlpha(0f);child.setTranslationY(b.dp(10));
     child.animate().alpha(1f).translationY(0f).setDuration(210).setStartDelay(Math.min(i*32L,130L)).setInterpolator(Browser.SMOOTH_OUT).start();
    }
   }
  }else{
   sc.post(()->sc.scrollTo(0,savedScroll));
   if(b.motion()){
    body.setAlpha(.84f);
    body.animate().alpha(1f).setDuration(140).setInterpolator(Browser.SMOOTH_OUT).start();
   }
  }
 }

 void addStatePill(LinearLayout row,String text,boolean active){
  TextView pill=b.label(text,11,active?0xff102e29:b.muted);
  pill.setTypeface(Typeface.create("sans-serif-medium",0));
  pill.setPadding(b.dp(10),b.dp(4),b.dp(10),b.dp(4));
  pill.setBackground(b.bg(active?b.blue:0xff353940,10));
  row.addView(pill);
 }
}
