package io.nodi.browser;
import android.webkit.*;
import android.widget.*;
import android.view.*;
import android.os.*;
import android.net.*;
import java.util.*;
import static io.nodi.browser.Transfers.prefs;

final class BrowseFlow {
 final Browser b;
 BrowseFlow(Browser owner){b=owner;}
 static final class Page {
  String expected="",title="",id=UUID.randomUUID().toString();
  boolean loading,cancelled,restoring,seen,committed,collapsed;
  int scroll,serial;long resume;
 }
 final WeakHashMap<WebView,Page> pages=new WeakHashMap<>();
 Page state(WebView w){return pages.computeIfAbsent(w,x->new Page());}
 final ArrayDeque<WebView> waiting=new ArrayDeque<>();
 WebView speculative;
 long exit;
 boolean enabled(){return prefs.getBoolean("flowNavigation",true);}
 void home(){
  if(!enabled()){b.select(b.newTab());return;}
  exit=0;if(b.web.getParent()==b.frame){b.homeOverlay.add(b.web);b.select(b.web);b.session.save();}
 }
 boolean covered(WebView w){return b.homeOverlay.contains(w)||b.url(w).isEmpty();}
 void sync(){
  if(b.web==null||b.nav==null)return;
  if(!enabled()){
   b.nav.getChildAt(0).setEnabled(true);b.nav.getChildAt(0).setAlpha(1);
   b.nav.getChildAt(1).setEnabled(true);b.bars.stopping=false;
   ((ImageButton)b.nav.getChildAt(1)).setImageDrawable(b.bars.icon("nav_forward",18,b.ink));b.nav.getChildAt(1).setAlpha(1);
   b.bars.refresh.setImageDrawable(b.bars.icon("refresh",18,b.ink));b.bars.syncGo();return;
  }
  boolean home=covered(b.web),busy=!home&&state(b.web).loading;
  View back=b.nav.getChildAt(0);back.setEnabled(!home);back.setAlpha(home?.45f:1);
  ImageButton next=(ImageButton)b.nav.getChildAt(1);
  boolean can=busy||b.homeOverlay.contains(b.web)||b.web.canGoForward();
  next.setEnabled(can);next.setAlpha(can?1:.45f);
  next.setContentDescription(busy?"Stop":"Forward");next.setImageDrawable(b.bars.icon(busy?"close":"nav_forward",18,b.ink));
  b.bars.stopping=busy;
  b.bars.refresh.setImageDrawable(b.bars.icon(busy?"close":"refresh",18,b.ink));
  b.bars.refresh.setContentDescription(busy?"Stop":"Reload");b.bars.syncGo();
  if(!busy)b.loading.setVisibility(View.INVISIBLE);
 }
 boolean stop(){
  Page p=state(b.web);if(!enabled()||!p.loading||covered(b.web))return false;
  p.cancelled=true;p.loading=false;p.serial++;b.web.stopLoading();b.bars.loadedPage(b.url(b.web));sync();return true;
 }
 void begin(WebView w,String u){
  Page s=state(w);s.serial++;s.expected=u;s.loading=true;s.cancelled=s.committed=s.seen=false;
  if(w==b.web){exit=0;sync();}
 }
 boolean stale(WebView w,String u){
  Page s=state(w);
  return !b.tabs.contains(w)||s.cancelled||u==null||(!s.expected.isEmpty()&&!s.expected.equals(u)&&w.getUrl()!=null&&!u.equals(w.getUrl()));
 }
 void finished(WebView w,String u){
  Page s=state(w);if(!u.equals(s.expected)){s.expected=u;s.seen=false;}s.loading=false;s.committed=true;s.title=w.getTitle();
  if(w==b.web){display(w);sync();b.session.save();}else w.onPause();
  if(w==speculative){speculative=null;drain();}
 }
 void display(WebView w){
  Page s=state(w);if(!s.committed||s.seen||b.homeOverlay.contains(w))return;
  s.seen=true;
  if(!s.restoring&&b.safe(s.expected)&&prefs.getBoolean("saveHistory",true)&&!MediaLinks.transientUrl(s.expected)){
   b.remember("history",s.expected);if(s.title!=null&&!s.title.isEmpty())prefs.edit().putString("pageTitle:"+s.expected,s.title).apply();VisitLog.record(s.expected,s.title,false,0,0);
  }
  s.restoring=false;
  if(s.scroll>0){int y=s.scroll,serial=s.serial;w.postVisualStateCallback(serial,new WebView.VisualStateCallback(){
   public void onComplete(long id){if(s.serial==serial&&s.scroll==y&&b.tabs.contains(w)){w.scrollTo(0,y);s.scroll=0;}}
  });}
 }
 void selected(WebView w){
  exit=0;waiting.remove(w);if(w==speculative){speculative=null;drain();}
  display(w);sync();
 }
 void background(String u){
  WebView w=b.newTab();if(w==null)return;
  w.setTag(u);w.onPause();waiting.add(w);drain();
  notice("Opened in background","Switch",()->{if(b.tabs.contains(w))b.select(w);});
  b.session.save();
 }
 void drain(){
  if(speculative!=null||waiting.isEmpty()||!b.appVisible)return;
  ConnectivityManager cm=b.getSystemService(ConnectivityManager.class);
  if(cm!=null&&cm.isActiveNetworkMetered()&&cm.getRestrictBackgroundStatus()==ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED)return;
  android.app.ActivityManager.MemoryInfo m=new android.app.ActivityManager.MemoryInfo();
  b.getSystemService(android.app.ActivityManager.class).getMemoryInfo(m);if(m.lowMemory)return;
  WebView w=waiting.removeFirst();speculative=w;begin(w,b.url(w));w.loadUrl(b.url(w));
 }
 void removed(WebView w){
  waiting.remove(w);pages.remove(w);if(w==speculative){speculative=null;drain();}
 }
 void notice(String message,String action,Runnable click){
  Button btn=b.btn(message+"   ·   "+action,click);
  PopupWindow popup=new PopupWindow(btn,-2,-2,false);
  btn.setOnClickListener(v->{popup.dismiss();click.run();});
  if(!b.root.isAttachedToWindow()||b.isFinishing())return;
  popup.showAtLocation(b.root,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL,0,b.dp(80));
  btn.postDelayed(popup::dismiss,3600);
 }
 void leave(){
  long now=SystemClock.elapsedRealtime();
  if(!enabled()){b.confirmExit();return;}
  if(now>=exit){exit=now+2000;b.toast("Press Back again to exit");return;}
  exit=0;b.session.save();
  if(b.privateBehind){new Prompt.Builder(b).centered().setTitle("Close the private session and exit?").setNegativeButton("Cancel",null).setPositiveButton("Continue",(d,i)->completeExit()).show();return;}
  completeExit();
 }
 void completeExit(){
  if(prefs.getBoolean("askDownloadExit",true))for(Transfers.Task t:Transfers.tasks)if(Transfers.canPause(t)){b.confirmExit();return;}
  b.finishBrowsing();
 }
}
