package io.nodi.browser;
import android.webkit.WebSettings;
import androidx.webkit.WebSettingsCompat;
import androidx.webkit.WebViewFeature;

final class PageCache {
 static boolean supported(){
  try{return WebViewFeature.isFeatureSupported(WebViewFeature.BACK_FORWARD_CACHE);}
  catch(RuntimeException|LinkageError unavailable){return false;}
 }
 static boolean configure(WebSettings settings,boolean enabled){
  // Keep normal HTTP cache validation, including no-store and revalidation.
  settings.setCacheMode(WebSettings.LOAD_DEFAULT);
  if(!supported())return false;
  try{
   WebSettingsCompat.setBackForwardCacheEnabled(settings,enabled);
   return WebSettingsCompat.getBackForwardCacheEnabled(settings)==enabled;
  }catch(RuntimeException|LinkageError unavailable){return false;}
 }
}
