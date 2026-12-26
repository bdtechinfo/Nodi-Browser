package io.nodi.browser;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.graphics.Typeface;
import android.provider.Settings;
import android.text.InputType;
import android.view.*;
import android.webkit.WebView;
import android.widget.*;
import static io.nodi.browser.Transfers.prefs;

final class VpnPanel {
 final Browser b;
 final Dialog dialog;
 final ScrollView sc;
 final LinearLayout body;
 final Runnable onReturn;
 boolean firstRender=true;
 String ipCheckText="Tap to verify your live exit IP, region & TLS encryption";

 VpnPanel(Browser owner){this(owner,null);}
 VpnPanel(Browser owner,Runnable backAction){
  b=owner;onReturn=backAction;
  dialog=new Dialog(b,android.R.style.Theme_Material_NoActionBar);
  dialog.setOnCancelListener(d->{if(onReturn!=null)onReturn.run();});
  LinearLayout root=b.box(false);root.setBackgroundColor(b.base);
  LinearLayout head=b.box(true);head.setPadding(b.dp(6),b.dp(4),b.dp(12),b.dp(4));
  head.addView(b.glyph("back",tr("Back"),()->{dialog.dismiss();if(onReturn!=null)onReturn.run();}));
  TextView title=b.label(tr("VPN & Network Shield"),21,b.ink);
  title.setTypeface(Typeface.create("sans-serif-medium",0));
  b.cell(head,title);
  head.addView(b.glyph("refresh","Refresh",this::render));
  root.addView(head);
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
  NetworkShield.Status st=NetworkShield.inspect(b);

  // Frosted Glass Live Network & Tunnel Status Banner
  boolean protectedNow=st.vpnActive||st.proxyEnabled||st.privateDnsActive;
  LinearLayout card=b.box(false);
  android.graphics.drawable.GradientDrawable glass=new android.graphics.drawable.GradientDrawable(
   android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
   protectedNow?new int[]{0xee1b3630,0xee16252a}:new int[]{0xee312529,0xee23242a});
  glass.setCornerRadius(b.dp(20));
  glass.setStroke(Math.max(1,b.dp(1)),protectedNow?0x486df2ce:0x36ffbca9);
  card.setBackground(glass);
  card.setPadding(b.dp(16),b.dp(15),b.dp(16),b.dp(15));
  LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2);
  cp.topMargin=b.dp(10);
  body.addView(card,cp);

  String headline=st.vpnActive?("VPN TUNNEL CONNECTED"+(st.interfaceName.isEmpty()?"":" ("+st.interfaceName+")"))
   :(st.proxyEnabled?("BROWSER PROXY TUNNEL ACTIVE")
   :(st.privateDnsActive?"ENCRYPTED PRIVATE DNS ACTIVE":"DIRECT CONNECTION (NO VPN)"));
  TextView tag=b.label(headline,11,protectedNow?b.blue:0xffffbca9);
  tag.setLetterSpacing(.08f);tag.setPadding(0,0,0,b.dp(4));
  tag.setTypeface(Typeface.create("sans-serif-medium",0));
  card.addView(tag);

  String transport=!st.connected?"Offline"
   :(st.vpnActive?"Encrypted VPN Tunnel":(st.wifi?"Wi-Fi Network":st.cellular?"Mobile Data":"Active Network"));
  String dnsStatus=st.privateDnsActive
   ?("Private DNS: "+(st.privateDnsHost.isEmpty()?"Encrypted (Automatic)":st.privateDnsHost))
   :("Standard DNS"+(st.dnsServers.isEmpty()?"":" ("+st.dnsServers+")"));
  TextView details=b.label(transport+"  •  "+dnsStatus,14,b.ink);
  details.setPadding(0,0,0,b.dp(4));
  card.addView(details);

  if(st.killSwitch&&!st.vpnActive){
   TextView warn=b.label("⚠ Browsing and downloads paused. For device-wide protection, enable Android’s Block connections without VPN.",12,0xffffcc97);
   warn.setPadding(0,b.dp(2),0,0);
   card.addView(warn);
  }

  // Section 1: VPN Controls & Kill-Switch
  LinearLayout vpnSec=ListUi.section(b,body,tr("VPN PROTECTION"),b.blue);

  LinearLayout killRow=ListUi.row(b,vpnSec,SettingsPanel.AMBER,"shield",tr("VPN Kill-Switch (Require VPN)"),
   "Immediately block all tabs & downloads if system VPN disconnects");
  addPill(killRow,st.killSwitch?"ON":"OFF",st.killSwitch);
  killRow.setOnClickListener(v->{
   boolean next=!st.killSwitch;
   prefs.edit().putBoolean("vpnOnly",next).apply();
   b.toast(next?"VPN Kill-Switch enabled":"VPN Kill-Switch turned off");
   render();
  });

  LinearLayout sysVpn=ListUi.row(b,vpnSec,b.blue,"wifi",tr("Open Android VPN settings"),
   st.vpnActive?"Manage active VPN profile":"Connect WireGuard, OpenVPN, Proton, Mullvad or 1.1.1.1");
  ListUi.end(b,sysVpn,"next",b.muted);
  sysVpn.setOnClickListener(v->{
   try{b.startActivity(new Intent(Settings.ACTION_VPN_SETTINGS));}
   catch(Exception e){
    try{b.startActivity(new Intent(Settings.ACTION_WIRELESS_SETTINGS));}
    catch(Exception ex){b.toast("VPN settings unavailable");}
   }
  });

  LinearLayout checkIp=ListUi.row(b,vpnSec,SettingsPanel.SKY,"search",tr("Verify exit IP & TLS encryption"),ipCheckText);
  ListUi.end(b,checkIp,"refresh",b.blue);
  checkIp.setOnClickListener(v->{
   ipCheckText="Checking live route via Cloudflare 1.1.1.1 trace…";
   render();
   NetworkShield.verifyExitIp((ok,summary)->{
    ipCheckText=summary;
    if(dialog.isShowing())render();
   });
  });

  // Section 2: In-App Browser Proxy Tunnel (HTTP / SOCKS5)
  LinearLayout proxySec=ListUi.section(b,body,tr("IN-APP PROXY TUNNEL (HTTP / SOCKS5)"),SettingsPanel.LAVENDER);
  if(!NetworkShield.proxySupported()){
   ListUi.row(b,proxySec,b.muted,"link","WebView proxy override unsupported","Update Android System WebView to enable in-app SOCKS5/HTTP routing");
  }else{
   String host=prefs.getString("proxyHost","");
   int port=prefs.getInt("proxyPort",0);
   String scheme=prefs.getString("proxyScheme","http").toUpperCase();
   boolean configured=!host.isEmpty()&&port>0;

   LinearLayout proxyToggle=ListUi.row(b,proxySec,SettingsPanel.LAVENDER,"link",tr("Route browser through proxy"),
    configured?(scheme+" • "+host+":"+port):"Configure a SOCKS5 (e.g. Orbot 127.0.0.1:9050) or HTTP proxy first");
   addPill(proxyToggle,st.proxyEnabled&&configured?"ACTIVE":"OFF",st.proxyEnabled&&configured);
   proxyToggle.setOnClickListener(v->{
    if(!configured){openProxyEditor();return;}
    boolean next=!st.proxyEnabled;
    prefs.edit().putBoolean("proxyOn",next).apply();
    NetworkShield.applySavedProxy(()->{
     b.toast(next?("Proxy tunnel active ("+host+":"+port+")"):"Direct connection restored");
     for(WebView tab:b.tabs)if(b.safe(b.url(tab)))tab.reload();
     if(dialog.isShowing())render();
    });
   });

   LinearLayout editProxy=ListUi.row(b,proxySec,b.blue,"settings",tr("Configure proxy server"),
    configured?("Current: "+scheme+"://"+host+":"+port+" • Tap to edit or test"):"Set HTTP / SOCKS5 host & port");
   ListUi.end(b,editProxy,"next",b.muted);
   editProxy.setOnClickListener(v->openProxyEditor());
  }

  // Section 3: Encrypted Ad-Blocking Private DNS (DoT)
  LinearLayout dnsSec=ListUi.section(b,body,tr("ENCRYPTED PRIVATE DNS (DOT)"),SettingsPanel.SKY);
  for(String[] preset:NetworkShield.DNS_PRESETS){
   final String label=preset[0],hostname=preset[1];
   boolean activeHost=st.privateDnsActive&&hostname.equalsIgnoreCase(st.privateDnsHost);
   LinearLayout r=ListUi.row(b,dnsSec,SettingsPanel.SKY,"shield",label,
    hostname+(activeHost?"  •  Currently Active":"  •  Tap to copy & open Private DNS"));
   if(activeHost)addPill(r,"ACTIVE",true);
   else ListUi.end(b,r,"tabs",b.muted);
   r.setOnClickListener(v->{
    b.getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Private DNS",hostname));
    b.toast("Copied "+hostname+" • Paste into Private DNS");
    try{b.startActivity(new Intent(Settings.ACTION_WIRELESS_SETTINGS));}
    catch(Exception e){
     try{b.startActivity(new Intent(Settings.ACTION_SETTINGS));}catch(Exception ignored){}
    }
   });
  }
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

 void openProxyEditor(){
  LinearLayout form=b.box(false);
  form.setPadding(b.dp(16),b.dp(12),b.dp(16),b.dp(16));
  LinearLayout head=b.box(true);
  b.cell(head,b.label("Configure Proxy Tunnel",19,b.ink));
  form.addView(head);

  final String[] scheme={prefs.getString("proxyScheme","http")};
  LinearLayout typeRow=b.box(true);
  Button httpBtn=b.btn("HTTP / HTTPS",null);
  Button socksBtn=b.btn("SOCKS5 (Tor/SSH)",null);
  Runnable syncType=()->{
   boolean isSocks="socks5".equalsIgnoreCase(scheme[0]);
   httpBtn.setBackground(b.control(isSocks?b.tile:b.blue,12));
   httpBtn.setTextColor(isSocks?b.ink:b.base);
   socksBtn.setBackground(b.control(isSocks?b.blue:b.tile,12));
   socksBtn.setTextColor(isSocks?b.base:b.ink);
  };
  httpBtn.setOnClickListener(v->{scheme[0]="http";syncType.run();});
  socksBtn.setOnClickListener(v->{scheme[0]="socks5";syncType.run();});
  b.cell(typeRow,httpBtn);b.cell(typeRow,socksBtn);
  b.line(form,typeRow);
  syncType.run();

  EditText hostIn=b.input("Proxy host or IP (e.g. 127.0.0.1)");
  hostIn.setText(prefs.getString("proxyHost",""));
  b.line(form,hostIn);

  EditText portIn=b.input("Port (e.g. 9050 or 8080)");
  portIn.setInputType(InputType.TYPE_CLASS_NUMBER);
  int curPort=prefs.getInt("proxyPort",0);
  if(curPort>0)portIn.setText(String.valueOf(curPort));
  b.line(form,portIn);

  TextView statusLine=b.label("Localhost (127.0.0.1) automatically bypasses the proxy.",12,b.muted);
  b.line(form,statusLine);

  ScrollView sc=new ScrollView(b);sc.addView(form);
  Dialog sheet=b.sheet(sc);
  head.addView(b.glyph("close","Close",sheet::dismiss));

  LinearLayout actions=b.box(true);
  Button testBtn=b.btn("Test Latency",()->{
   String h=hostIn.getText().toString().trim();
   int p=parsePort(portIn.getText().toString().trim());
   if(h.isEmpty()||p<=0){statusLine.setText("Enter a valid host and port (1–65535).");statusLine.setTextColor(0xffffbca9);return;}
   statusLine.setText("Testing TCP connection to "+h+":"+p+"…");statusLine.setTextColor(b.muted);
   NetworkShield.testProxyEndpoint(h,p,(ok,msg)->{
    statusLine.setText(msg);
    statusLine.setTextColor(ok?b.blue:0xffffbca9);
   });
  });

  Button saveBtn=b.btn("Save & Connect",()->{
   String h=hostIn.getText().toString().trim();
   int p=parsePort(portIn.getText().toString().trim());
   if(h.isEmpty()||p<=0){statusLine.setText("Enter a valid host and port (1–65535).");statusLine.setTextColor(0xffffbca9);return;}
   prefs.edit().putString("proxyScheme",scheme[0]).putString("proxyHost",h).putInt("proxyPort",p).putBoolean("proxyOn",true).apply();
   sheet.dismiss();
   NetworkShield.applySavedProxy(()->{
    b.toast("Proxy tunnel connected: "+scheme[0].toUpperCase()+"://"+h+":"+p);
    for(WebView tab:b.tabs)if(b.safe(b.url(tab)))tab.reload();
    if(dialog.isShowing())render();
   });
  });
  saveBtn.setBackground(b.control(b.blue,12));saveBtn.setTextColor(b.base);
  b.cell(actions,testBtn);b.cell(actions,saveBtn);
  b.line(form,actions);

  if(!prefs.getString("proxyHost","").isEmpty()){
   Button clearBtn=b.btn("Remove Saved Proxy",()->{
    prefs.edit().putBoolean("proxyOn",false).remove("proxyHost").remove("proxyPort").apply();
    sheet.dismiss();
    NetworkShield.applySavedProxy(()->{
     b.toast("Saved proxy removed");
     if(dialog.isShowing())render();
    });
   });
   b.line(form,clearBtn);
  }
 }

 static int parsePort(String s){
  try{
   int p=Integer.parseInt(s);
   return (p>=1&&p<=65535)?p:-1;
  }catch(Exception e){return -1;}
 }

 void addPill(LinearLayout row,String text,boolean active){
  TextView pill=b.label(text,11,active?0xff102e29:b.muted);
  pill.setTypeface(Typeface.create("sans-serif-medium",0));
  pill.setPadding(b.dp(10),b.dp(4),b.dp(10),b.dp(4));
  pill.setBackground(b.bg(active?b.blue:0xff353940,10));
  row.addView(pill);
 }
}
