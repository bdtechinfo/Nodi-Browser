package io.nodi.browser;
import java.net.URI;
import java.util.*;
/** Short-lived, bounded per-tab record of media candidates. Never persist headers or cookies. */
final class MediaLinks {
 private String page;
 private final LinkedHashSet<String> recent=new LinkedHashSet<>();
 static boolean initSegment(String link){
  try{
   String path=new URI(link).getPath();
   return path!=null&&path.substring(path.lastIndexOf('/')+1).matches("(?i)init(?:[-_.](?:v|a|video|audio|track)?[0-9]+)*[.](mp4|m4s)");
  }catch(Exception ignored){return false;}
 }
 // Avoid automatic persistence of common signed and authentication URLs.
 static boolean transientUrl(String link){
  if(link==null||link.isEmpty())return false;
  try{
   URI uri=new URI(link);
   if(uri.getRawUserInfo()!=null)return true;
   for(String source:new String[]{uri.getQuery(),uri.getFragment()}){
    if(source==null)continue;
    for(String field:source.split("[?&;]")){
     int i=field.indexOf('=');
     if(i>0&&field.substring(0,i).toLowerCase(Locale.ROOT).matches(
      "(?:access_token|refresh_token|id_token|token|auth|authorization|signature|sig|x-amz-signature|x-goog-signature|api_key|apikey|password|sessionid|jwt|code)"))return true;
    }
   }
   return false;
  }catch(Exception invalid){return true;}
 }
 static boolean secure(String link){
  if(link==null||link.length()>8192||!link.startsWith("https://"))return false;
  try{URI u=new URI(link);return u.getHost()!=null&&u.getUserInfo()==null;}
  catch(Exception ignored){return false;}
 }
 void reset(String url){page=url;recent.clear();}
 void add(String document,String url){
  if(document==null||url==null)return;
  if(!document.equals(page))reset(document);
  int cut=url.indexOf('?');String path=cut<0?url:url.substring(0,cut);
  int dot=path.lastIndexOf('.');
  if(dot<0||path.length()-dot>6)return;
  String ext=path.substring(dot+1).toLowerCase(Locale.ROOT);
  if(!ext.equals("mpd")&&!ext.equals("m3u8")&&(!Filespec.types.getOrDefault(ext,"").startsWith("video/")||Filespec.types.get(ext).equals("video/mp2t")))return;
  if(!secure(url))return;
  recent.remove(url);recent.add(url);
  if(recent.size()>12)recent.remove(recent.iterator().next());
 }
 List<String> current(String document){
  if(!Objects.equals(document,page))return Collections.emptyList();
  List<String> result=new ArrayList<>(recent);Collections.reverse(result);return result;
 }
}
