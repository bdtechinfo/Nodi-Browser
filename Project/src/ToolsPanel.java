package io.nodi.browser;
import android.app.Dialog;
import android.view.*;
import android.webkit.WebView;
import android.widget.*;
import static io.nodi.browser.Transfers.prefs;

/** Actions and quick toggles for the current page and saved content. */
final class ToolsPanel {
 final Browser b;
 final Dialog dialog;
 final LinearLayout body;
 LinearLayout group;
 int color;
 ToolsPanel(Browser owner){
  b=owner;
  dialog=new Dialog(b,android.R.style.Theme_Material_NoActionBar);
  LinearLayout root=b.box(false);root.setBackgroundColor(b.base);
  LinearLayout head=b.box(true);head.setPadding(b.dp(6),b.dp(4),b.dp(12),b.dp(4));
  head.addView(b.glyph("back","Back",dialog::dismiss));
  TextView title=b.label("Tools",22,b.ink);
  title.setTypeface(android.graphics.Typeface.create("sans-serif-medium",0));
  b.cell(head,title);root.addView(head);
  ScrollView sc=new ScrollView(b);sc.setVerticalScrollBarEnabled(false);body=b.box(false);body.setPadding(b.dp(16),0,b.dp(16),b.dp(24));
  sc.addView(body);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));

  section("QUICK SWITCHES",b.blue);
  boolean isDesktop=b.web.getSettings().getUseWideViewPort();
  switchRow("desktop","Desktop site","Request full desktop layout in this tab","toolDesktop",isDesktop,on->{
   b.desktop();
   if(b.safe(b.url(b.web)))dialog.dismiss();
  });
  boolean onPage=b.web.getParent()==b.frame;
  boolean hideBar=onPage&&b.top.getVisibility()!=View.VISIBLE;
  final SettingsPanel.Knob[] barKnob=new SettingsPanel.Knob[1];
  LinearLayout hideBarRow=ListUi.row(b,group,color,"expand","Hide address bar","Full-screen reading space while browsing");
  barKnob[0]=SettingsPanel.attachKnob(b,hideBarRow,"toolHideBar","Hide address bar","Full-screen reading space while browsing",hideBar,on->{
   if(b.web.getParent()!=b.frame){
    barKnob[0].set(false);
    b.toast("Open a page first");
    return;
   }
   b.top.setVisibility(on?View.GONE:View.VISIBLE);
  });
  switchRow("shield","Ad & tracker shield","Block banners, video ads & trackers","toolAdBlock",prefs.getBoolean("block",true),on->{
   prefs.edit().putBoolean("block",on).apply();
   for(WebView w:b.tabs){
    FilteredClient fc=(FilteredClient)w.getWebViewClient();
    fc.enabled=on;fc.syncDocumentStart(w);
   }
   if(b.safe(b.url(b.web)))b.web.reload();
  });
  switchRow("menu","Auto-hide bottom bar","Slide navigation bar away on scroll","toolAutobar",prefs.getBoolean("autobar",true),on->{
   prefs.edit().putBoolean("autobar",on).apply();
   b.toolbar(true);
  });

  section("CURRENT PAGE",SettingsPanel.LAVENDER);
  page("text","Reader view",b.extras::reader);
  page("translate","Translate page",b.extras::translate);
  action("qr","QR code scanner & share",b.extras::qrMenu);
  page("link","Copy page URL",b::copyPage);
  page("image","Screenshot",()->b.clock.postDelayed(b.extras::screenshot,300));
  page("shield","Save form with Android",b::saveForm);

  section("PRIVACY & SHIELD",SettingsPanel.SKY);
  rowAction("shield","Nodi Ad Shield",()->new AdShieldPanel(b));
  rowAction("wifi","VPN, Proxy & DNS Shield",()->new VpnPanel(b));

  section("VIDEO",b.blue);
  page("play","Video controls",()->new VideoPanel(b));
  page("speed","Playback speed",()->ListUi.pick(b,"Playback speed","speed",
   new String[]{"0.5×","1×","1.5×","2×"},-1,i->b.videoControl(5,(i+1)*0.5)));
  page("expand","Picture in picture",b::pip);
  page("add","Save to Watch later",()->{b.remember("later",b.url(b.web));b.toast("Page saved to Watch later");});
  action("history","Watch later",()->b.links("later"));

  section("FILES & NOTES",SettingsPanel.SKY);
  page("file","Save page offline",b::saveOffline);
  page("download","Download current link",()->b.offer(b.url(b.web),null,null,-1,null));
  action("folder","Save file to cloud or folder",b.extras::chooseExport);
  action("text","Notes & dictation",b.extras::notes);

  section("NAVIGATION",SettingsPanel.AMBER);
  action("tabs","Reopen last closed tab",b::reopen);
  action("link","Open copied link",b::openCopied);

  dialog.setContentView(root);
  b.openFullPanel(dialog);
 }
 void section(String name,int tint){color=tint;group=ListUi.section(b,body,name,tint);}
 void switchRow(String icon,String name,String hint,String tag,boolean initial,SettingsPanel.ToggleListener listener){
  LinearLayout row=ListUi.row(b,group,color,icon,name,hint);
  SettingsPanel.attachKnob(b,row,tag,name,hint,initial,listener);
 }
 void page(String icon,String name,Runnable run){action(icon,name,()->b.withPage(run));}
 void action(String icon,String name,Runnable run){rowAction(icon,name,()->{dialog.dismiss();run.run();});}
 void rowAction(String icon,String name,Runnable run){
  LinearLayout row=ListUi.row(b,group,color,icon,name,null);
  ListUi.end(b,row,"next",b.muted);
  row.setOnClickListener(v->run.run());
 }
}
