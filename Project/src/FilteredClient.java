package io.nodi.browser;
import android.webkit.*;
import java.io.ByteArrayInputStream;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicInteger;

class FilteredClient extends WebViewClient {
 volatile boolean enabled;
 final AtomicInteger count=new AtomicInteger();
 FilteredClient(boolean block){enabled=block;}
 public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest req){
  if(!HostRules.blocked(req.getUrl().getHost(),req.isForMainFrame(),enabled))return null;
  count.incrementAndGet();
  return new WebResourceResponse("text/plain","UTF-8",204,"No Content",Collections.singletonMap("Cache-Control","no-store"),new ByteArrayInputStream(new byte[0]));
 }
}
