package io.nodi.browser;

import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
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
 final TextView countPill;
 final ScrollView scroll;
 final LinearLayout group;

 TabPanel(Browser owner){
  b=owner;
  dialog=new Dialog(b,android.R.style.Theme_Material_NoActionBar);
  LinearLayout root=b.box(false);root.setBackgroundColor(b.base);

  // Settings-aligned compact top bar
  LinearLayout head=b.box(true);head.setPadding(b.dp(6),b.dp(4),b.dp(10),b.dp(4));
  head.addView(b.glyph("back",UiText.local(b,"Back"),dialog::dismiss));
  heading=b.label(UiText.local(b,"Tabs"),20,b.ink);
  heading.setTypeface(Typeface.create("sans-serif-medium",0));
  heading.setPadding(b.dp(6),b.dp(6),b.dp(8),b.dp(6));
  head.addView(heading);

  countPill=b.label("1",12,b.blue);
  countPill.setTypeface(Typeface.create("sans-serif-medium",0));
  countPill.setBackground(b.bg(0xff354641,10));
  countPill.setPadding(b.dp(9),b.dp(2),b.dp(9),b.dp(2));
  head.addView(countPill);

  View spacer=new View(b);
  head.addView(spacer,new LinearLayout.LayoutParams(0,1,1));

  head.addView(b.glyph("trash","Close all tabs",()->new Prompt.Builder(b)
   .setTitle("Close all tabs?").setNegativeButton("Cancel",null)
   .setPositiveButton("Close all",(d,i)->{
    dialog.dismiss();
    b.closeAllTabs();
   }).show()));
  root.addView(head);

  scroll=new ScrollView(b);scroll.setVerticalScrollBarEnabled(false);
  scroll.setFillViewport(false);
  group=b.box(false);
  group.setPadding(b.dp(10),b.dp(4),b.dp(10),b.dp(10));
  scroll.addView(group);
  root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));

  // Minimal Settings-style bottom action bar
  LinearLayout footerHost=b.box(false);
  View sep=new View(b);sep.setBackgroundColor(0xff2e3137);
  footerHost.addView(sep,-1,1);

  LinearLayout footer=b.box(true);
  footer.setPadding(b.dp(12),b.dp(8),b.dp(12),b.dp(10));

  Button priv=b.btn(UiText.local(b,"Private"),()->{dialog.dismiss();b.privateWindow();});
  priv.setBackground(b.control(b.panel,13));
  priv.setTextColor(b.ink);
  priv.setCompoundDrawables(b.icon("private",17,SettingsPanel.LAVENDER),null,null,null);
  priv.setCompoundDrawablePadding(b.dp(7));
  priv.setPadding(b.dp(14),0,b.dp(14),0);
  priv.setMinHeight(b.dp(44));

  Button add=b.btn(UiText.local(b,"New tab"),()->{dialog.dismiss();b.select(b.newTab());});
  add.setTag("option0");
  add.setContentDescription("New tab");
  add.setTypeface(Typeface.create("sans-serif-medium",0));
  add.setBackground(b.control(b.blue,13));
  add.setTextColor(b.base);
  add.setCompoundDrawables(b.icon("plus",17,b.base),null,null,null);
  add.setCompoundDrawablePadding(b.dp(6));
  add.setPadding(b.dp(16),0,b.dp(16),0);
  add.setMinHeight(b.dp(44));

  LinearLayout.LayoutParams privLp=new LinearLayout.LayoutParams(-2,b.dp(44));
  privLp.setMargins(0,0,b.dp(8),0);
  LinearLayout.LayoutParams addLp=new LinearLayout.LayoutParams(0,b.dp(44),1);
  footer.addView(priv,privLp);
  footer.addView(add,addLp);
  footerHost.addView(footer);
  root.addView(footerHost);

  scroll.addOnLayoutChangeListener((view,l,t,r,bottom,ol,ot,or,ob)->{
   if(bottom-t<=0||bottom-t==ob-ot)return;
   int rowHeight=(bottom-t-group.getPaddingTop()-group.getPaddingBottom())/2;
   for(int i=0;i<group.getChildCount();i++){
    LinearLayout row=(LinearLayout)group.getChildAt(i);
    for(int j=0;j<row.getChildCount();j++){
     LinearLayout card=(LinearLayout)row.getChildAt(j);
     View preview=card.getChildAt(1);
     if(preview==null||row.getMeasuredHeight()==0)continue;
     android.view.ViewGroup.LayoutParams params=preview.getLayoutParams();
     params.height=Math.max(b.dp(74),preview.getMeasuredHeight()+rowHeight-row.getMeasuredHeight());
     preview.setLayoutParams(params);
    }
   }
  });
  dialog.setContentView(root);
  Window w=dialog.getWindow();w.setStatusBarColor(b.base);w.setNavigationBarColor(b.base);
  w.setWindowAnimations(b.panelAnimStyle());
  b.snapshot();
  refresh(true);
  b.openFullPanel(dialog);

 }

 void refresh(boolean locate){
  countPill.setText(Integer.toString(b.tabs.size()));
  group.removeAllViews();
  int screenW=b.getResources().getDisplayMetrics().widthPixels;
  int screenH=b.getResources().getDisplayMetrics().heightPixels;
  int cardW=Math.max(b.dp(128),(screenW-b.dp(36))/2);
  int previewH=Math.max(b.dp(74),((b.root.getHeight()>0?b.root.getHeight():screenH)-b.dp(268))/2);

  LinearLayout pair=null;
  for(int i=0;i<b.tabs.size();i++){
   if(i%2==0){
    pair=b.box(true);
    pair.setBaselineAligned(false);
    group.addView(pair);
   }
   final WebView tab=b.tabs.get(i);
   boolean active=tab==b.web;
   String link=b.homeOverlay.contains(tab)?"":b.url(tab),host=Uri.parse(link).getHost(),title=tab.getTitle();
   if(link.isEmpty())title="Home";
   else if(TextUtils.isEmpty(title)||title.equals(link))title=host==null?"Web page":host;

   // Unified compact card container
   LinearLayout card=b.box(false);
   card.setTag("option"+(i+2));
   card.setSelected(active);
   GradientDrawable cardBg=b.bg(active?0xff2e3936:b.panel,14);
   cardBg.setStroke(b.dp(active?2:1),active?b.blue:0xff363940);
   card.setBackground(cardBg);
   card.setClipToOutline(true);
   card.setPadding(b.dp(6),b.dp(4),b.dp(4),b.dp(6));
   card.setFocusable(true);
   b.press(card);

   LinearLayout.LayoutParams colLp=new LinearLayout.LayoutParams(cardW,-2);
   colLp.setMargins(b.dp(4),b.dp(4),b.dp(4),b.dp(4));

   // Card header strip: favicon/glyph + title + compact 44x36 close hit target
   LinearLayout topRow=b.box(true);
   topRow.setPadding(b.dp(4),0,0,b.dp(2));

   ImageView fav=new ImageView(b);
   if(tab.getFavicon()!=null){
    fav.setImageDrawable(new BitmapDrawable(b.getResources(),tab.getFavicon()));
   }else{
    fav.setImageDrawable(b.icon(link.isEmpty()?"waves":"link",14,active?b.blue:b.muted));
   }
   LinearLayout.LayoutParams favLp=new LinearLayout.LayoutParams(b.dp(15),b.dp(15));
   favLp.setMargins(0,0,b.dp(6),0);
   topRow.addView(fav,favLp);

   TextView topTitle=b.label(title,13,active?b.blue:b.ink);
   topTitle.setContentDescription(title);
   topTitle.setTypeface(Typeface.create("sans-serif-medium",0));
   topTitle.setSingleLine();
   topTitle.setEllipsize(TextUtils.TruncateAt.END);
   topTitle.setPadding(0,0,b.dp(2),0);
   topRow.addView(topTitle,new LinearLayout.LayoutParams(0,-2,1));

   ImageButton close=new ImageButton(b);
   close.setTag("closeTab"+i);
   close.setContentDescription("Close tab "+(i+1)+", "+title);
   close.setBackground(b.control(0,16));
   close.setImageDrawable(b.icon("close",14,b.muted));
   close.setMinimumWidth(b.dp(36));
   close.setMinimumHeight(b.dp(32));
   close.setPadding(b.dp(8),b.dp(6),b.dp(8),b.dp(6));
   close.setOnClickListener(v->{b.closeTab(tab);refresh(false);});
   topRow.addView(close,new LinearLayout.LayoutParams(b.dp(34),b.dp(30)));
   card.addView(topRow);

   // Compact rounded preview viewport
   FrameLayout viewport=new FrameLayout(b);
   GradientDrawable vpBg=b.bg(b.base,10);
   viewport.setBackground(vpBg);
   viewport.setClipToOutline(true);

   ImageView preview=new ImageView(b);
   final Bitmap image=b.previews.get(tab);
   if(image!=null&&image.getWidth()>0){
    preview.setScaleType(ImageView.ScaleType.MATRIX);
    preview.setImageBitmap(image);
    preview.addOnLayoutChangeListener((v,l,t,r,bt,ol,ot,or,ob)->{
     int vw=r-l;
     if(vw>0&&image.getWidth()>0){
      float sc=(float)vw/image.getWidth();
      Matrix m=new Matrix();
      m.setScale(sc,sc);
      preview.setImageMatrix(m);
     }
    });
   }else{
    preview.setScaleType(ImageView.ScaleType.CENTER);
    preview.setImageDrawable(b.icon(link.isEmpty()?"waves":"tabs",24,active?b.blue:0xff68707a));
   }
   viewport.addView(preview,-1,-1);
   LinearLayout.LayoutParams vpLp=new LinearLayout.LayoutParams(-1,previewH);
   vpLp.setMargins(b.dp(2),b.dp(1),b.dp(2),b.dp(4));
   card.addView(viewport,vpLp);

   // Minimal single-line domain/URL caption
   TextView address=b.label(link.isEmpty()?UiText.local(b,"Start page"):Browser.displayLink(link),11,active?0xff8bc7b5:b.muted);
   address.setSingleLine();
   address.setEllipsize(TextUtils.TruncateAt.MIDDLE);
   address.setPadding(b.dp(4),0,b.dp(4),0);
   card.addView(address);

   View.OnClickListener pickTab=v->{dialog.dismiss();b.select(tab);};
   card.setOnClickListener(pickTab);
   viewport.setOnClickListener(pickTab);

   pair.addView(card,colLp);

   if(active&&locate){
    final View target=card;
    scroll.post(()->scroll.scrollTo(0,((View)target.getParent()).getTop()));
   }
  }
 }
}
