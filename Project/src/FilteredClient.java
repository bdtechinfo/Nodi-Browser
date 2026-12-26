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
  +"<style>body{margin:0;background:#1a1d21;color:#f2f4f6;font:500 15px/1.5 sans-serif;display:flex;align-items:center;justify-content:center;min-height:100vh;padding:24px;text-align:center}"
  +".card{max-width:360px;background:#272b31;border-radius:18px;padding:22px;border:1px solid #3c424b}"
  +"h2{margin:0 0 8px;color:#a1e3cf;font-size:18px}p{margin:0;color:#bac0ca;font-size:14px}</style></head>"
  +"<body><div class='card'><h2>VPN Kill-Switch Active</h2><p>Nodi paused network traffic because your VPN disconnected. Reconnect your VPN or turn off 'Require VPN' in VPN &amp; Network Shield, then reload.</p></div></body></html>"
 ).getBytes(StandardCharsets.UTF_8);

 volatile boolean enabled;
 volatile String lastPageUrl="";
 final AtomicInteger count=new AtomicInteger();

 FilteredClient(boolean block){enabled=block;}

 static void attachDocumentStartShield(WebView w){
  try{
   if(androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.DOCUMENT_START_SCRIPT)){
    androidx.webkit.WebViewCompat.addDocumentStartJavaScript(w,HostRules.DOCUMENT_START_JS,Collections.singleton("*"));
   }
  }catch(Throwable ignored){}
 }

 void injectCosmeticFallback(WebView v,String pageUrl){
  if(!enabled||v==null||HostRules.isSiteAllowed(pageUrl))return;
  if(Looper.myLooper()==Looper.getMainLooper())v.evaluateJavascript(HostRules.DOCUMENT_START_JS,null);
  else v.post(()->v.evaluateJavascript(HostRules.DOCUMENT_START_JS,null));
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
     app=c.getApplicationContext()!=null?c.getApplicationContext():c;
     HostRules.ensureLoaded(app);
    }
   }
  }
 }
}
