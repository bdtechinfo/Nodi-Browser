package io.nodi.browser;
import android.content.Context;
import android.net.Uri;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.zip.GZIPInputStream;

final class HostRules {
 private static final Set<String> CORE_ADS=new HashSet<>(Arrays.asList(
  "doubleclick.net","googlesyndication.com","googleadservices.com","adservice.google.com",
  "adnxs.com","adsrvr.org","taboola.com","outbrain.com","criteo.com","criteo.net",
  "pubmatic.com","rubiconproject.com","openx.net","adsystem.com","amazon-adsystem.com",
  "adform.net","adroll.com","moatads.com","casalemedia.com","smartadserver.com",
  "scorecardresearch.com","advertising.com","media.net","adcolony.com","adzerk.net",
  "popads.net","popcash.net","exoclick.com","trafficjunky.net","adsterra.com",
  "propellerads.com","monetag.com","clickadu.com","hilltopads.net","mgid.com",
  "revcontent.com","juicyads.com","trafficstars.com","admaven.com","galaksion.com",
  "teads.tv","triplelift.com","sharethrough.com","indexww.com","33across.com",
  "applovin.com","unityads.unity3d.com","ironsrc.com","vungle.com","inmobi.com",
  "chartboost.com","startappservice.com","smaato.net","mintegral.com","byteoversea.com",
  "appsflyer.com","adjust.com","branch.io","kochava.com","singular.net",
  "google-analytics.com","analytics.google.com","hotjar.com","clarity.ms",
  "quantserve.com","doubleverify.com","adsafeprotected.com","2mdn.net","admeld.com"));

 private static final Set<String> SAFE_HOSTS=new HashSet<>(Arrays.asList(
  "google.com","www.google.com","gstatic.com","googleapis.com","googlevideo.com",
  "youtube.com","www.youtube.com","m.youtube.com","youtu.be","ytimg.com","ggpht.com",
  "googleusercontent.com","accounts.google.com","firebaseio.com","firebaseapp.com",
  "github.com","githubusercontent.com","raw.githubusercontent.com","cloudflare.com",
  "jsdelivr.net","unpkg.com","cdnjs.cloudflare.com","jaberit.com","www.jaberit.com",
  "blogspot.com","blogger.com","wikipedia.org","duckduckgo.com","bing.com"));

 private static final String[] THIRD_PARTY_PATTERNS={
  "/pagead/","/adsbygoogle","/adsense","/gpt.js","/pubads_impl","/ima3.js",
  "/prebid","/adserver","/adframe","/adbanner","/popunder","/pop.js",
  "/vast.xml","/vpaid","/openrtb","/banner_ad","/sponsor_ad","/adview",
  "/pixel.gif","/fbevents.js","/analytics.js","/collect?v=1&"
 };

 private static final String[] AGGRESSIVE_PATTERNS={
  "/api/stats/ads","/pagead/interaction","/youtubei/v1/player/ad_break",
  "/ad_data_204","/pcs/activeview","/ads/banner","/popunder.js","/poptrkr"
 };

 static volatile long[] HASHES=new long[0];
 static volatile Set<String> LIVE_ADS=ConcurrentHashMap.newKeySet();
 static final Set<String> ALLOW_SITES=ConcurrentHashMap.newKeySet();
 static final AtomicLong totalBlocked=new AtomicLong();
 private static final java.util.concurrent.atomic.AtomicBoolean updating=new java.util.concurrent.atomic.AtomicBoolean();
 private static volatile android.content.SharedPreferences shieldPrefs;
 private static volatile boolean loaded;
 private static final java.util.concurrent.CompletableFuture<Void> rulesReady=new java.util.concurrent.CompletableFuture<>();
 static volatile boolean playStoreCompliant;

 static boolean isPlayStoreBuild(Context c){
  if(!loaded&&c!=null)ensureLoaded(c);
  return playStoreCompliant;
 }

 static boolean isRestrictedMediaHost(String urlOrHost){
  String h=extractHost(urlOrHost);
  return h.equals("youtube.com")||h.endsWith(".youtube.com")
   ||h.equals("youtu.be")
   ||h.equals("youtube-nocookie.com")||h.endsWith(".youtube-nocookie.com")
   ||h.equals("googlevideo.com")||h.endsWith(".googlevideo.com");
 }

 static String buildDocumentStartJs(boolean aggressive,boolean blockPopups){
  StringBuilder allowJson=new StringBuilder("[");
  boolean first=true;
  for(String site:ALLOW_SITES){
   if(!first)allowJson.append(',');
   first=false;
   allowJson.append('"').append(site.replace("\\","").replace("\"","")).append('"');
  }
  allowJson.append(']');
  return "(function(){if(window.__nodiShieldLoaded)return;"
   +"const h=(location.hostname||'').toLowerCase();"
   +"const allow="+allowJson+";"
   +"for(let i=0;i<allow.length;i++){if(h===allow[i]||h.endsWith('.'+allow[i]))return;}"
   +"window.__nodiShieldLoaded=true;"
   +"const css=`ins.adsbygoogle,[id^=\"div-gpt-ad\"],[id^=\"google_ads_iframe\"],"
   +"iframe[src*=\"doubleclick.net\"],iframe[src*=\"googlesyndication.com\"],"
   +"iframe[src*=\"adnxs.com\"],iframe[src*=\"exoclick.com\"],iframe[src*=\"popads.net\"],"
   +"[data-ad-slot],[data-ad-client],[data-google-query-id],.taboola,[id^=\"taboola-\"],"
   +".OUTBRAIN,[data-widget-id^=\"outbrain\"],[id^=\"mgid\"],[class*=\"mgid-\"],"
   +".adsbox,.ad-banner,.ad-slot,.advertisement-container,[id^=\"ad_position_\"],"
   +"ytm-promoted-sparkles-web-renderer,ytm-promoted-video-renderer,ytm-companion-ad-renderer,"
   +"ytd-ad-slot-renderer,ytd-in-feed-ad-layout-renderer,ytd-banner-promo-renderer,"
   +".ytp-ad-overlay-container,.ytp-ad-message-container,.ytp-ad-image-overlay"
   +"{display:none!important;visibility:hidden!important;height:0!important;min-height:0!important;margin:0!important;padding:0!important;pointer-events:none!important}`;"
   +"function injectStyle(){if(document.getElementById('nodi-adshield-css'))return;"
   +"const root=document.head||document.documentElement;if(!root)return;"
   +"const s=document.createElement('style');s.id='nodi-adshield-css';s.textContent=css;root.appendChild(s);}"
   +"injectStyle();document.addEventListener('DOMContentLoaded',injectStyle,{once:true});"
   +"window.adsbygoogle=window.adsbygoogle||{loaded:true,push:function(){}};"
   +(blockPopups?"const origOpen=window.open;window.open=function(u,t,f){const s=String(u||'').toLowerCase();const active=navigator.userActivation?navigator.userActivation.isActive:true;if(!active||/doubleclick|googlesyndication|popads|popcash|propeller|adsterra|exoclick|clickadu|monetag|popunder/.test(s))return null;return origOpen?origOpen.apply(this,arguments):null;};":"")
   +(aggressive&&!playStoreCompliant?"if(/(^|\\.)youtube\\.com$/.test(h)){let queued=0,changed=null,bound=null;const restore=()=>{if(!changed)return;const [v,m,r]=changed;changed=null;if(v.playbackRate===16)v.playbackRate=r;if(v.muted)v.muted=m;};const skipYt=()=>{queued=0;if(document.hidden)return;const p=document.querySelector('#movie_player.ad-showing,#movie_player.ad-interrupting,.html5-video-player.ad-showing');if(!p){restore();return;}const v=p.querySelector('video');if(v){if(!changed||changed[0]!==v){restore();changed=[v,v.muted,v.playbackRate];}v.muted=true;if(isFinite(v.duration)&&v.duration>0&&v.duration<180)v.currentTime=v.duration;else v.playbackRate=16;}const b=p.querySelector('.ytp-ad-skip-button,.ytp-ad-skip-button-modern,.ytp-skip-ad-button,.ytp-ad-overlay-close-button');if(b)b.click();};const schedule=()=>{if(!queued&&!document.hidden)queued=setTimeout(skipYt,140);};const obs=new MutationObserver(schedule);const bindPlayer=()=>{obs.disconnect();if(document.hidden){clearTimeout(queued);queued=0;restore();return;}const pl=document.getElementById('movie_player')||document.querySelector('.html5-video-player');if(pl){bound=pl;obs.observe(pl,{attributes:true,attributeFilter:['class']});schedule();}};document.addEventListener('visibilitychange',bindPlayer);document.addEventListener('DOMContentLoaded',bindPlayer,{once:true});window.addEventListener('yt-navigate-finish',bindPlayer);document.addEventListener('loadedmetadata',()=>{if(!bound||!bound.isConnected)bindPlayer();schedule();},true);bindPlayer();}":"")
   +"})();";
 }

 static synchronized void ensureLoaded(Context c){
  if(loaded||c==null)return;
  try{
   playStoreCompliant=c.getPackageManager().resolveContentProvider(c.getPackageName()+".update",0)==null;
  }catch(Exception ignored){playStoreCompliant=false;}
  shieldPrefs=c.getSharedPreferences("nodi",0);
  if(shieldPrefs!=null){
   totalBlocked.set(shieldPrefs.getLong("blockedTotal",0L));
   String rawAllow=shieldPrefs.getString("ad_allow","");
   if(!rawAllow.isEmpty()){
    for(String item:rawAllow.split(",")){
     String clean=normalizeHost(item);
     if(!clean.isEmpty())ALLOW_SITES.add(clean);
    }
   }
  }
  // Decide the distribution track before any WebView can inject scripts.
  // Inflate the large rule table only once per process, outside the UI thread.
  Context app=c.getApplicationContext();
  new Thread(()->{
   try{loadTables(app);}
   finally{rulesReady.complete(null);}
  },"Nodi-HostRules").start();
  loaded=true;
 }

 static void whenReady(Runnable callback){
  if(!rulesReady.isDone())rulesReady.thenRun(callback);
 }

 static void awaitRules(){
  if(loaded&&!rulesReady.isDone())rulesReady.join();
 }

 private static void loadTables(Context c){
  try(InputStream raw=c.getAssets().open("adblock.dat")){
   DataInputStream head=new DataInputStream(raw);
   int count=head.readInt();
   if(count>0&&count<1000000){
    try(DataInputStream gz=new DataInputStream(new BufferedInputStream(new GZIPInputStream(head,32768),32768))){
     long[] arr=new long[count];
     for(int i=0;i<count;i++)arr[i]=gz.readLong();
     HASHES=arr;
    }
   }
  }catch(Exception ignored){}
  File live=new File(c.getFilesDir(),"adblock_live.txt");
  if(live.exists())loadLiveFile(live);
 }

 private static void loadLiveFile(File f){
  try(BufferedReader br=new BufferedReader(new FileReader(f))){
   String line;
   while((line=br.readLine())!=null){
    String h=normalizeHost(line);
    if(!h.isEmpty()&&!SAFE_HOSTS.contains(h))LIVE_ADS.add(h);
   }
  }catch(Exception ignored){}
 }

 static int activeRuleCount(){
  int n=HASHES.length+LIVE_ADS.size();
  return n>0?n:CORE_ADS.size();
 }

 static void recordBlock(){
  long v=totalBlocked.incrementAndGet();
  if(shieldPrefs!=null&&(v%5==0||v<15)){
   shieldPrefs.edit().putLong("blockedTotal",v).apply();
  }
 }

 static void flushStats(){
  if(shieldPrefs!=null)shieldPrefs.edit().putLong("blockedTotal",totalBlocked.get()).apply();
 }

 static String extractHost(String urlOrHost){
  if(urlOrHost==null)return "";
  String s=urlOrHost.trim();
  int scheme=s.indexOf("://");
  if(scheme>=0)s=s.substring(scheme+3);
  int slash=s.indexOf('/');
  if(slash>=0)s=s.substring(0,slash);
  int q=s.indexOf('?');
  if(q>=0)s=s.substring(0,q);
  int colon=s.indexOf(':');
  if(colon>=0)s=s.substring(0,colon);
  return normalizeHost(s);
 }

 static int parsePort(String s){
  try{
   int p=Integer.parseInt(s);
   return (p>=1&&p<=65535)?p:-1;
  }catch(Exception e){return -1;}
 }

 static String normalizeHost(String host){
  if(host==null)return "";
  String h=host.trim().toLowerCase(Locale.ROOT);
  if(h.endsWith("."))h=h.substring(0,h.length()-1);
  return h;
 }

 static boolean isSiteAllowed(String pageUrlOrHost){
  if(pageUrlOrHost==null||pageUrlOrHost.isEmpty()||ALLOW_SITES.isEmpty())return false;
  String h=extractHost(pageUrlOrHost);
  while(!h.isEmpty()){
   if(ALLOW_SITES.contains(h))return true;
   int dot=h.indexOf('.');
   if(dot<0)break;
   h=h.substring(dot+1);
  }
  return false;
 }

 static void setSiteAllowed(String pageUrlOrHost,boolean allow){
  if(pageUrlOrHost==null)return;
  String h=extractHost(pageUrlOrHost);
  if(h.startsWith("www."))h=h.substring(4);
  if(h.isEmpty())return;
  if(allow)ALLOW_SITES.add(h);
  else ALLOW_SITES.remove(h);
  if(shieldPrefs!=null){
   StringBuilder sb=new StringBuilder();
   for(String s:ALLOW_SITES){if(sb.length()>0)sb.append(',');sb.append(s);}
   shieldPrefs.edit().putString("ad_allow",sb.toString()).apply();
  }
 }

 static long fnv1a64(String s){
  long h=0xcbf29ce484222325L;
  for(int i=0,len=s.length();i<len;i++){
   h^=(s.charAt(i)&0xff);
   h*=0x100000001b3L;
  }
  return h;
 }

 private static boolean domainInSet(String host){return domainInSet(host,true);}
 private static boolean domainInSet(String host,boolean live){
  long[] table=HASHES;
  while(!host.isEmpty()){
   if(SAFE_HOSTS.contains(host))return false;
   if(CORE_ADS.contains(host)||(live&&LIVE_ADS.contains(host)))return true;
   if(table.length>0&&Arrays.binarySearch(table,fnv1a64(host))>=0)return true;
   int dot=host.indexOf('.');
   if(dot<0)break;
   host=host.substring(dot+1);
  }
  return false;
 }

 /** Exact backward-compatible method tested by FeaturesCheck. */
 static boolean blocked(String host,boolean main,boolean enabled){
  if(main||!enabled||host==null)return false;
  host=normalizeHost(host);
  if(host.isEmpty())return false;
  return domainInSet(host);
 }

 static boolean sameRoot(String a,String b){
  if(a.isEmpty()||b.isEmpty())return false;
  if(a.equals(b)||a.endsWith("."+b)||b.endsWith("."+a))return true;
  String[] pa=a.split("\\."),pb=b.split("\\.");
  if(pa.length>=2&&pb.length>=2){
   return pa[pa.length-1].equals(pb[pb.length-1])&&pa[pa.length-2].equals(pb[pb.length-2]);
  }
  return false;
 }

 private static final String[] POPUP_HOSTS={"popads.net","popcash.net","propellerads.com","adsterra.com","clickadu.com","exoclick.com","hilltopads.net","monetag.com"};
 private static boolean isPopupHost(String host){
  for(String domain:POPUP_HOSTS)if(host.equals(domain)||host.endsWith("."+domain))return true;
  return false;
 }

 static boolean blockedRequest(Uri uri,String pageUrl,boolean main,boolean enabled,boolean aggressive){
  if(!enabled||uri==null)return false;
  String host=normalizeHost(uri.getHost());
  if(host.isEmpty())return false;
  if(isSiteAllowed(pageUrl))return false;
  if(main){
   if(!aggressive)return false;
   // Block known malicious popunder main-frame navigations in aggressive mode only when third-party triggered
   return pageUrl!=null&&!pageUrl.isEmpty()&&!sameRoot(host,normalizeHost(Uri.parse(pageUrl).getHost()))
    &&isPopupHost(host);
  }
  if(domainInSet(host))return true;
  String full=uri.toString().toLowerCase(Locale.ROOT);
  // Never block actual video playback streams
  if(full.contains("videoplayback")||full.endsWith(".m3u8")||full.endsWith(".ts")||full.endsWith(".mp4"))return false;
  String pageHost=pageUrl!=null?normalizeHost(Uri.parse(pageUrl).getHost()):"";
  boolean thirdParty=!pageHost.isEmpty()&&!sameRoot(host,pageHost);
  if(thirdParty){
   for(String pat:THIRD_PARTY_PATTERNS)if(full.contains(pat))return true;
  }
  if(aggressive){
   for(String pat:AGGRESSIVE_PATTERNS){
    if(playStoreCompliant&&pat.contains("youtubei"))continue;
    if(full.contains(pat))return true;
   }
  }
  return false;
 }

 interface UpdateCallback{void done(boolean ok,int totalRules,String message);}

 static void updateLiveFilters(Context c,UpdateCallback cb){
  if(!updating.compareAndSet(false,true)){
   cb.done(false,activeRuleCount(),"Update already in progress…");
   return;
  }
  new Thread(()->{
   try{
    ensureLoaded(c);
    awaitRules();
    if(NetworkShield.shouldBlockWithoutVpn(c))throw new IOException("VPN required");
    int added=0;
    HttpURLConnection conn=(HttpURLConnection)new URL("https://pgl.yoyo.org/adservers/serverlist.php?hostformat=nohtml&showintro=0&mimetype=plaintext").openConnection();
    try{
    conn.setInstanceFollowRedirects(false);
    conn.setConnectTimeout(10000);conn.setReadTimeout(12000);
    conn.setRequestProperty("User-Agent","NodiBrowser/Android");
    if(conn.getResponseCode()!=200)throw new IOException("HTTP "+conn.getResponseCode());
    Set<String> fresh=new TreeSet<>();
    int count=0,chars=0;
    if(conn.getContentLengthLong()>4194304)throw new IOException("Filter list too large");
    try(BufferedReader br=new BufferedReader(new InputStreamReader(conn.getInputStream(),"UTF-8"))){
     String line;
     while((line=br.readLine())!=null){
      if((chars+=line.length()+1)>4194304||line.length()>2048)throw new IOException("Filter list too large");
      String h=normalizeHost(line.split("#",2)[0].trim());
      if(h.length()>253||!h.matches("(?i)(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z]{2,63}"))continue;
      count++;
      if(!SAFE_HOSTS.contains(h)&&!domainInSet(h,false)&&fresh.add(h)&&!LIVE_ADS.contains(h))added++;
     }
    }
    if(count<100||NetworkShield.shouldBlockWithoutVpn(c))throw new IOException("Incomplete update");
    File out=new File(c.getFilesDir(),"adblock_live.txt");
    File tmp=File.createTempFile("filters",".tmp",c.getFilesDir());
    try{
     try(BufferedWriter bw=new BufferedWriter(new FileWriter(tmp))){
      for(String h:fresh){bw.write(h);bw.newLine();}
     }
     java.nio.file.Files.move(tmp.toPath(),out.toPath(),java.nio.file.StandardCopyOption.ATOMIC_MOVE,java.nio.file.StandardCopyOption.REPLACE_EXISTING);
    }finally{tmp.delete();}
    Set<String> next=ConcurrentHashMap.newKeySet();
    next.addAll(fresh);LIVE_ADS=next;
    if(shieldPrefs!=null)shieldPrefs.edit().putLong("adblockUpdatedAt",System.currentTimeMillis()).apply();
    final int addedCount=added;
    cb.done(true,activeRuleCount(),addedCount>0?("Updated • +"+addedCount+" new rules"):"Filters are already up to date");
    }finally{conn.disconnect();}
   }catch(Exception e){
    cb.done(false,activeRuleCount(),"Update failed • "+e.getClass().getSimpleName());
   }finally{
    updating.set(false);
   }
  }).start();
 }
}
