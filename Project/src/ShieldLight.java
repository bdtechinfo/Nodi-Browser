package io.nodi.browser;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.*;
import android.net.*;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import static io.nodi.browser.Transfers.prefs;

/** Animated glassmorphic status pill button for Ad Shield and VPN route. */
final class ShieldLight extends FrameLayout implements SharedPreferences.OnSharedPreferenceChangeListener {
 final Browser b;
 final boolean vpn;
 final ImageButton button;
 final View dot;
 final GradientDrawable light=new GradientDrawable();
 ConnectivityManager registered;
 private Boolean lastActive;

 final ConnectivityManager.NetworkCallback changes=new ConnectivityManager.NetworkCallback(){
  public void onCapabilitiesChanged(Network n,NetworkCapabilities caps){refreshLater();}
  public void onLost(Network n){refreshLater();}
 };

 ShieldLight(Browser owner,boolean isVpn,Runnable open){
  super(owner);b=owner;vpn=isVpn;
  button=open==null?null:b.glyph(vpn?"vpn":"shield",vpn?"VPN":"Ad Shield",()->{
   if(b.motion()){
    animate().cancel();
    animate().scaleX(1.1f).scaleY(1.1f).setDuration(115).setInterpolator(Browser.SMOOTH_OUT)
     .withEndAction(()->animate().scaleX(1f).scaleY(1f).setDuration(165).setInterpolator(Browser.SMOOTH_OUT).start()).start();
   }
   open.run();
  });
  if(button!=null){
   button.setPadding(b.dp(7),b.dp(7),b.dp(7),b.dp(7));
   addView(button,new LayoutParams(b.dp(38),b.dp(38),Gravity.CENTER));
  }
  dot=new View(b);
  light.setShape(GradientDrawable.OVAL);
  dot.setBackground(light);
  int size=b.dp(button==null?11:8);
  LayoutParams lp=new LayoutParams(size,size,Gravity.CENTER);
  if(button!=null){lp.leftMargin=b.dp(10);lp.bottomMargin=b.dp(10);}
  addView(dot,lp);
 }

 void refreshLater(){b.runOnUiThread(()->{if(isAttachedToWindow())update();});}

 void update(){
  boolean active=vpn?NetworkShield.isVpnActive(b):prefs.getBoolean("block",true);
  int color=active?0xff6df2ce:0xff8b97a3;
  light.setColor(color);
  light.setStroke(Math.max(1,b.dp(1)),active?0xffd6fff2:0x88162028);
  String text=(vpn?"VPN":"Ad Shield")+(active?" active":" off");
  if(button==null){
   setContentDescription(text);
  }else{
   button.setImageDrawable(b.icon(vpn?"vpn":"shield",17,active?color:0xffc7d2dc));
   button.setContentDescription(text);
   Drawable pill=b.bars!=null
    ?b.bars.glassSurface(active?0x801a3430:0x521d262f,active?0x586df2ce:0x28ffffff,19)
    :b.control(0,19);
   button.setBackground(new RippleDrawable(
    android.content.res.ColorStateList.valueOf(0x2ca1e3cf),pill,b.bg(Color.WHITE,19)));
  }
  if(lastActive!=null&&lastActive!=active&&b.motion()&&isShown()){
   dot.animate().cancel();
   dot.setScaleX(0.5f);dot.setScaleY(0.5f);
   dot.animate().scaleX(1.25f).scaleY(1.25f).setDuration(150).setInterpolator(Browser.SMOOTH_OUT)
    .withEndAction(()->dot.animate().scaleX(1f).scaleY(1f).setDuration(140).start()).start();
  }
  lastActive=active;
 }

 public void onSharedPreferenceChanged(SharedPreferences p,String key){if(key==null||"block".equals(key))update();}

 protected void onAttachedToWindow(){
  super.onAttachedToWindow();
  if(!vpn)prefs.registerOnSharedPreferenceChangeListener(this);
  else try{
   ConnectivityManager cm=b.getSystemService(ConnectivityManager.class);
   if(cm!=null){cm.registerDefaultNetworkCallback(changes);registered=cm;}
  }catch(RuntimeException unavailable){registered=null;}
  update();
 }

 protected void onDetachedFromWindow(){
  if(!vpn)prefs.unregisterOnSharedPreferenceChangeListener(this);
  if(registered!=null){
   try{registered.unregisterNetworkCallback(changes);}catch(IllegalArgumentException ignored){}
   registered=null;
  }
  super.onDetachedFromWindow();
 }
}
