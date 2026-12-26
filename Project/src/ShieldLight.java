package io.nodi.browser;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.net.*;
import android.widget.*;
import static io.nodi.browser.Transfers.prefs;

final class ShieldLight extends FrameLayout implements SharedPreferences.OnSharedPreferenceChangeListener {
 final Browser b;
 final boolean vpn;
 final ImageButton button;
 final GradientDrawable light=new GradientDrawable();
 ConnectivityManager registered;
 final ConnectivityManager.NetworkCallback changes=new ConnectivityManager.NetworkCallback(){
  public void onCapabilitiesChanged(Network n,NetworkCapabilities caps){refreshLater();}
  public void onLost(Network n){refreshLater();}
 };
 ShieldLight(Browser owner,boolean isVpn,Runnable open){
  super(owner);b=owner;vpn=isVpn;
  button=open==null?null:b.glyph(vpn?"vpn":"shield",vpn?"VPN":"Ad Shield",open);
  if(button!=null)addView(button,-1,-1);
  android.view.View dot=new android.view.View(b);
  light.setShape(GradientDrawable.OVAL);
  dot.setBackground(light);
  int size=b.dp(button==null?12:9);
  LayoutParams lp=new LayoutParams(size,size,android.view.Gravity.CENTER);
  if(button!=null){lp.leftMargin=b.dp(11);lp.bottomMargin=b.dp(10);}
  addView(dot,lp);
 }
 void refreshLater(){b.runOnUiThread(()->{if(isAttachedToWindow())update();});}
 void update(){
  boolean active=vpn?NetworkShield.isVpnActive(b):prefs.getBoolean("block",true);
  int color=active?0xff6df2ce:0xff77828b;
  light.setColor(color);light.setStroke(b.dp(1),active?0xffc0ffef:b.base);
  String text=(vpn?"VPN":"Ad Shield")+(active?" active":" off");
  if(button==null)setContentDescription(text);
  else{
   button.setImageDrawable(b.icon(vpn?"vpn":"shield",19,active?color:b.muted));
   button.setContentDescription(text);
  }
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
