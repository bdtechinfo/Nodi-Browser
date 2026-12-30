package io.nodi.browser;
import android.net.Uri;
import android.os.Looper;
import android.webkit.*;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

class FilteredClient extends WebViewClient {
 private static final Map<String,String> NO_STORE=Collections.singletonMap("Cache-Control","no-store");
 private static final byte[] GIF_1X1={
  71,73,70,56,57,97,1,0,1,0,-128,0,0,0,0,0,-1,-1,-1,33,-7,4,1,0,0,0,0,44,0,0,0,0,1,0,1,0,0,2,2,68,1,0,59
 };
 private static final byte[] JS_STUB="window.adsbygoogle=window.adsbygoogle||{loaded:true,push:function(){}};window.googletag=window.googletag||{cmd:[]};".getBytes(StandardCharsets.UTF_8);
 private static final byte[] VPN_BLOCK_HTML=(
  "<!doctype html><html><head><meta name='viewport' content='width=device-width,initial-scale=1'>"
  +"<style>body{margin:0;background:radial-gradient(circle at 50% 35%,#1d3135,#13191e 72%);color:#f2f4f6;font:500 15px/1.5 system-ui,sans-serif;display:flex;align-items:center;justify-content:center;min-height:100vh;padding:24px;text-align:center}"
  +".card{max-width:360px;background:rgba(36,46,52,.72);backdrop-filter:blur(16px) saturate(150%);-webkit-backdrop-filter:blur(16px) saturate(150%);border-radius:20px;padding:24px;border:1px solid rgba(109,242,206,.28);box-shadow:0 12px 36px rgba(0,0,0,.38),inset 0 1px 0 rgba(255,255,255,.18);transition:opacity .26s ease,transform .26s cubic-bezier(.16,1,.3,1)}"
  +"@starting-style{.card{opacity:0;transform:translateY(12px)}}"
  +"@media(prefers-reduced-motion:reduce){.card{transition:none}}"
  +"h2{margin:0 0 8px;color:#6df2ce;font-size:18px}p{margin:0;color:#c5d0d8;font-size:14px}</style></head>"
  +"<body><div class='card'><h2>VPN Kill-Switch Active</h2><p>Nodi paused network traffic because your VPN disconnected. Reconnect your VPN or turn off 'Require VPN' in VPN &amp; Network Shield, then reload.</p></div></body></html>"
 ).getBytes(StandardCharsets.UTF_8);

 volatile boolean enabled;
 volatile String lastPageUrl="";
 private String lastHttpFallback="";
 final AtomicInteger count=new AtomicInteger();
 private androidx.webkit.ScriptHandler startScript;

 FilteredClient(boolean block){enabled=block;}

 @Override public void onReceivedError(WebView view,WebResourceRequest req,WebResourceError err){
  if(req==null||!req.isForMainFrame()||view==null)return;
  String failed=req.getUrl()==null?"":req.getUrl().toString();
  int code=err==null?0:err.getErrorCode();
  String desc=err==null||err.getDescription()==null?"Connection failed":err.getDescription().toString();
  if(failed.startsWith("https://")&&(code==ERROR_CONNECT||code==ERROR_FAILED_SSL_HANDSHAKE||desc.contains("ERR_CONNECTION_REFUSED"))){
   String httpUrl="http://"+failed.substring(8);
   if(!httpUrl.equals(lastHttpFallback)){
    lastHttpFallback=httpUrl;
    view.post(()->view.loadUrl(httpUrl));
    return;
   }
  }
  String escUrl=failed.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;");
  String host="";try{String h=Uri.parse(failed).getHost();if(h!=null)host=h;}catch(Throwable ignored){}
  String escHost=(host.isEmpty()?failed:host).replace("&","&amp;").replace("<","&lt;").replace(">","&gt;");
  String escDesc=desc.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;");
  String html="<!doctype html><html><head><meta name='viewport' content='width=device-width,initial-scale=1'>"
   +"<style>*{box-sizing:border-box}body{margin:0;background:radial-gradient(circle at 50% 24%,#192b2e,#10151a 72%);color:#eef4f6;font:400 15px/1.55 system-ui,-apple-system,sans-serif;display:flex;align-items:center;justify-content:center;min-height:100vh;padding:24px}"
   +".wrap{max-width:340px;width:100%;text-align:center}"
   +".ic{width:54px;height:54px;margin:0 auto 18px;border-radius:16px;background:rgba(109,242,206,.1);border:1px solid rgba(109,242,206,.22);display:flex;align-items:center;justify-content:center}"
   +"h1{margin:0 0 6px;font-size:19px;font-weight:600;letter-spacing:-.01em;color:#f4f8fa}"
   +".host{margin:0 0 10px;font-size:13px;color:#8fa3ae;word-break:break-word}"
   +".code{display:inline-block;padding:4px 10px;border-radius:999px;background:rgba(255,255,255,.05);border:1px solid rgba(255,255,255,.08);font-family:ui-monospace,monospace;font-size:11px;color:#9eb3be;margin-bottom:22px}"
   +".row{display:flex;gap:10px;justify-content:center}"
   +"a.btn{flex:1;padding:11px 16px;border-radius:999px;text-decoration:none;font-weight:600;font-size:14px;transition:transform .14s ease}"
   +"a.btn:active{transform:scale(.97)}"
   +"a.pri{background:#6df2ce;color:#07231f}a.sec{background:rgba(255,255,255,.07);color:#dce7ec;border:1px solid rgba(255,255,255,.1)}</style></head>"
   +"<body><div class='wrap'><div class='ic'><svg width='24' height='24' viewBox='0 0 24 24' fill='none' stroke='#6df2ce' stroke-width='1.8' stroke-linecap='round' stroke-linejoin='round'><circle cx='12' cy='12' r='9'/><path d='M3.6 9h16.8M3.6 15h16.8M12 3a14.5 14.5 0 0 0 0 18M12 3a14.5 14.5 0 0 1 0 18'/><path d='M4 4l16 16' stroke='#f87171'/></svg></div>"
   +"<h1>Can't reach this page</h1><p class='host'>"+escHost+"</p><div class='code'>"+escDesc+"</div>"
   +"<div class='row'><a class='btn sec' href='javascript:history.back()'>Back</a><a class='btn pri' href=\""+escUrl+"\">Retry</a></div></div></body></html>";
  view.loadDataWithBaseURL(failed,html,"text/html","UTF-8",failed);
 }

 static void attachDocumentStartShield(WebView w){
  if(w==null)return;
  WebViewClient wc=w.getWebViewClient();
  if(wc instanceof FilteredClient)((FilteredClient)wc).syncDocumentStart(w);
 }

 void syncDocumentStart(WebView w){
  if(w==null)return;
  try{
   if(startScript!=null){startScript.remove();startScript=null;}
   if(!enabled)return;
   if(androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.DOCUMENT_START_SCRIPT)){
    boolean agg=Transfers.prefs==null||Transfers.prefs.getBoolean("blockAggressive",true);
    boolean pop=Transfers.prefs==null||Transfers.prefs.getBoolean("blockPopups",true);
    startScript=androidx.webkit.WebViewCompat.addDocumentStartJavaScript(w,HostRules.buildDocumentStartJs(agg,pop),Collections.singleton("*"));
   }
  }catch(Throwable ignored){}
 }

 void injectCosmeticFallback(WebView v,String pageUrl){
  if(!enabled||v==null||HostRules.isSiteAllowed(pageUrl))return;
  boolean agg=Transfers.prefs==null||Transfers.prefs.getBoolean("blockAggressive",true);
  boolean pop=Transfers.prefs==null||Transfers.prefs.getBoolean("blockPopups",true);
  final String js=HostRules.buildDocumentStartJs(agg,pop);
  if(Looper.myLooper()==Looper.getMainLooper())v.evaluateJavascript(js,null);
  else v.post(()->v.evaluateJavascript(js,null));
 }

 public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest req){
  ContextHolder.initFrom(v);
  if(ContextHolder.app!=null&&NetworkShield.shouldBlockWithoutVpn(ContextHolder.app)){
   if(req.isForMainFrame()){
    return new WebResourceResponse("text/html","UTF-8",503,"VPN Required",NO_STORE,new ByteArrayInputStream(VPN_BLOCK_HTML));
   }
   return new WebResourceResponse("text/plain","UTF-8",204,"VPN Required",NO_STORE,new ByteArrayInputStream(new byte[0]));
  }
  Uri u=req.getUrl();
  // WebView intercepts on a worker. Keep first requests protected during cold start.
  if(enabled&&Looper.myLooper()!=Looper.getMainLooper())HostRules.awaitRules();
  boolean aggressive=Transfers.prefs!=null&&Transfers.prefs.getBoolean("blockAggressive",true);
  if(!HostRules.blockedRequest(u,lastPageUrl,req.isForMainFrame(),enabled,aggressive))return null;
  count.incrementAndGet();
  HostRules.recordBlock();
  String path=u.getPath()==null?"":u.getPath().toLowerCase(Locale.ROOT);
  String accept=req.getRequestHeaders()!=null?req.getRequestHeaders().get("Accept"):"";
  if(accept==null)accept="";
  if(path.endsWith(".js")||accept.contains("javascript")){
   return new WebResourceResponse("application/javascript","UTF-8",200,"OK",NO_STORE,new ByteArrayInputStream(JS_STUB));
  }
  if(path.endsWith(".css")||accept.contains("text/css")){
   return new WebResourceResponse("text/css","UTF-8",200,"OK",NO_STORE,new ByteArrayInputStream(new byte[0]));
  }
  if(path.endsWith(".gif")||path.endsWith(".png")||path.endsWith(".jpg")||path.endsWith(".webp")||accept.startsWith("image/")){
   return new WebResourceResponse("image/gif",null,200,"OK",NO_STORE,new ByteArrayInputStream(GIF_1X1));
  }
  if(accept.contains("text/html")){
   return new WebResourceResponse("text/html","UTF-8",200,"OK",NO_STORE,new ByteArrayInputStream(new byte[0]));
  }
  return new WebResourceResponse("text/plain","UTF-8",204,"No Content",NO_STORE,new ByteArrayInputStream(new byte[0]));
 }

 static final class ContextHolder {
  static volatile android.content.Context app;
  static void initFrom(WebView v){
   if(app==null&&v!=null){
    android.content.Context c=v.getContext();
    if(c!=null){
     HostRules.ensureLoaded(c);
     app=c.getApplicationContext()!=null?c.getApplicationContext():c;
    }
   }
  }
 }
}
