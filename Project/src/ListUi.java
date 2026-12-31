package io.nodi.browser;
import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.RippleDrawable;
import android.view.*;
import android.widget.*;

/** Shared Settings-style sections, rows and action sheets. */
final class ListUi {
 static LinearLayout section(Browser b,LinearLayout body,String title,int color){
  int tint=color;
  TextView header=b.label(title,11,color);header.setLetterSpacing(.08f);header.setTypeface(Typeface.create("sans-serif-medium",0));
  header.setPadding(b.dp(5),b.dp(13),0,b.dp(6));body.addView(header);
  LinearLayout group=b.box(false);
  android.graphics.drawable.GradientDrawable card=b.bg(b.panel,18);
  card.setStroke(1,0x1cffffff);
  group.setBackground(card);group.setPadding(0,b.dp(2),0,b.dp(2));body.addView(group);return group;
 }
 static LinearLayout row(Browser b,LinearLayout group,int tint,String key,String title,String hint){
  if(group!=null&&group.getChildCount()>0){
   // One physical pixel keeps this decorative hairline subtle at every density.
   View divider=new View(b);divider.setBackgroundColor(b.divider());
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,1);lp.setMargins(b.dp(52),0,b.dp(14),0);group.addView(divider,lp);
  }
  LinearLayout r=b.box(true);r.setMinimumHeight(b.dp(46));r.setPadding(b.dp(11),b.dp(6),b.dp(12),b.dp(6));
  r.setBackground(new RippleDrawable(ColorStateList.valueOf(b.light?0x22056854:0x27ffffff),null,b.bg(Color.WHITE,14)));
  ImageView image=new ImageView(b);image.setImageDrawable(b.icon(key,15,tint));
  android.graphics.drawable.GradientDrawable badgeBg=b.bg(0x1a000000|(tint&0xffffff),9);
  badgeBg.setStroke(1,0x24000000|(tint&0xffffff));
  image.setBackground(badgeBg);
  image.setPadding(b.dp(6),b.dp(6),b.dp(6),b.dp(6));r.addView(image,b.dp(27),b.dp(27));
  LinearLayout text=b.box(false);text.setPadding(b.dp(10),0,b.dp(8),0);
  TextView primary=b.label(title,13,b.ink);primary.setPadding(0,0,0,0);primary.setTypeface(Typeface.create("sans-serif-medium",0));text.addView(primary);
  if(hint!=null){
   TextView secondary=b.label(hint,11,b.muted);secondary.setPadding(0,b.dp(2),0,0);text.addView(secondary);
  }
  r.addView(text,new LinearLayout.LayoutParams(0,-2,1));if(group!=null){group.addView(r);r.setFocusable(true);b.pressRow(r);}return r;
 }

 static void end(Browser b,LinearLayout row,String icon,int color){
  ImageView end=new ImageView(b);end.setImageDrawable(b.icon(icon,14,color));
  row.addView(end,b.dp(15),b.dp(15));
 }
 static LinearLayout text(LinearLayout row){
  if(row.getChildCount()>1&&row.getChildAt(1) instanceof LinearLayout)return (LinearLayout)row.getChildAt(1);
  for(int i=0;i<row.getChildCount();i++)if(row.getChildAt(i) instanceof LinearLayout)return (LinearLayout)row.getChildAt(i);
  throw new IllegalStateException("Missing text column");
 }
 static TextView title(LinearLayout row){return (TextView)text(row).getChildAt(0);}
 static String actionIcon(String label,String fallback){
  switch(label){
   case "Remove":case "Delete":case "Clear completed records":return "trash";
   case "Pause":case "Pause all":return "pause";
   case "Save again":case "Re-Download":case "Download":case "Save image":case "Download link":return "download";
   case "Retry":case "Restart from zero":return "refresh";
   case "Watch later":case "Resume paused":case "Resume":return "play";
   case "Open":return "go";
   case "View image":return "image";
   case "Copy":case "Get a fresh link":case "Copy link":case "Copy image link":return "link";
   case "Open in new tab":case "+ New tab":return "plus";
   case "Cancel download":case "Close current tab":return "close";
   case "Share":case "Share link":return "share";
   case "Edit bookmark":case "Rename":return "text";
   case "Details":return "file";
   case "Save a copy to…":return "folder";
   default:return fallback;
  }
 }
 static void pick(Browser b,String caption,String icon,String[] values,int selected,Browser.Pick pick){
  LinearLayout root=b.box(false);root.setPadding(b.dp(12),b.dp(8),b.dp(12),b.dp(12));
  LinearLayout head=b.box(true);TextView heading=b.label(caption,19,b.ink);heading.setMaxLines(2);heading.setContentDescription(caption);
  heading.setEllipsize(android.text.TextUtils.TruncateAt.END);b.cell(head,heading);root.addView(head);
  ScrollView sc=new ScrollView(b);LinearLayout group=b.box(false);
  group.setBackground(b.bg(b.panel,18));sc.addView(group);
  root.addView(sc,new LinearLayout.LayoutParams(-1,-2));
  Dialog d=b.sheet(root);d.getWindow().setBackgroundDrawable(b.bg(b.base,22));
  head.addView(b.glyph("close",UiText.local(b,"Cancel"),d::dismiss));
  for(int i=0;i<values.length;i++){
   final int pos=i;
   boolean checked=i==selected;
   String symbol=icon.equals("menu")||icon.equals("tabs")?actionIcon(values[i],icon):icon;
   LinearLayout r=row(b,group,b.blue,symbol,values[i],null);
   title(r).setMaxLines(3);title(r).setEllipsize(android.text.TextUtils.TruncateAt.END);
   r.setTag("option"+i);r.setSelected(checked);
   if(checked){title(r).setTextColor(b.blue);r.setBackground(b.control(0xff374741,14));}
   end(b,r,checked?"tick":"next",checked?b.blue:b.muted);
   r.setOnClickListener(v->{d.dismiss();pick.run(pos);});
   if(checked)sc.post(()->sc.scrollTo(0,Math.max(0,r.getTop()-sc.getHeight()/2)));
  }
 }
}
