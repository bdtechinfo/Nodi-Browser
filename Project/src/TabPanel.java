package io.nodi.browser;

import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.text.TextUtils;
import android.view.*;
import android.webkit.WebView;
import android.widget.*;

final class TabPanel {
 final Browser b;
 final Dialog dialog;
 final TextView heading;
 final HorizontalScrollView scroll;
 final LinearLayout group;

 TabPanel(Browser owner){
  b=owner;
  dialog=new Dialog(b,android.R.style.Theme_Material_NoActionBar);
  LinearLayout root=b.box(false);root.setBackgroundColor(b.base);

  LinearLayout head=b.box(true);head.setPadding(b.dp(14),b.dp(8),b.dp(10),b.dp(6));
  heading=b.label("Tabs",20,b.ink);heading.setTypeface(Typeface.create("sans-serif-medium",0));
  b.cell(head,heading);
  head.addView(b.glyph("close","Dismiss tabs",dialog::dismiss));
  root.addView(head);

  scroll=new HorizontalScrollView(b);scroll.setHorizontalScrollBarEnabled(false);
  scroll.setFillViewport(false);
  group=b.box(true);group.setGravity(Gravity.CENTER_VERTICAL);
  int sidePad=b.dp(24);
  group.setPadding(sidePad,b.dp(12),sidePad,b.dp(12));
  scroll.addView(group);
  root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));

  LinearLayout footer=b.box(true);footer.setGravity(Gravity.CENTER);
  footer.setPadding(b.dp(16),b.dp(10),b.dp(16),b.dp(18));
  ImageButton priv=b.glyph("private","Private",()->{dialog.dismiss();b.privateWindow();});
  ImageButton add=new ImageButton(b);add.setContentDescription("New tab");
  add.setTag("option0");add.setBackground(b.control(b.blue,26));
  add.setImageDrawable(b.icon("plus",24,b.base));
  add.setOnClickListener(v->{dialog.dismiss();b.select(b.newTab());});
  b.press(add);
  ImageButton back=b.glyph("back","Back",dialog::dismiss);

  LinearLayout.LayoutParams sideLp=new LinearLayout.LayoutParams(b.dp(52),b.dp(52));
  sideLp.setMargins(b.dp(22),0,b.dp(22),0);
  LinearLayout.LayoutParams addLp=new LinearLayout.LayoutParams(b.dp(54),b.dp(54));
  addLp.setMargins(b.dp(22),0,b.dp(22),0);
  footer.addView(priv,sideLp);
  footer.addView(add,addLp);
  footer.addView(back,sideLp);
  root.addView(footer);

  dialog.setContentView(root);
  Window w=dialog.getWindow();w.setStatusBarColor(b.base);w.setNavigationBarColor(b.base);
  w.setWindowAnimations(b.motion()?b.getResources().getIdentifier("Slide","style",b.getPackageName()):0);
  refresh(true);
  dialog.show();w.setLayout(-1,-1);
 }

 void refresh(boolean locate){
  heading.setText("Tabs  ·  "+b.tabs.size());
  group.removeAllViews();
  int screenW=b.getResources().getDisplayMetrics().widthPixels;
  int screenH=b.getResources().getDisplayMetrics().heightPixels;
  int cardW=Math.max(b.dp(220),Math.round(screenW*0.72f));
  int cardH=Math.max(b.dp(300),Math.round(screenH*0.58f));

  for(int i=0;i<b.tabs.size();i++){
   final WebView tab=b.tabs.get(i);
   boolean active=tab==b.web;
   String link=b.url(tab),host=Uri.parse(link).getHost(),title=tab.getTitle();
   if(link.isEmpty())title="Home";
   else if(TextUtils.isEmpty(title)||title.equals(link))title=host==null?"Web page":host;
   String subtitle=link.isEmpty()?"Nodi":Browser.displayLink(link);

   LinearLayout column=b.box(false);
   column.setTag("option"+(i+2));
   column.setSelected(active);
   LinearLayout.LayoutParams colLp=new LinearLayout.LayoutParams(cardW,-2);
   colLp.setMargins(b.dp(8),0,b.dp(8),0);

   TextView topTitle=b.label(title,14,active?b.blue:b.ink);
   topTitle.setContentDescription(title);
   topTitle.setTypeface(Typeface.create("sans-serif-medium",0));
   topTitle.setSingleLine();topTitle.setEllipsize(TextUtils.TruncateAt.END);
   topTitle.setPadding(b.dp(4),0,b.dp(4),b.dp(8));
   column.addView(topTitle);

   LinearLayout card=b.box(false);
   GradientDrawable cardBg=b.bg(b.panel,16);
   if(active)cardBg.setStroke(b.dp(2),b.blue);
   card.setBackground(cardBg);
   card.setClipToOutline(true);

   LinearLayout cardBar=b.box(true);
   cardBar.setBackgroundColor(0xff17191d);
   cardBar.setPadding(b.dp(10),b.dp(8),b.dp(10),b.dp(8));
   ImageView icon=new ImageView(b);
   icon.setImageDrawable(b.icon(link.isEmpty()?"home":"tabs",16,active?b.blue:SettingsPanel.SKY));
   cardBar.addView(icon,b.dp(18),b.dp(18));
   TextView address=b.label(subtitle,12,b.muted);
   address.setContentDescription(subtitle);
   address.setSingleLine();address.setEllipsize(TextUtils.TruncateAt.MIDDLE);
   address.setPadding(b.dp(8),0,0,0);
   cardBar.addView(address,new LinearLayout.LayoutParams(0,-2,1));
   card.addView(cardBar);

   LinearLayout preview=b.box(false);
   preview.setGravity(Gravity.CENTER);
   preview.setPadding(b.dp(18),b.dp(20),b.dp(18),b.dp(20));
   ImageView bigIcon=new ImageView(b);
   bigIcon.setImageDrawable(b.icon(link.isEmpty()?"waves":"tabs",42,active?b.blue:0xff5c6069));
   preview.addView(bigIcon,b.dp(48),b.dp(48));
   TextView centerTitle=b.label(title,17,b.ink);
   centerTitle.setGravity(Gravity.CENTER);
   centerTitle.setMaxLines(3);centerTitle.setEllipsize(TextUtils.TruncateAt.END);
   centerTitle.setPadding(0,b.dp(12),0,b.dp(4));
   preview.addView(centerTitle);
   if(host!=null&&!host.isEmpty()){
    TextView hostLabel=b.label(host,12,b.muted);
    hostLabel.setGravity(Gravity.CENTER);hostLabel.setSingleLine();
    preview.addView(hostLabel);
   }
   card.addView(preview,new LinearLayout.LayoutParams(-1,0,1));

   ImageButton close=new ImageButton(b);
   close.setTag("closeTab"+i);
   close.setContentDescription("Close tab "+(i+1)+", "+title);
   close.setBackground(b.control(0xff373a40,0));
   close.setImageDrawable(b.icon("close",20,b.ink));
   close.setMinimumHeight(b.dp(46));
   close.setOnClickListener(v->{b.closeTab(tab);refresh(false);});
   card.addView(close,new LinearLayout.LayoutParams(-1,b.dp(46)));

   card.setOnClickListener(v->{dialog.dismiss();b.select(tab);});
   column.setOnClickListener(v->{dialog.dismiss();b.select(tab);});
   column.addView(card,new LinearLayout.LayoutParams(-1,cardH));
   group.addView(column,colLp);

   if(active&&locate){
    final View target=column;
    scroll.post(()->scroll.scrollTo(Math.max(0,target.getLeft()-(scroll.getWidth()-target.getWidth())/2),0));
   }
  }
 }
}
