package io.nodi.browser;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;

/** UI only. No shared browsing state between the two processes. */
final class BrowserBars {
 final Activity owner;
 final int accent,panel;
 final boolean isolated;
 final EditText entry;
 final LinearLayout top,nav;
 final ImageButton refresh,go;
 final TextView count;
 BrowserBars(Activity activity,boolean privateMode,Runnable submit,Runnable reload){
  owner=activity;isolated=privateMode;
  accent=isolated?0xffdbcbff:0xffa1e3cf;panel=isolated?0xff32323f:0xff2b2e33;
  top=row();top.setPadding(dp(10),dp(4),dp(6),dp(4));
  LinearLayout field=row();field.setBackground(bg(panel,21));field.setPadding(dp(11),0,dp(4),0);
  ImageButton clear=key("close","Clear address",false,this::entryClear);
  clear.setVisibility(View.GONE);
  go=roundGoButton(()->submitAndBlur(submit));
  go.setVisibility(View.GONE);
  entry=new EditText(owner){
   protected void onSelectionChanged(int start,int end){
    super.onSelectionChanged(start,end);
    if(clear!=null)clear.setVisibility(hasFocus()&&start>=0&&start!=end?View.VISIBLE:View.GONE);
   }
   protected void onFocusChanged(boolean focused,int direction,Rect old){
    super.onFocusChanged(focused,direction,old);
    if(!focused&&clear!=null)clear.setVisibility(View.GONE);
    syncGo();
   }
  };
  entry.setSingleLine();entry.setTextSize(14);
  entry.setHint(isolated?"Private search or URL":"Search or enter URL");
  entry.setHintTextColor(0xffbac0ca);entry.setTextColor(0xfff2f4f6);entry.setBackground(null);
  entry.setPadding(0,dp(6),dp(4),dp(6));entry.setMinHeight(dp(40));
  entry.setCompoundDrawables(icon(isolated?"private":"search",16,accent),null,null,null);
  entry.setCompoundDrawablePadding(dp(8));entry.setInputType(17);entry.setSelectAllOnFocus(true);
  entry.setSaveEnabled(false);entry.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
  entry.setImeOptions(EditorInfo.IME_ACTION_GO|(isolated?EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING:0));
  entry.setOnEditorActionListener((v,a,k)->{submit.run();entry.clearFocus();return true;});
  entry.addTextChangedListener(new TextWatcher(){
   public void beforeTextChanged(CharSequence s,int st,int c,int a){}
   public void onTextChanged(CharSequence s,int st,int b,int c){syncGo();}
   public void afterTextChanged(Editable s){syncGo();}
  });
  field.addView(entry,new LinearLayout.LayoutParams(0,-2,1));
  field.addView(clear,dp(32),dp(32));
  LinearLayout.LayoutParams gp=new LinearLayout.LayoutParams(dp(30),dp(30));
  gp.leftMargin=dp(2);
  field.addView(go,gp);
  top.addView(field,new LinearLayout.LayoutParams(0,-2,1));
  refresh=key("refresh","Reload",false,reload);top.addView(refresh,dp(40),dp(40));
  nav=row();nav.setBackground(bg(panel,32));nav.setPadding(dp(4),dp(3),dp(4),dp(3));
  count=new TextView(owner);count.setTextColor(accent);count.setTextSize(12);
  count.setTypeface(Typeface.DEFAULT_BOLD);count.setGravity(Gravity.CENTER);count.setBackground(bg(0xff394944,9));
 }
 void syncGo(){
  if(go==null||entry==null)return;
  CharSequence txt=entry.getText();
  boolean show=entry.hasFocus()&&txt!=null&&txt.toString().trim().length()>0;
  if(show&&go.getVisibility()!=View.VISIBLE){
   go.setVisibility(View.VISIBLE);
   go.setAlpha(0f);go.setScaleX(.82f);go.setScaleY(.82f);
   go.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(130).start();
  }else if(!show&&go.getVisibility()!=View.GONE){
   go.animate().cancel();
   go.setVisibility(View.GONE);
  }
 }
 ImageButton roundGoButton(Runnable run){
  ImageButton button=new ImageButton(owner);
  button.setContentDescription("Go");
  button.setOnClickListener(v->run.run());
  button.setPadding(dp(6),dp(6),dp(6),dp(6));
  button.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
  button.setImageDrawable(icon("go",13,accent));
  GradientDrawable circle=new GradientDrawable();
  circle.setShape(GradientDrawable.OVAL);
  circle.setColor(isolated?0xff46405c:0xff2c423b);
  circle.setStroke(Math.max(1,dp(1)),(accent&0x00ffffff)|0x70000000);
  GradientDrawable mask=new GradientDrawable();
  mask.setShape(GradientDrawable.OVAL);
  mask.setColor(Color.WHITE);
  button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33a1e3cf),circle,mask));
  return button;
 }
 void submitAndBlur(Runnable submit){submit.run();if(entry!=null)entry.clearFocus();}
 void entryClear(){entry.setText("");entry.requestFocus();syncGo();}
 void attachNav(LinearLayout root){
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(dp(10),dp(4),dp(10),dp(6));root.addView(nav,lp);
 }
 void addKey(String icon,String label,boolean primary,Runnable run){
  ImageButton button=key(icon,label,primary,run);
  button.setBackground(navSurface(primary));
  nav.addView(button,new LinearLayout.LayoutParams(0,dp(42),1));
 }
 void tabs(Runnable open){
  FrameLayout tab=new FrameLayout(owner);tab.setOnClickListener(v->open.run());tab.setFocusable(true);
  tab.setBackground(navSurface(false));tab.setTag("tabsButton");
  GradientDrawable outline=bg(Color.TRANSPARENT,12);outline.setStroke(dp(2),accent);count.setBackground(outline);
  tab.addView(count,new FrameLayout.LayoutParams(dp(26),dp(24),Gravity.CENTER));
  nav.addView(tab,new LinearLayout.LayoutParams(0,dp(42),1));
 }
 void updateTabs(int total){
  count.setText(total>99?"99+":String.valueOf(total));
  ((View)count.getParent()).setContentDescription("Tabs, "+total+" open");
 }
 int dp(int n){return Math.round(n*owner.getResources().getDisplayMetrics().density);}
 LinearLayout row(){LinearLayout r=new LinearLayout(owner);r.setGravity(Gravity.CENTER_VERTICAL);return r;}
 GradientDrawable bg(int color,int radius){
  GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;
 }
 Drawable icon(String key,int size,int color){
  Drawable d=owner.getDrawable(owner.getResources().getIdentifier("ic_"+key,"drawable",owner.getPackageName())).mutate();
  d.setTint(color);d.setBounds(0,0,dp(size),dp(size));return d;
 }
 Drawable navSurface(boolean primary){
  int tint=accent&0xffffff;
  int normal=primary?(isolated?0xff49435f:0xff394944):Color.TRANSPARENT;
  GradientDrawable surface=bg(normal,26);
  surface.setColor(new ColorStateList(new int[][]{
   {android.R.attr.state_pressed},{android.R.attr.state_hovered},{android.R.attr.state_focused},{}
  },new int[]{(primary?0x49000000:0x26000000)|tint,(primary?0x38000000:0x19000000)|tint,
    (primary?0x38000000:0x20000000)|tint,normal}));
  return new InsetDrawable(new RippleDrawable(ColorStateList.valueOf(0x18000000|tint),
    surface,bg(Color.WHITE,26)),dp(4));
 }
 Drawable ripple(){return new RippleDrawable(ColorStateList.valueOf(0x1da1e3cf),null,bg(Color.WHITE,16));}
 ImageButton key(String icon,String label,boolean primary,Runnable run){
  ImageButton button=new ImageButton(owner);button.setContentDescription(label);button.setOnClickListener(v->run.run());
  button.setPadding(dp(9),dp(9),dp(9),dp(9));
  button.setImageDrawable(icon(icon,17,primary?accent:0xfff2f4f6));
  button.setBackground(ripple());
  return button;
 }
}
