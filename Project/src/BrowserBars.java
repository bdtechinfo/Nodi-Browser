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

/** Sleek floating liquid-glass top bar & compact bottom capsule dock with custom vector icons. */
final class BrowserBars {
 private static final PathInterpolator SPRING_OUT=new PathInterpolator(0.16f,1f,0.3f,1f);
 final Activity owner;
 final int accent,panel;
 final boolean isolated,light,black;
 final EditText entry;
 final LinearLayout top,nav,field;
 final ImageButton refresh,go;
 private String loadedAddress="";
 final TextView count;

 BrowserBars(Activity activity,boolean privateMode,Runnable submit,Runnable reload){
  owner=activity;isolated=privateMode;
  light=activity instanceof Browser?((Browser)activity).light:activity instanceof PrivateWindow&&((PrivateWindow)activity).light;
  black=activity instanceof Browser?((Browser)activity).amoled:activity instanceof PrivateWindow&&((PrivateWindow)activity).black;
  accent=light?(isolated?0xff63459a:0xff056854):isolated?0xffdbcbff:0xffa1e3cf;
  panel=light?0xffe7eff3:isolated?0xb8282538:0xad1b242c;

  // Floating translucent top bar
  top=row();
  top.setBackgroundColor(Color.TRANSPARENT);
  top.setPadding(dp(12),dp(6),dp(12),dp(6));

  field=row();
  field.setBackground(glassSurface(isolated?0xe4232033:0xe419222a,isolated?0x28dbcbff:0x306df2ce,28));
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
      focused?(isolated?0xf029253b:0xf01c2832):(isolated?0xe4232033:0xe419222a),
      focused?(isolated?0x66dbcbff:0x806df2ce):(isolated?0x28dbcbff:0x306df2ce),28));
    }
    syncGo();
   }
  };
  entry.setSingleLine();entry.setTextSize(14);
  entry.setHint(isolated?"Private search or URL":"Search or enter URL");
  entry.setHintTextColor(light?0xff52666f:0xffb8c5cf);entry.setTextColor(light?0xff182c32:0xfff2f7fa);entry.setBackground(null);
  entry.setPadding(0,dp(7),dp(4),dp(7));entry.setMinHeight(dp(40));
  entry.setCompoundDrawables(icon(isolated?"private":"search",16,accent),null,null,null);
  entry.setCompoundDrawablePadding(dp(8));entry.setInputType(17);entry.setSelectAllOnFocus(true);
  entry.setSaveEnabled(false);entry.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
  entry.setImeOptions(EditorInfo.IME_ACTION_GO|(isolated?EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING:0));
  entry.setOnEditorActionListener((v,a,k)->{submit.run();entry.clearFocus();return true;});
  entry.addTextChangedListener(new TextWatcher(){
   public void beforeTextChanged(CharSequence s,int st,int c,int a){}
   public void onTextChanged(CharSequence s,int st,int b,int c){}
   public void afterTextChanged(Editable s){syncGo();}
  });
  field.addView(entry,new LinearLayout.LayoutParams(0,-2,1));
  field.addView(clear,dp(32),dp(32));
  LinearLayout.LayoutParams gp=new LinearLayout.LayoutParams(dp(31),dp(31));
  gp.leftMargin=dp(2);
  field.addView(go,gp);
  top.addView(field,new LinearLayout.LayoutParams(0,-2,1));

  // Floating glass reload orb next to URL capsule
  refresh=key("refresh","Reload",false,reload);
  refresh.setOnClickListener(v->{
   animateGlyph(refresh,"refresh");
   reload.run();
  });
  refresh.setBackground(new RippleDrawable(
   ColorStateList.valueOf(0x2ca1e3cf),
   glassSurface(isolated?0xe4232033:0xe419222a,isolated?0x28dbcbff:0x246df2ce,21),
   bg(Color.WHITE,21)));
  LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(dp(42),dp(42));
  rp.leftMargin=dp(8);
  refresh.setVisibility(View.GONE);
  top.addView(refresh,rp);

  // Sleek, single-piece compact floating crystal-glass bottom dock (no cluttered inner boxes)
  nav=row();
  nav.setBackground(dockGlassDrawable());
  nav.setPadding(dp(8),dp(4),dp(8),dp(4));
  nav.setElevation(dp(8));

  count=new TextView(owner);
  count.setTextColor(0xfff2f8fb);
  count.setTextSize(10.5f);
  count.setTypeface(Typeface.create("sans-serif-bold",Typeface.BOLD));
  count.setGravity(Gravity.CENTER);
 }

 private Drawable dockGlassDrawable(){
  // 1) Calm matte-frosted body with subtle translucency
  GradientDrawable body=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
   black?new int[]{0xff101414,0xff090b0c,0xff000000}:light?new int[]{0xffffffff,0xfff4f8fa,0xffedf3f6}:isolated?new int[]{0xea252136,0xeb1d1a2b,0xf0181524}:new int[]{0xea1a252e,0xeb151f27,0xf0111920});
  body.setCornerRadius(dp(26));
  body.setStroke(Math.max(1,dp(1)),isolated?0x26dbcbff:0x227ef5d4);

  // 2) Subtle top edge highlight
  GradientDrawable topRim=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
   new int[]{0x14ffffff,0x03ffffff,0x00ffffff});
  topRim.setCornerRadius(dp(26));

  // 3) Soft ambient glow behind center hub button
  GradientDrawable centerAura=new GradientDrawable();
  centerAura.setGradientType(GradientDrawable.RADIAL_GRADIENT);
  centerAura.setGradientRadius(dp(72));
  centerAura.setColors(isolated?new int[]{0x14dbcbff,0x00000000}:new int[]{0x126df2ce,0x00000000});
  centerAura.setCornerRadius(dp(26));

  return new LayerDrawable(new Drawable[]{body,centerAura,topRim});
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
  }else if(iconKey.contains("back")){
   target.animate().translationX(-dp(3)).scaleX(0.91f).scaleY(0.91f).setDuration(105).setInterpolator(SPRING_OUT)
    .withEndAction(()->target.animate().translationX(0f).scaleX(1f).scaleY(1f).setDuration(175).setInterpolator(SPRING_OUT).start()).start();
  }else if(iconKey.contains("forward")||iconKey.contains("next")){
   target.animate().translationX(dp(3)).scaleX(0.91f).scaleY(0.91f).setDuration(105).setInterpolator(SPRING_OUT)
    .withEndAction(()->target.animate().translationX(0f).scaleX(1f).scaleY(1f).setDuration(175).setInterpolator(SPRING_OUT).start()).start();
  }else if(iconKey.contains("hub")||iconKey.contains("menu")){
   target.animate().rotation(90f).scaleX(1.1f).scaleY(1.1f).setDuration(155).setInterpolator(SPRING_OUT)
    .withEndAction(()->{
     target.setRotation(0f);
     target.animate().scaleX(1f).scaleY(1f).setDuration(150).setInterpolator(SPRING_OUT).start();
    }).start();
  }else if(iconKey.contains("home")){
   target.animate().translationY(-dp(2)).scaleX(1.1f).scaleY(1.1f).setDuration(125).setInterpolator(SPRING_OUT)
    .withEndAction(()->target.animate().translationY(0f).scaleX(1f).scaleY(1f).setDuration(175).setInterpolator(SPRING_OUT).start()).start();
  }else{
   target.animate().scaleX(1.12f).scaleY(1.12f).setDuration(120).setInterpolator(SPRING_OUT)
    .withEndAction(()->target.animate().scaleX(1f).scaleY(1f).setDuration(165).setInterpolator(SPRING_OUT).start()).start();
  }
 }

 Drawable glassSurface(int fillColor,int strokeColor,int radius){
  if(light){
   GradientDrawable surface=bg(Color.WHITE,radius);
   surface.setStroke(Math.max(1,dp(1)),(accent&0xffffff)|(Color.alpha(strokeColor)>90?0xb0000000:0x50000000));
   return surface;
  }
  int topTone=blend(fillColor,0xffffffff,0.08f);
  int botTone=blend(fillColor,0xff070c12,0.16f);
  GradientDrawable baseGlass=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{topTone,fillColor,botTone});
  baseGlass.setCornerRadius(dp(radius));
  baseGlass.setStroke(Math.max(1,dp(1)),strokeColor);

  GradientDrawable sheen=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
   new int[]{0x12ffffff,0x04ffffff,0x00ffffff});
  sheen.setCornerRadius(dp(radius));

  return new LayerDrawable(new Drawable[]{baseGlass,sheen});
 }

 private static int blend(int c1,int c2,float ratio){
  int a=Color.alpha(c1);
  int r=Math.round(Color.red(c1)*(1f-ratio)+Color.red(c2)*ratio);
  int g=Math.round(Color.green(c1)*(1f-ratio)+Color.green(c2)*ratio);
  int b=Math.round(Color.blue(c1)*(1f-ratio)+Color.blue(c2)*ratio);
  return Color.argb(a,Math.min(255,r),Math.min(255,g),Math.min(255,b));
 }

 void loadedPage(String url){
  loadedAddress=url!=null&&(url.startsWith("https://")||(!isolated&&url.startsWith("http://")))?url:"";
  syncGo();
 }

 boolean stopping;
 void syncGo(){
  if(go==null||entry==null)return;
  CharSequence txt=entry.getText();
  if(refresh!=null){
   boolean ready=!entry.hasFocus()&&(stopping||!loadedAddress.isEmpty()&&loadedAddress.contentEquals(txt));
   refresh.setVisibility(ready?View.VISIBLE:View.GONE);
  }
  boolean show=entry.hasFocus()&&txt!=null&&txt.toString().trim().length()>0;
  if(show&&go.getVisibility()!=View.VISIBLE){
   go.setVisibility(View.VISIBLE);
   if(!motionEnabled()){go.setAlpha(1f);go.setScaleX(1f);go.setScaleY(1f);return;}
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
   light?new int[]{0xffedf5f5,0xffe3edee}:isolated?new int[]{0xd84f466b,0xc8393350}:new int[]{0xd82b4d44,0xc81d3630});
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
  int screenW=owner.getResources().getDisplayMetrics().widthPixels;
  int dockW=isolated?Math.min(dp(360),screenW-dp(24)):Math.min(dp(332),screenW-dp(32));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dockW>dp(240)?dockW:-1,-2);
  lp.gravity=Gravity.CENTER_HORIZONTAL;
  lp.setMargins(dp(16),dp(3),dp(16),dp(9));
  root.addView(nav,lp);
 }

 private String resolveNavIcon(String icon){
  switch(icon){
   case "back":return "nav_back";
   case "next":return "nav_forward";
   case "menu":return "nav_hub";
   case "home":return "nav_home";
   default:return icon;
  }
 }

 void addKey(String icon,String label,boolean primary,Runnable run){
  String navGlyph=resolveNavIcon(icon);
  ImageButton button=new ImageButton(owner);
  button.setContentDescription(label);
  button.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
  button.setPadding(dp(8),dp(8),dp(8),dp(8));
  button.setImageDrawable(icon(navGlyph,primary?19:18,primary?(isolated?0xff302449:0xff0d2621):(light?0xff203842:0xffe7eff5)));
  button.setBackground(navSurface(primary));
  button.setOnClickListener(v->{
   animateGlyph(button,navGlyph);
   run.run();
  });
  nav.addView(button,new LinearLayout.LayoutParams(0,dp(41),1));
 }

 void tabs(Runnable open){
  FrameLayout tab=new FrameLayout(owner);
  tab.setFocusable(true);
  tab.setBackground(navSurface(false));
  tab.setTag("tabsButton");

  // Layered modern card-stack icon + crisp numeric pill badge
  FrameLayout badgeStack=new FrameLayout(owner);
  ImageView cards=new ImageView(owner);
  cards.setImageDrawable(icon("nav_tabs",20,(light?0xff203842:0xffe7eff5)));
  cards.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
  badgeStack.addView(cards,new FrameLayout.LayoutParams(dp(24),dp(24),Gravity.CENTER));

  GradientDrawable countPill=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
   isolated?new int[]{0xf0524870,0xf037304d}:new int[]{0xf01c463d,0xf0132f29});
  countPill.setCornerRadius(dp(7));
  countPill.setStroke(Math.max(1,dp(1)),accent);
  count.setBackground(countPill);
  count.setTextColor(light?Color.WHITE:accent);
  count.setPadding(dp(3),0,dp(3),0);
  FrameLayout.LayoutParams cp=new FrameLayout.LayoutParams(-2,dp(14),Gravity.END|Gravity.TOP);
  cp.topMargin=dp(1);
  cp.rightMargin=dp(1);
  count.setMinWidth(dp(14));
  badgeStack.addView(count,cp);

  tab.addView(badgeStack,new FrameLayout.LayoutParams(dp(38),dp(28),Gravity.CENTER));
  tab.setOnClickListener(v->{
   animateGlyph(badgeStack,"tabs");
   open.run();
  });
  nav.addView(tab,new LinearLayout.LayoutParams(0,dp(41),1));
 }

 void updateTabs(int total){updateTabs(1,total);}

 void updateTabs(int current,int total){
  int safeCur=Math.max(1,Math.min(Math.max(1,total),current));
  String next=total<=1?String.valueOf(Math.max(1,total)):(safeCur+"/"+(total>99?"99+":total));
  boolean changed=!next.contentEquals(count.getText());
  count.setTextSize(total>1?9.2f:10.5f);
  count.setText(next);
  if(count.getParent()!=null&&count.getParent().getParent() instanceof View)
   ((View)count.getParent().getParent()).setContentDescription(total>1?("Tabs, "+safeCur+" of "+total+" open"):("Tabs, "+total+" open"));
  if(changed&&count.isShown()&&motionEnabled()){
   count.animate().cancel();
   count.setScaleX(0.78f);count.setScaleY(0.78f);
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
  if(primary){
   // Sleek luminous mint/lavender glass jewel pill in the center of the dock
   GradientDrawable jewel=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
    isolated?new int[]{0xf2e4d7ff,0xe6bda8f7}:new int[]{0xf49ef7da,0xe65ad3b0});
   jewel.setCornerRadius(dp(19));
   jewel.setStroke(Math.max(1,dp(1)),0x75ffffff);

   GradientDrawable pressed=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
    isolated?new int[]{0xfff0e8ff,0xffe0d0ff}:new int[]{0xffbcfce7,0xff7de3c4});
   pressed.setCornerRadius(dp(19));
   pressed.setStroke(Math.max(1,dp(1)),0xaaffffff);

   StateListDrawable states=new StateListDrawable();
   states.addState(new int[]{android.R.attr.state_pressed},pressed);
   states.addState(new int[]{android.R.attr.state_hovered},pressed);
   states.addState(new int[]{android.R.attr.state_focused},pressed);
   states.addState(new int[]{},jewel);
   return new InsetDrawable(new RippleDrawable(ColorStateList.valueOf(0x30000000),
     states,bg(Color.WHITE,19)),dp(5),dp(2),dp(5),dp(2));
  }

  // Clean borderless floating icons at rest — soft luminous glass glow appears ONLY on touch/hover/focus!
  GradientDrawable clearIdle=bg(Color.TRANSPARENT,19);
  GradientDrawable softGlow=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
   new int[]{(0x2e000000)|tint,(0x18000000)|tint});
  softGlow.setCornerRadius(dp(19));
  softGlow.setStroke(1,(0x4a000000)|tint);

  StateListDrawable states=new StateListDrawable();
  states.addState(new int[]{android.R.attr.state_pressed},softGlow);
  states.addState(new int[]{android.R.attr.state_hovered},softGlow);
  states.addState(new int[]{android.R.attr.state_focused},softGlow);
  states.addState(new int[]{},clearIdle);
  return new InsetDrawable(new RippleDrawable(ColorStateList.valueOf(0x26000000|tint),
    states,bg(Color.WHITE,19)),dp(3),dp(2),dp(3),dp(2));
 }

 Drawable ripple(){return new RippleDrawable(ColorStateList.valueOf(0x22a1e3cf),null,bg(Color.WHITE,18));}

 ImageButton key(String icon,String label,boolean primary,Runnable run){
  ImageButton button=new ImageButton(owner);
  button.setContentDescription(label);
  button.setOnClickListener(v->run.run());
  button.setPadding(dp(9),dp(9),dp(9),dp(9));
  button.setImageDrawable(icon(icon,17,primary?accent:light?0xff203842:0xfff2f6f9));
  button.setBackground(ripple());
  return button;
 }
}
