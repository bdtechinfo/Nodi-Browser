package io.nodi.browser;
import java.util.*;
import android.content.SharedPreferences;
import static io.nodi.browser.Transfers.prefs;

final class LibraryInfo {
 static String name(String url){return prefs.getString("name:"+url,"");}
 static String folder(String url){return prefs.getString("folder:"+url,"");}
 static String date(String url){
  long time=prefs.getLong("visit:"+url,0);
  return time==0?"":java.text.DateFormat.getDateTimeInstance(3,3).format(new Date(time));
 }
 static void forget(SharedPreferences.Editor edit,String key,String url){
  if(key.equals("marks"))edit.remove("name:"+url).remove("folder:"+url);
  if(key.equals("history"))edit.remove("visit:"+url).remove("pageTitle:"+url);
 }
 static void clearHistory(){
  SharedPreferences.Editor edit=prefs.edit().remove("history").remove("closed").remove("visits1");
  for(String k:prefs.getAll().keySet())if(k.startsWith("visit:")||k.startsWith("pageTitle:"))edit.remove(k);
  edit.apply();
 }
 static void store(SharedPreferences.Editor edit,String url,String name,String folder){
  edit.putString("name:"+url,name.trim()).putString("folder:"+url,folder.trim());
 }
}
