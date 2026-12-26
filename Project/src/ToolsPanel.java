package io.nodi.browser;
import android.app.Dialog;
import android.view.*;
import android.widget.*;

/** Actions for the current page and saved content. Preferences live in Settings. */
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
  section("CURRENT PAGE",b.blue);
  page("text","Reader view",b.extras::reader);
  page("expand",b.web.getSettings().getUseWideViewPort()?"Use mobile site":"Use desktop site",b::desktop);
  action("menu",b.top.getVisibility()==View.VISIBLE?"Hide address bar":"Show address bar",
   ()->b.top.setVisibility(b.top.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE));
  page("link","Copy page URL",b::copyPage);
  page("image","Screenshot",()->b.clock.postDelayed(b.extras::screenshot,300));
  page("shield","Save form with Android",b::saveForm);
  section("PRIVACY & SHIELD",SettingsPanel.LAVENDER);
  action("shield","Nodi Ad Shield",()->new AdShieldPanel(b));
  action("wifi","VPN, Proxy & DNS Shield",()->new VpnPanel(b));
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
  Window w=dialog.getWindow();w.setStatusBarColor(b.base);w.setNavigationBarColor(b.base);
  w.setWindowAnimations(b.panelAnimStyle());
  if(b.motion()){
   for(int i=0;i<body.getChildCount();i++){
    View child=body.getChildAt(i);
    child.setAlpha(0f);child.setTranslationY(b.dp(10));
    child.animate().alpha(1f).translationY(0f).setDuration(200).setStartDelay(Math.min(i*28L,120L)).setInterpolator(Browser.SMOOTH_OUT).start();
   }
  }
  b.openFullPanel(dialog);

 }
 void section(String name,int tint){color=tint;group=ListUi.section(b,body,name,tint);}
 void page(String icon,String name,Runnable run){action(icon,name,()->b.withPage(run));}
 void action(String icon,String name,Runnable run){
  LinearLayout row=ListUi.row(b,group,color,icon,name,null);
  ListUi.end(b,row,"next",b.muted);
  row.setOnClickListener(v->{dialog.dismiss();run.run();});
 }
}
