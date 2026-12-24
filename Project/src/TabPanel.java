package io.nodi.browser;

import android.app.Dialog;
import android.net.Uri;
import android.text.TextUtils;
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
  LinearLayout root=b.box(false);root.setPadding(b.dp(14),b.dp(10),b.dp(14),b.dp(14));
  LinearLayout head=b.box(true);root.addView(head);
  heading=b.label("Tabs",20,b.ink);b.cell(head,heading);
  scroll=new ScrollView(b);group=b.box(false);group.setBackground(b.bg(b.panel,18));
  scroll.addView(group);root.addView(scroll,new LinearLayout.LayoutParams(-1,-2));
  dialog=b.sheet(root);
  ImageButton add=b.glyph("plus","New tab",()->{dialog.dismiss();b.select(b.newTab());});
  add.setTag("option0");head.addView(add);head.addView(b.glyph("close","Dismiss tabs",dialog::dismiss));
  refresh(true);
 }
 void refresh(boolean locate){
  heading.setText("Tabs  ·  "+b.tabs.size());group.removeAllViews();
  for(int i=0;i<b.tabs.size();i++){
   WebView tab=b.tabs.get(i);
   boolean active=tab==b.web;
   String link=b.url(tab),host=Uri.parse(link).getHost(),title=tab.getTitle();
   if(link.isEmpty())title="Home";
   else if(TextUtils.isEmpty(title)||title.equals(link))title=host==null?"Web page":host;
   String subtitle=link.isEmpty()?"Nodi":Browser.displayLink(link);
   LinearLayout row=ListUi.row(b,group,active?b.blue:SettingsPanel.SKY,link.isEmpty()?"home":"tabs",title,subtitle);
   row.setTag("option"+(i+2));row.setSelected(active);
   TextView name=ListUi.title(row),address=(TextView)ListUi.text(row).getChildAt(1);
   name.setContentDescription(title);name.setSingleLine();name.setEllipsize(TextUtils.TruncateAt.MIDDLE);
   address.setContentDescription(subtitle);address.setSingleLine();address.setEllipsize(TextUtils.TruncateAt.MIDDLE);
   if(active){
    row.setBackground(b.control(0xff374741,14));name.setTextColor(b.blue);
    ListUi.end(b,row,"tick",b.blue);
    if(locate)scroll.post(()->scroll.scrollTo(0,Math.max(0,row.getTop()-scroll.getHeight()/2)));
   }
   row.setOnClickListener(v->{dialog.dismiss();b.select(tab);});
   ImageButton close=b.glyph("close","Close tab "+(i+1)+", "+title,()->{
    b.closeTab(tab);refresh(false);
   });
   close.setTag("closeTab"+i);row.addView(close);
  }
 }
}
