package io.nodi.browser;
import android.content.*;
import java.util.*;
import static io.nodi.browser.Transfers.prefs;

/** Keep the active library readable by the original local readers. Switch all keys in one editor. */
final class LocalProfile {
 static final String OWNER="localLibraryOwner1";
 static final Set<String> KEYS=new HashSet<>(Arrays.asList("history","marks","later","submitted","visits1","playback1",
  "homeShortcuts","homeShortcutsHidden","emptyFolders","tabs","active","tabsSavedAt","tabMeta","tabSchema","closed"));
 static boolean scoped(String k){
  return KEYS.contains(k)||k.startsWith("visit:")||k.startsWith("name:")||k.startsWith("folderId:")||k.startsWith("folder:")||k.startsWith("opened:")||k.startsWith("pageTitle:");
 }
 static String current(Context c){
  String uid=CloudAccount.store(c).getString("uid","");
  return uid.isEmpty()?"guest":"account."+android.util.Base64.encodeToString(uid.getBytes(java.nio.charset.StandardCharsets.UTF_8),android.util.Base64.URL_SAFE|android.util.Base64.NO_WRAP);
 }
 static void copy(SharedPreferences.Editor edit,String key,Object value){
  if(value instanceof String)edit.putString(key,(String)value);
  else if(value instanceof Long)edit.putLong(key,(Long)value);
  else if(value instanceof Integer)edit.putInt(key,(Integer)value);
  else throw new IllegalStateException("Unsupported library record");
 }
 static synchronized void activate(String next){
  String old=prefs.getString(OWNER,"");
  if(old.equals(next))return;
  SharedPreferences.Editor edit=prefs.edit();
  if(!old.isEmpty()){
   String from="profile1:"+old+":",to="profile1:"+next+":";
   Map<String,?> all=prefs.getAll();
   for(String key:all.keySet())if(scoped(key)){copy(edit,from+key,all.get(key));edit.remove(key);}
   for(String key:all.keySet())if(key.startsWith(to)&&scoped(key.substring(to.length()))){
    copy(edit,key.substring(to.length()),all.get(key));edit.remove(key);
   }
  }
  edit.putString(OWNER,next).apply();
 }
}
