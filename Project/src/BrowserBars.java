package io.nodi.browser;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.*;
import android.view.animation.PathInterpolator;
import android.view.inputmethod.EditorInfo;
import android.widget.*;

/** Floating glassmorphic top & bottom bars with 60fps animated glass icons. */
final class BrowserBars {
 private static final PathInterpolator SPRING_OUT=new PathInterpolator(0.16f,1f,0.3f,1f);
 final Activity owner;
 final int accent,panel;
 final boolean isolated;
 final EditText entry;
 final LinearLayout top,nav,field;
 final ImageButton refresh,go;
 final TextView count;

 BrowserBars(Activity activity,boolean privateMode,Runnable submit,Runnable reload){
  owner=activity;isolated=privateMode;
  accent=isolated?0xffdbcbff:0xffa1e3cf;
  panel=isolated?0xb8282538:0xad1b242c;

  // Floating translucent top bar (transparent outer wrapper so unified canvas flows behind it seamlessly)
  top=row();
  top.setBackgroundColor(Color.TRANSPARENT);
  top.setPadding(dp(12),dp(6),dp(12),dp(6));

  field=row();
  field.setBackground(glassSurface(isolated?0xc2272438:0xb81a252e,isolated?0x48dbcbff:0x426df2ce,24));
  field.setPadding(dp(12),dp(1),dp(5),dp(1));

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
    if(field!=null){
     field.setBackground(glassSurface(
      focused?(isolated?0xd82c2840:0xd4172a34):(isolated?0xc2272438:0xb81a252e),
      focused?(isolated?0x95dbcbff:0x926df2ce):(isolated?0x48dbcbff:0x426df2ce),24));
    }
    syncGo();
   }
  };
  entry.setSingleLine();entry.setTextSize(14);
  entry.setHint(isolated?"Private search or URL":"Search or enter URL");
  entry.setHintTextColor(0xffb8c5cf);entry.setTextColor(0xfff2f7fa);entry.setBackground(null);
  entry.setPadding(0,dp(7),dp(4),dp(7));entry.setMinHeight(dp(40));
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
  LinearLayout.LayoutParams gp=new LinearLayout.LayoutParams(dp(31),dp(31));
  gp.leftMargin=dp(2);
  field.addView(go,gp);
  top.addView(field,new LinearLayout.LayoutParams(0,-2,1));

  // Floating glass reload orb next to the glass URL capsule with 360-degree spin animation
  refresh=key("refresh","Reload",false,reload);
  refresh.setOnClickListener(v->{
   animateGlyph(refresh,"refresh");
   reload.run();
  });
  refresh.setBackground(new RippleDrawable(
   ColorStateList.valueOf(0x2ca1e3cf),
   glassSurface(isolated?0xc2272438:0xb81a252e,isolated?0x44dbcbff:0x3e6df2ce,21),
   bg(Color.WHITE,21)));
  LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(dp(42),dp(42));
  rp.leftMargin=dp(8);
  top.addView(refresh,rp);

  // Floating frosted glass bottom navigation dock
  nav=row();
  nav.setBackground(glassSurface(isolated?0xc4262336:0xb819232c,isolated?0x48dbcbff:0x406df2ce,30));
  nav.setPadding(dp(6),dp(4),dp(6),dp(4));

  count=new TextView(owner);
  count.setTextColor(accent);
  count.setTextSize(11.5f);
  count.setTypeface(Typeface.DEFAULT_BOLD);
  count.setGravity(Gravity.CENTER);
 }

 boolean motionEnabled(){
  return !(owner instanceof Browser)||((Browser)owner).motion();
 }

 void animateGlyph(View target,String iconKey){
  if(!motionEnabled()||target==null)return;
  target.animate().cancel();
  if("refresh".equals(iconKey)){
   target.setRotation(0f);
   target.animate().rotation(360f).scaleX(1.06f).scaleY(1.06f).setDuration(320).setInterpolator(SPRING_OUT)
    .withEndAction(()->target.animate().scaleX(1f).scaleY(1f).setDuration(120).start()).start();
  }else if("back".equals(iconKey)){
   target.animate().translationX(-dp(3)).scaleX(0.92f).scaleY(0.92f).setDuration(110).setInterpolator(SPRING_OUT)
    .withEndAction(()->target.animate().translationX(0f).scaleX(1f).scaleY(1f).setDuration(170).setInterpolator(SPRING_OUT).start()).start();
  }else if("next".equals(iconKey)){
   target.animate().translationX(dp(3)).scaleX(0.92f).scaleY(0.92f).setDuration(110).setInterpolator(SPRING_OUT)
    .withEndAction(()->target.animate().translationX(0f).scaleX(1f).scaleY(1f).setDuration(170).setInterpolator(SPRING_OUT).start()).start();
  }else if("home".equals(iconKey)||"menu".equals(iconKey)){
   target.animate().translationY(-dp(2)).scaleX(1.08f).scaleY(1.08f).setDuration(130).setInterpolator(SPRING_OUT)
    .withEndAction(()->target.animate().translationY(0f).scaleX(1f).scaleY(1f).setDuration(180).setInterpolator(SPRING_OUT).start()).start();
  }else{
   target.animate().scaleX(1.1f).scaleY(1.1f).setDuration(120).setInterpolator(SPRING_OUT)
    .withEndAction(()->target.animate().scaleX(1f).scaleY(1f).setDuration(160).setInterpolator(SPRING_OUT).start()).start();
  }
 }

 Drawable glassSurface(int fillColor,int strokeColor,int radius){
  int topTone=blend(fillColor,0xffffffff,0.08f);
  int botTone=blend(fillColor,0xff070c12,0.16f);
  GradientDrawable baseGlass=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{topTone,fillColor,botTone});
  baseGlass.setCornerRadius(dp(radius));
  baseGlass.setStroke(Math.max(1,dp(1)),strokeColor);

  GradientDrawable sheen=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
   new int[]{0x22ffffff,0x06ffffff,0x00ffffff});
  sheen.setCornerRadius(dp(radius));

  LayerDrawable layer=new LayerDrawable(new Drawable[]{baseGlass,sheen});
  return layer;
 }

 private static int blend(int c1,int c2,float ratio){
  int a=Color.alpha(c1);
  int r=Math.round(Color.red(c1)*(1f-ratio)+Color.red(c2)*ratio);
  int g=Math.round(Color.green(c1)*(1f-ratio)+Color.green(c2)*ratio);
  int b=Math.round(Color.blue(c1)*(1f-ratio)+Color.blue(c2)*ratio);
  return Color.argb(a,Math.min(255,r),Math.min(255,g),Math.min(255,b));
 }

 void syncGo(){
  if(go==null||entry==null)return;
  CharSequence txt=entry.getText();
  boolean show=entry.hasFocus()&&txt!=null&&txt.toString().trim().length()>0;
  if(show&&go.getVisibility()!=View.VISIBLE){
   go.setVisibility(View.VISIBLE);
   go.setAlpha(0f);go.setScaleX(.82f);go.setScaleY(.82f);
   go.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(140).setInterpolator(SPRING_OUT).start();
  }else if(!show&&go.getVisibility()!=View.GONE){
   go.animate().cancel();
   go.setVisibility(View.GONE);
  }
 }

 ImageButton roundGoButton(Runnable run){
  ImageButton button=new ImageButton(owner);
  button.setContentDescription("Go");
  button.setOnClickListener(v->{animateGlyph(button,"go");run.run();});
  button.setPadding(dp(6),dp(6),dp(6),dp(6));
  button.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
  button.setImageDrawable(icon("go",13,accent));
  GradientDrawable circle=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
   isolated?new int[]{0xd84f466b,0xc8393350}:new int[]{0xd82b4d44,0xc81d3630});
  circle.setShape(GradientDrawable.OVAL);
  circle.setStroke(Math.max(1,dp(1)),(accent&0x00ffffff)|0x78000000);
  GradientDrawable mask=new GradientDrawable();
  mask.setShape(GradientDrawable.OVAL);
  mask.setColor(Color.WHITE);
  button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x36a1e3cf),circle,mask));
  return button;
 }

 void submitAndBlur(Runnable submit){submit.run();if(entry!=null)entry.clearFocus();}
 void entryClear(){entry.setText("");entry.requestFocus();syncGo();}

 void attachNav(LinearLayout root){
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
  lp.setMargins(dp(12),dp(4),dp(12),dp(8));
  root.addView(nav,lp);
 }

 void addKey(String icon,String label,boolean primary,Runnable run){
  ImageButton button=key(icon,label,primary,()->{
   animateGlyph(nav.getChildAt(indexOfKey(label)),icon);
   run.run();
  });
  button.setOnClickListener(v->{
   animateGlyph(button,icon);
   run.run();
  });
  button.setBackground(navSurface(primary));
  nav.addView(button,new LinearLayout.LayoutParams(0,dp(43),1));
 }

 private int indexOfKey(String label){
  for(int i=0;i<nav.getChildCount();i++){
   View c=nav.getChildAt(i);
   if(label.equals(String.valueOf(c.getContentDescription())))return i;
  }
  return 0;
 }

 void tabs(Runnable open){
  FrameLayout tab=new FrameLayout(owner);
  tab.setFocusable(true);
  tab.setBackground(navSurface(false));
  tab.setTag("tabsButton");
  tab.setOnClickListener(v->{
   animateGlyph(count,"tabs");
   open.run();
  });
  GradientDrawable outline=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
   isolated?new int[]{0x36dbcbff,0x14dbcbff}:new int[]{0x326df2ce,0x126df2ce});
  outline.setCornerRadius(dp(11));
  outline.setStroke(Math.max(1,dp(1)),accent);
  count.setBackground(outline);
  tab.addView(count,new FrameLayout.LayoutParams(dp(26),dp(23),Gravity.CENTER));
  nav.addView(tab,new LinearLayout.LayoutParams(0,dp(43),1));
 }

 void updateTabs(int total){
  String next=total>99?"99+":String.valueOf(total);
  boolean changed=!next.contentEquals(count.getText());
  count.setText(next);
  if(count.getParent() instanceof View)((View)count.getParent()).setContentDescription("Tabs, "+total+" open");
  if(changed&&count.isShown()&&motionEnabled()){
   count.animate().cancel();
   count.setScaleX(0.84f);count.setScaleY(0.84f);
   count.animate().scaleX(1f).scaleY(1f).setDuration(180).setInterpolator(SPRING_OUT).start();
  }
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
  Drawable idle=primary
   ?glassSurface(isolated?0x884c4368:0x7c27473f,isolated?0x72dbcbff:0x6e6df2ce,22)
   :glassSurface(0x16ffffff,0x1cffffff,22);
  Drawable active=glassSurface((primary?0xaa000000:0x44000000)|tint,(0x88000000)|tint,22);
  StateListDrawable states=new StateListDrawable();
  states.addState(new int[]{android.R.attr.state_pressed},active);
  states.addState(new int[]{android.R.attr.state_hovered},active);
  states.addState(new int[]{android.R.attr.state_focused},active);
  states.addState(new int[]{},idle);
  return new InsetDrawable(new RippleDrawable(ColorStateList.valueOf(0x28000000|tint),
    states,bg(Color.WHITE,22)),dp(3),dp(2),dp(3),dp(2));
 }

 Drawable ripple(){return new RippleDrawable(ColorStateList.valueOf(0x22a1e3cf),null,bg(Color.WHITE,18));}

 ImageButton key(String icon,String label,boolean primary,Runnable run){
  ImageButton button=new ImageButton(owner);
  button.setContentDescription(label);
  button.setOnClickListener(v->run.run());
  button.setPadding(dp(9),dp(9),dp(9),dp(9));
  button.setImageDrawable(icon(icon,17,primary?accent:0xfff2f6f9));
  button.setBackground(ripple());
  return button;
 }
}
