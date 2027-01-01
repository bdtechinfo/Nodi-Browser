package io.nodi.browser;

import android.net.Uri;
import android.webkit.WebView;
import androidx.webkit.JavaScriptReplyProxy;
import androidx.webkit.WebMessageCompat;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;
import java.util.*;
import java.util.concurrent.CopyOnWriteArraySet;
import org.json.JSONArray;

/** Cross-origin players cannot use the main page prompt or expose their DOM to it. */
final class FramePlayer {
 private static final Map<WebView,Set<JavaScriptReplyProxy>> REPLIES=Collections.synchronizedMap(new WeakHashMap<>());

 static String modeReply(Browser b){
  int mode=Browser.option("player_mode",1,3);
  return (mode==0?"auto":mode==1?"always":"off")+","+!b.motion();
 }

 static void broadcastMode(Browser b,WebView view){
  Set<JavaScriptReplyProxy> set=REPLIES.get(view);
  if(set==null||set.isEmpty())return;
  String msg=modeReply(b);
  for(JavaScriptReplyProxy proxy:set){
   try{proxy.postMessage(msg);}catch(RuntimeException stale){set.remove(proxy);}
  }
 }

 static void clear(WebView view){
  REPLIES.remove(view);
 }

 static boolean handleMessage(Browser b,WebView w,MediaLinks media,String token,
                              String rawData,Uri origin,boolean isMainFrame,JavaScriptReplyProxy reply){
  if(isMainFrame||origin==null||!"https".equals(origin.getScheme())||origin.getHost()==null
     ||b.isDestroyed()||b.isFinishing())return false;
  String page=b.url(w);
  if(!b.safe(page)||rawData==null||rawData.length()>110000||!rawData.startsWith(token))return false;
  boolean play=HostRules.isPlayStoreBuild(b);
  if(play&&(HostRules.isRestrictedMediaHost(page)||HostRules.isRestrictedMediaHost(origin.getHost())))return false;
  if(reply!=null)REPLIES.computeIfAbsent(w,k->new CopyOnWriteArraySet<>()).add(reply);
  String data=rawData.substring(token.length());
  if(data.equals("mode")){
   if(reply!=null)try{reply.postMessage(modeReply(b));}catch(RuntimeException ignored){}
   return true;
  }
  int mode=Browser.option("player_mode",1,3);
  if(mode==2||w!=b.web||!b.appVisible)return false;
  if(data.equals("protected")){b.toast("Protected playback cannot be downloaded");return true;}
  if(!data.startsWith("["))return false;
  LinkedHashSet<String> links=new LinkedHashSet<>();
  try{
   JSONArray list=new JSONArray(data);
   for(int i=0;i<Math.min(12,list.length());i++){
    String u=list.optString(i);
    if(MediaLinks.secure(u)&&!MediaLinks.initSegment(u)&&(!play||!HostRules.isRestrictedMediaHost(u)))links.add(u);
   }
  }catch(org.json.JSONException invalid){return false;}
  if(links.isEmpty()&&media!=null)links.addAll(media.current(page));
  links.removeIf(u->MediaLinks.initSegment(u)||play&&HostRules.isRestrictedMediaHost(u));
  // Never start a transfer automatically from a cross-origin frame; always inspect via showMedia sheet.
  b.showMedia(w,new ArrayList<>(links),()->{
   if(reply!=null)try{reply.postMessage("rescan");}catch(RuntimeException gone){b.toast("Play the video again");}
  });
  return true;
 }

 static void attach(Browser b,WebView view,MediaLinks media){
  if(b.playerScript==null)return;
  try{
   if(!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
      ||!WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER))return;
   Set<String> origins=Collections.singleton("*");
   String token=UUID.randomUUID().toString();
   WebViewCompat.addWebMessageListener(view,"nodiFramePlayer",origins,(w,msg,origin,main,reply)->{
    if(msg.getType()!=WebMessageCompat.TYPE_STRING)return;
    handleMessage(b,w,media,token,msg.getData(),origin,main,reply);
   });
   String js="(()=>{if(window===window.top||location.protocol!=='https:'||!window.nodiFramePlayer)return;"
    +"const channel=window.nodiFramePlayer,post=channel.postMessage.bind(channel);let started=false;"
    +"const nodiFrameSession={send:v=>post('"+token+"'+v)};"
    +"channel.onmessage=e=>{if(e.data==='rescan'){if(nodiFrameSession.rescan)nodiFrameSession.rescan();return;}"
    +"const [mode,still]=e.data.split(',');if(!started&&mode!=='off'){started=true;\n"
    +b.playerScript+"\n}if(window.__nodiMode)window.__nodiMode(mode,still==='true');};"
    +"const check=e=>{if(e&&e.target instanceof HTMLVideoElement)nodiFrameSession.send('mode');};"
    +"for(const ev of ['play','playing','loadedmetadata','canplay'])document.addEventListener(ev,check,true);"
    +"const probe=()=>{if(document.querySelector('video'))nodiFrameSession.send('mode');};"
    +"document.addEventListener('DOMContentLoaded',probe,{once:true});"
    +"window.addEventListener('pageshow',probe);"
    +"if(window.MutationObserver){const mo=new MutationObserver(()=>{if(started){mo.disconnect();return;}probe();});"
    +"const startMo=()=>{if(document.documentElement)mo.observe(document.documentElement,{childList:true,subtree:true});};"
    +"if(document.documentElement)startMo();else document.addEventListener('DOMContentLoaded',startMo,{once:true});}"
    +"})();";
   WebViewCompat.addDocumentStartJavaScript(view,js,origins);
  }catch(RuntimeException|LinkageError unavailable){/* Older WebViews retain main-frame playback. */}
 }
}
