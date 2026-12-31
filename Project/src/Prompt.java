package io.nodi.browser;

import android.app.Dialog;
import android.content.DialogInterface;
import android.graphics.Typeface;
import android.view.View;
import android.widget.*;
import java.util.HashMap;

/** Common scrollable surface for confirmations and form dialogs. */
final class Prompt extends Dialog {
 private final HashMap<Integer,Button> buttons=new HashMap<>();
 private Prompt(Browser b){super(b);}
 Button getButton(int which){return buttons.get(which);}

 static final class Builder {
  final Browser b;
  final Prompt dialog;
  String title,message;
  View content;
  boolean required,centered,appLogo;
  Builder centered(){centered=true;return this;}
  Builder setAppLogo(){appLogo=true;return this;}
  Builder requireChoice(){required=true;dialog.setCancelable(false);return this;}
  Builder(Browser owner){b=owner;dialog=new Prompt(b);}
  Builder setTitle(String value){title=value;return this;}
  Builder setMessage(String value){message=value;return this;}
  Builder setView(View value){content=value;return this;}
  Builder setPositiveButton(String text,DialogInterface.OnClickListener run){return button(BUTTON_POSITIVE,text,run);}
  Builder setNegativeButton(String text,DialogInterface.OnClickListener run){return button(BUTTON_NEGATIVE,text,run);}
  Builder setNeutralButton(String text,DialogInterface.OnClickListener run){return button(BUTTON_NEUTRAL,text,run);}
  private static String smartIcon(int which,String text){
   if(text==null)return which==BUTTON_POSITIVE?"tick":"close";
   String low=text.toLowerCase(java.util.Locale.ROOT);
   if(which==BUTTON_NEGATIVE)return "close";
   if(low.startsWith("pause"))return "pause";
   if(low.contains("delete")||low.contains("remove")||low.contains("clear")||low.contains("close all"))return "trash";
   if(low.contains("download")||low.contains("export"))return "download";
   if(low.contains("restore")||low.contains("restart")||low.contains("retry"))return "refresh";
   if(low.contains("save")||low.contains("allow")||low.contains("ok"))return "tick";
   if(low.contains("translate"))return "translate";
   return "go";
  }
  Builder button(int which,String text,DialogInterface.OnClickListener run){
   boolean destructive=which==BUTTON_POSITIVE&&(text.startsWith("Delete")||text.startsWith("Remove")||text.equals("Restart")||text.equals("Clear")||text.startsWith("Close all"));
   int fg=centered?(which==BUTTON_POSITIVE?0xff421e16:0xff9ef4db):(which==BUTTON_POSITIVE?b.base:b.ink);
   Button action=b.iconBtn(smartIcon(which,text),15,fg,text,()->{
    dialog.dismiss();
    if(run!=null)run.onClick(dialog,which);
   });
   action.setMinHeight(b.dp(centered?40:44));
   if(centered){
    boolean exit=which==BUTTON_POSITIVE;
    action.setBackground(b.control(exit?0xffffb59e:0xff294842,14));
    action.setTextColor(b.light&&which!=BUTTON_POSITIVE?b.blue:fg);
   }else if(which==BUTTON_POSITIVE){
    action.setBackground(b.control(destructive?0xffffbca9:b.blue,13));
    action.setTextColor(b.base);
   }
   dialog.buttons.put(which,action);return this;
  }
  Prompt show(){
   LinearLayout root=b.box(false);int pad=b.dp(centered?20:14);
   root.setPadding(pad,b.dp(centered?22:10),pad,pad);
   LinearLayout head=b.box(true);root.addView(head);
   if(appLogo){
    ImageView ic=new ImageView(b);
    ic.setImageDrawable(b.getApplicationInfo().loadIcon(b.getPackageManager()));
    ic.setScaleType(ImageView.ScaleType.FIT_CENTER);
    LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(b.dp(32),b.dp(32));
    ip.rightMargin=b.dp(10);
    head.addView(ic,ip);
   }
   TextView caption=b.label(title==null?"Confirm":title,18,b.ink);
   caption.setTypeface(Typeface.create("sans-serif-medium",0));b.cell(head,caption);
   if(!centered&&!required)head.addView(b.glyph("close","Close",dialog::dismiss));
   LinearLayout group=b.box(false);group.setBackground(b.bg(b.panel,18));
   group.setPadding(centered?0:b.dp(8),b.dp(10),centered?0:b.dp(8),b.dp(10));root.addView(group);
   if(message!=null){
    TextView note=b.label(message,14,centered?b.muted:b.ink);note.setLineSpacing(b.dp(3),1);
    group.addView(note);
   }
   if(content!=null){
    if(content instanceof CheckBox){
     content.setMinimumHeight(b.dp(48));((CheckBox)content).setMinHeight(b.dp(48));
     ((CheckBox)content).setTextColor(b.ink);
     ((CheckBox)content).setButtonTintList(android.content.res.ColorStateList.valueOf(b.blue));
    }
    group.addView(content,new LinearLayout.LayoutParams(-1,-2));
   }
   Button other=dialog.getButton(BUTTON_NEUTRAL);
   if(other!=null)b.line(root,other);
   Button positive=dialog.getButton(BUTTON_POSITIVE),negative=dialog.getButton(BUTTON_NEGATIVE);
   boolean stack=b.getResources().getConfiguration().fontScale>1.25f||
    positive!=null&&positive.getText().length()>14;
   LinearLayout actions=b.box(!stack);actions.setPadding(0,b.dp(8),0,0);root.addView(actions);
   for(Button button:new Button[]{negative,positive})if(button!=null){
    if(stack)b.line(actions,button);else b.cell(actions,button);
   }
   ScrollView scroll=new ScrollView(b);scroll.addView(root);
   b.present(dialog,scroll,centered);return dialog;
  }
 }
}
