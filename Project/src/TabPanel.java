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
 final ScrollView scroll;
 final LinearLayout group;

 TabPanel(Browser owner){
  b=owner;
  dialog=new Dialog(b,android.R.style.Theme_Material_NoActionBar);
  LinearLayout root=b.box(false);root.setBackgroundColor(b.base);

  LinearLayout head=b.box(true);head.setPadding(b.dp(14),b.dp(8),b.dp(10),b.dp(6));
  heading=b.label("Tabs",20,b.ink);heading.setTypeface(Typeface.create("sans-serif-medium",0));
  b.cell(head,heading);
  head.addView(b.glyph("close","Dismiss tabs",dialog::dismiss));
  head.addView(b.glyph("trash","Close all tabs",()->new Prompt.Builder(b)
   .setTitle("Close all tabs?").setNegativeButton("Cancel",null)
   .setPositiveButton("Close all",(d,i)->{
    dialog.dismiss();
    for(WebView tab:new java.util.ArrayList<>(b.tabs))b.closeTab(tab);
   }).show()));
  root.addView(head);

  scroll=new ScrollView(b);scroll.setVerticalScrollBarEnabled(false);
  scroll.setFillViewport(false);
  group=b.box(false);
  int sidePad=b.dp(8);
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
  b.snapshot();
  refresh(true);
  dialog.show();w.setLayout(-1,-1);
 }

 void refresh(boolean locate){
  heading.setText("Tabs  ·  "+b.tabs.size());
  group.removeAllViews();
  int screenW=b.getResources().getDisplayMetrics().widthPixels;
  int screenH=b.getResources().getDisplayMetrics().heightPixels;
  int cardW=(screenW-b.dp(32))/2;
  int cardH=Math.min(cardW*3/2,screenH/2);

  LinearLayout pair=null;
  for(int i=0;i<b.tabs.size();i++){
   if(i%2==0){
    pair=b.box(true);
    group.addView(pair);
   }
   final WebView tab=b.tabs.get(i);
   boolean active=tab==b.web;
   String link=b.url(tab),host=Uri.parse(link).getHost(),title=tab.getTitle();
   if(link.isEmpty())title="Home";
   else if(TextUtils.isEmpty(title)||title.equals(link))title=host==null?"Web page":host;


   LinearLayout column=b.box(false);
   column.setTag("option"+(i+2));
   column.setSelected(active);
   LinearLayout.LayoutParams colLp=new LinearLayout.LayoutParams(cardW,-2);
   colLp.setMargins(b.dp(4),0,b.dp(4),b.dp(12));

   TextView topTitle=b.label(title,14,active?b.blue:b.ink);
   topTitle.setContentDescription(title);
   topTitle.setTypeface(Typeface.create("sans-serif-medium",0));
   topTitle.setSingleLine();topTitle.setEllipsize(TextUtils.TruncateAt.END);



   FrameLayout card=new FrameLayout(b);
   GradientDrawable cardBg=b.bg(b.panel,16);
   if(active)cardBg.setStroke(b.dp(2),b.blue);
   card.setBackground(cardBg);
   card.setClipToOutline(true);
   card.setPadding(b.dp(2),b.dp(2),b.dp(2),b.dp(2));
   ImageView preview=new ImageView(b);
   preview.setScaleType(ImageView.ScaleType.FIT_START);
   android.graphics.Bitmap image=b.previews.get(tab);
   if(image!=null)preview.setImageBitmap(image);
   else{
    preview.setScaleType(ImageView.ScaleType.CENTER);
    preview.setImageDrawable(b.icon(link.isEmpty()?"waves":"tabs",36,b.blue));
   }
   if(tab.getFavicon()!=null){
    android.graphics.drawable.BitmapDrawable favicon=new android.graphics.drawable.BitmapDrawable(b.getResources(),tab.getFavicon());
    favicon.setBounds(0,0,b.dp(16),b.dp(16));
    topTitle.setCompoundDrawables(favicon,null,null,null);
    topTitle.setCompoundDrawablePadding(b.dp(6));
   }
   card.addView(preview,-1,-1);
   ImageButton close=b.glyph("close","Close tab "+(i+1)+", "+title,()->{b.closeTab(tab);refresh(false);});
   close.setTag("closeTab"+i);
   close.setBackground(b.control(0xee202226,24));
   card.addView(close,new FrameLayout.LayoutParams(b.dp(48),b.dp(48),Gravity.TOP|Gravity.END));
   card.setOnClickListener(v->{dialog.dismiss();b.select(tab);});
   column.setOnClickListener(v->{dialog.dismiss();b.select(tab);});
   column.addView(card,new LinearLayout.LayoutParams(-1,cardH));
   topTitle.setPadding(b.dp(4),b.dp(8),b.dp(4),0);
   topTitle.setGravity(Gravity.CENTER);
   column.addView(topTitle);
   if(!link.isEmpty()){
    TextView address=b.label(Browser.displayLink(link),12,b.muted);
    address.setGravity(Gravity.CENTER);
    address.setSingleLine();
    address.setEllipsize(TextUtils.TruncateAt.MIDDLE);
    address.setPadding(0,0,0,0);
    column.addView(address);
   }
   pair.addView(column,colLp);

   if(active&&locate){
    final View target=column;
    scroll.post(()->scroll.scrollTo(0,((View)target.getParent()).getTop()));
   }
  }
 }
}
