package io.nodi.browser;

import android.app.Dialog;
import android.graphics.Typeface;
import android.view.*;
import android.widget.*;

final class HlsPicker {
 final Browser b;
 final boolean bn;
 final LinearLayout list;
 final Dialog dialog;
 final int selected;
 final Browser.Pick pick;
 String tr(String en,String local){return bn?local:en;}
 int dp(int n){return b.dp(n);}
 HlsPicker(Browser browser,int current,Browser.Pick listener){
  b=browser;pick=listener;selected=current;
  bn=UiText.bengali(b);
  list=b.box(false);list.setPadding(dp(9),dp(10),dp(9),dp(10));
  View handle=new View(b);handle.setBackground(b.bg(0xff62666c,2));
  LinearLayout.LayoutParams grip=new LinearLayout.LayoutParams(dp(34),dp(4));grip.gravity=Gravity.CENTER_HORIZONTAL;list.addView(handle,grip);
  ScrollView scroll=new ScrollView(b);scroll.addView(list);dialog=b.sheet(scroll);
  LinearLayout head=b.box(true);head.setGravity(Gravity.CENTER_VERTICAL);
  TextView title=b.label(current<0?tr("Save HLS video","HLS ভিডিও সেভ করুন"):tr("Default HLS format","HLS ফরম্যাট বাছুন"),20,b.ink);
  title.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));b.cell(head,title);
  head.addView(b.glyph("close",tr("Cancel","বাতিল"),dialog::dismiss));list.addView(head);
  TextView note=b.label(tr("HLS splits a video into small parts. Choose how to save them.","HLS ভিডিও ছোট ছোট অংশে আসে। কীভাবে রাখবেন বেছে নিন।"),13,b.muted);
  note.setPadding(dp(14),0,dp(14),dp(10));list.addView(note);
  if(current>=0)option(0,"settings",tr("Ask every time","প্রতিবার জিজ্ঞেস করুন"),tr("Choose before each download.","প্রতি ডাউনলোডে ফরম্যাট বাছুন।"),b.muted,0xff454950);
  option(2,"play",tr("Single video","একটি ভিডিও ফাইল"),tr("Join MPEG-TS parts into one file. Play it in a TS-compatible player.","MPEG-TS অংশগুলো জুড়ে একটি ফাইল হবে। TS সমর্থিত প্লেয়ারে চালাতে পারবেন।"),b.blue,0xff344c46);
  option(1,"folder",tr("Original files","মূল ফাইলগুলো"),tr("Keep the playlist and separate parts together. Extract the archive to access them.","প্লেলিস্ট ও আলাদা অংশগুলো একসঙ্গে থাকবে। ফাইলগুলো পেতে ZIP খুলুন।"),0xffc9bdff,0xff49435f);
  TextView foot=b.label(tr("No conversion to MP4. Live and encrypted streams are unsupported.","MP4-তে রূপান্তর হবে না। লাইভ ও এনক্রিপ্টেড স্ট্রিম সমর্থিত নয়।"),12,b.muted);
  foot.setPadding(dp(14),dp(9),dp(14),dp(6));list.addView(foot);
 }
 void option(int id,String icon,String name,String detail,int tint,int color){
  LinearLayout row=b.box(true);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(12),dp(10),dp(10),dp(10));
  row.setBackground(b.control(id==selected?color:b.panel,16));row.setTag("hls"+id);
  ImageView leading=new ImageView(b);leading.setImageDrawable(b.icon(icon,18,tint));leading.setPadding(dp(7),dp(7),dp(7),dp(7));leading.setBackground(b.bg(color,12));
  row.addView(leading,dp(32),dp(32));
  LinearLayout body=b.box(false),heading=b.box(true);heading.setGravity(Gravity.CENTER_VERTICAL);
  body.setPadding(dp(8),0,dp(4),0);body.addView(heading);
  TextView label=b.label(name,15,b.ink);label.setPadding(0,0,0,0);label.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));b.cell(heading,label);
  String suffix=id==2?".ts":id==1?".zip":"";
  if(id!=0){
   TextView badge=b.label(suffix,13,tint);badge.setPadding(dp(7),dp(2),dp(7),dp(2));badge.setBackground(b.bg(0xff292b31,7));heading.addView(badge);
  }
  TextView text=b.label(detail,13,b.muted);text.setPadding(dp(2),dp(2),0,dp(1));text.setLineSpacing(dp(1),1);body.addView(text);b.cell(row,body);
  ImageView arrow=new ImageView(b);arrow.setImageDrawable(b.icon(selected==id?"tick":"next",16,tint));row.addView(arrow,dp(18),dp(18));
  row.setSelected(id==selected);row.setContentDescription(name+" "+suffix+". "+detail);row.setFocusable(true);
  row.setOnClickListener(v->{dialog.dismiss();pick.run(id);});b.press(row);b.line(list,row);
 }
}
