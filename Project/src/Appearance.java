package io.nodi.browser;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.view.*;

/** Device-local chrome preferences. Website rendering is independent. */
final class Appearance {
 static final int SYSTEM=0,LIGHT=1,DARK=2,AMOLED=3;
 static int mode(Context c){
  SharedPreferences p=c.getSharedPreferences("nodi",0);
  if(!p.contains("displayMode")){
   boolean returning=!p.getAll().isEmpty();
   try{
    android.content.pm.PackageInfo pkg=c.getPackageManager().getPackageInfo(c.getPackageName(),0);
    returning|=pkg.firstInstallTime<pkg.lastUpdateTime;
   }catch(android.content.pm.PackageManager.NameNotFoundException ignored){}
   p.edit().putInt("displayMode",returning?DARK:SYSTEM).apply();
  }
  int mode=p.getInt("displayMode",SYSTEM);
  return mode>=SYSTEM&&mode<=AMOLED?mode:SYSTEM;
 }
 static boolean light(Context c,int mode){
  return mode==LIGHT||mode==SYSTEM&&(c.getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_NO;
 }
 static final int[][] DAY={
  {0xfff3f6f8,0xffe7f1f0,0xfff3f6f8},{0xfff9f7fe,0xffeee8f6,0xfff9f7fe},
  {0xfffaf8f5,0xfff3ebe2,0xfffaf8f5},{0xfff4f6fb,0xffe5eaf4,0xfff4f6fb},
  {0xffeffaf7,0xffd9f2eb,0xffeffaf7},{0xfff2f8fb,0xffdeedf4,0xfff2f8fb}
 };
 static final int[] BLACK={Color.BLACK,Color.BLACK,Color.BLACK};
 static Context website(Context owner,int preference){
  if(preference!=LIGHT&&preference!=DARK)return owner;
  return new ContextThemeWrapper(owner,preference==LIGHT?android.R.style.Theme_Material_Light:android.R.style.Theme_Material);
 }
 static void bars(Window w,boolean light){
  View decor=w.getDecorView();
  int flags=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
  int old=decor.getSystemUiVisibility();
  decor.setSystemUiVisibility(light?old|flags:old&~flags);
 }
 static int foreground(int c){
  switch(c){
   case 0xffcbbefd:case 0xffc9bdff:return 0xff64469b;
   case 0xffabcfff:return 0xff245c96;
   case 0xffffdfa8:case 0xffffcc97:case 0xffffcf94:return 0xff824800;
   case 0xffffbca9:case 0xffff8b82:case 0xffff7b72:case 0xffff9e8a:return 0xffac302a;
   case 0xffb7d7cc:case 0xff6df2ce:case 0xff80f7d5:case 0xff8bc7b5:case 0xff8fdcc7:case 0xff9ad8c8:return 0xff056854;
   case 0xfff4f8fb:return 0xff182c32;
   default:return Color.alpha(c)==255&&Color.luminance(c)>.23f?0xff465b65:c;
  }
 }
 static int surface(int c){
  switch(c){
   case 0xff17191d:case 0xff0e1419:case 0xff1c242c:case 0xff292b31:case 0xff353940:
   case 0xff454950:case 0xff49435f:return 0xffe9eff3;
   case 0xff394944:case 0xff374741:case 0xff344c46:case 0xff354641:case 0xff2c403a:
   case 0xff2e3936:case 0xff19333b:return 0xffdaf1ea;
   case 0xff233039:return Color.WHITE;
   case 0xffffbca9:return 0xffa53026;
   case 0xff294842:return 0xffdaefe9;
   default:return c;
  }
 }
}
