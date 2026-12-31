package io.nodi.browser;
import android.app.*;
import android.app.job.*;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import org.json.*;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

public final class UpdateJob extends JobService {
 static final String REPO="bdtechinfo/Nodi-Browser", CHANNEL="app_updates";
 static final int PERIODIC=181, START=182, NOTICE=183;
 static final ExecutorService worker=Executors.newSingleThreadExecutor();
 static final AtomicBoolean downloading=new AtomicBoolean();
 static SharedPreferences state(Context c){return c.getSharedPreferences("updates",0);}
 static boolean enabled(Context c){return c.getSharedPreferences("nodi",0).getBoolean("updates",true);}
 static boolean available(Context c){
  try{return c.getPackageManager().resolveContentProvider(c.getPackageName()+".update",0)!=null;}
  catch(RuntimeException unavailable){return false;}
 }
 static void schedule(Browser b){
  if(!available(b))return;
  readyVersion(b);
  JobScheduler jobs=b.getSystemService(JobScheduler.class);
  if(jobs==null)return;
  if(!enabled(b)){
   jobs.cancel(PERIODIC);jobs.cancel(START);
   NotificationManager nm=b.getSystemService(NotificationManager.class);
   if(nm!=null)nm.cancel(NOTICE);
   return;
  }
  ComponentName target=new ComponentName(b,UpdateJob.class);
  if(jobs.getPendingJob(PERIODIC)==null)
   jobs.schedule(new JobInfo.Builder(PERIODIC,target).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
     .setPersisted(true).setPeriodic(2*3600000L).build());
  if(System.currentTimeMillis()-state(b).getLong("checked",0)>3600000L&&jobs.getPendingJob(START)==null)
   jobs.schedule(new JobInfo.Builder(START,target).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build());
 }
 static void permission(Browser b,boolean ask){
  if(Build.VERSION.SDK_INT>=33&&enabled(b)&&b.checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0
    &&(ask||!state(b).getBoolean("asked",false))){
   state(b).edit().putBoolean("asked",true).apply();
   b.requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},18);
  }
 }
 final Map<JobParameters,Future<?>> jobs=new HashMap<>();
 public boolean onStartJob(JobParameters p){
  jobs.put(p,worker.submit(()->{
   boolean retry=false;
   try{
    if(enabled(this)){
     Release r=latest(this);
     if(r!=null&&enabled(this)&&!Thread.currentThread().isInterrupted())notifyRelease(r);
    }
   }catch(Exception unavailable){retry=p.getJobId()==START;}
   final boolean again=retry;
   new android.os.Handler(getMainLooper()).post(()->{if(jobs.remove(p)!=null)jobFinished(p,again);});
  }));
  return true;
 }
 public boolean onStopJob(JobParameters p){Future<?> f=jobs.remove(p);if(f!=null)f.cancel(true);return enabled(this);}
 void notifyRelease(Release r){
  NotificationManager nm=getSystemService(NotificationManager.class);
  nm.createNotificationChannel(new NotificationChannel(CHANNEL,"App updates",NotificationManager.IMPORTANCE_DEFAULT));
  if(!nm.areNotificationsEnabled()||r.version.equals(state(this).getString("notified","")))return;
  PendingIntent pi=PendingIntent.getActivity(this,NOTICE,new Intent(this,Browser.class).setAction("io.nodi.browser.UPDATE")
    .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  nm.notify(NOTICE,new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.stat_sys_download_done)
   .setContentTitle("Nodi Browser "+r.version).setContentText("Update available · Tap to review and install")
   .setAutoCancel(true).setContentIntent(pi).build());
  state(this).edit().putString("notified",r.version).apply();
 }
 static final class Release{
  String version,url,sha;long size;
 }
 static boolean newer(String next,String installed){
  if(!next.matches("[0-9]{1,8}(\\.[0-9]{1,8}){1,3}")||!installed.matches("[0-9]{1,8}(\\.[0-9]{1,8}){1,3}"))return false;
  String[] a=next.split("\\."),b=installed.split("\\.");
  for(int i=0;i<Math.max(a.length,b.length);i++){
   int delta=(i<a.length?Integer.parseInt(a[i]):0)-(i<b.length?Integer.parseInt(b[i]):0);
   if(delta!=0)return delta>0;
  }
  return false;
 }
 static String readyVersion(Context c){
  String ready=state(c).getString("ready","");
  File apk=UpdateFile.apk(c);
  if(ready.isEmpty())return "";
  String installed="";
  try{
   String v=c.getPackageManager().getPackageInfo(c.getPackageName(),0).versionName;
   if(v!=null)installed=v;
  }catch(Exception ignored){}
  if(!apk.isFile()||!newer(ready,installed)){
   state(c).edit().remove("ready").apply();
   if(apk.exists())apk.delete();
   return "";
  }
  return ready;
 }
 static String apkVersion(String tag){
  if(tag.startsWith("android-v"))return tag.substring(9);
  return tag.startsWith("v")?tag.substring(1):"";
 }
 static final long CACHE_TTL=15*60000L;
 static volatile long cachedAt;
 static volatile String cachedForVersion="";
 static volatile Release cachedRelease;
 static volatile boolean hasCache;

 static void clearCache(){cachedAt=0L;cachedForVersion="";cachedRelease=null;hasCache=false;}

 static final class RateLimitException extends IOException{
  RateLimitException(String msg){super(msg);}
 }

 static Release parse(JSONObject data,String installed)throws Exception{
  String tag=data.getString("tag_name");
  String version=apkVersion(tag);
  if(data.optBoolean("draft")||data.optBoolean("prerelease")||!newer(version,installed))return null;
  Release r=new Release();r.version=version;
  String name="Nodi-Browser-"+r.version+".apk";
  r.url="https://github.com/"+REPO+"/releases/download/"+tag+"/"+name;
  JSONArray assets=data.getJSONArray("assets");
  for(int i=0;i<assets.length();i++){
   JSONObject a=assets.getJSONObject(i);
   if(!name.equals(a.optString("name"))||!r.url.equals(a.optString("browser_download_url")))continue;
   if(a.has("state")&&!"uploaded".equals(a.optString("state","uploaded")))throw new IOException("Release upload in progress");
   r.size=a.getLong("size");r.sha=a.optString("digest","");
   if(r.size>0&&r.size<=100*1024*1024&&r.sha.matches("sha256:[0-9a-f]{64}"))return r;
  }
  throw new IOException();
 }
 static HttpURLConnection open(String url)throws IOException{
  HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
  c.setConnectTimeout(10000);c.setReadTimeout(20000);c.setInstanceFollowRedirects(false);
  c.setRequestProperty("User-Agent","NodiBrowser-Android");c.setRequestProperty("Accept-Encoding","identity");
  if("api.github.com".equals(c.getURL().getHost()))c.setRequestProperty("Accept","application/vnd.github+json");
  return c;
 }
 static String parseSha256Sums(String text,String fileName){
  if(text==null||fileName==null)return "";
  String clean=text.startsWith("\uFEFF")?text.substring(1):text;
  for(String raw:clean.split("\r?\n")){
   String line=raw.trim();
   if(line.isEmpty())continue;
   if(line.startsWith("\uFEFF"))line=line.substring(1).trim();
   int sp=line.indexOf(' ');
   if(sp!=64)continue;
   String hex=line.substring(0,64).toLowerCase(Locale.ROOT);
   String target=line.substring(sp).trim();
   if(target.startsWith("*"))target=target.substring(1).trim();
   if(fileName.equals(target)&&hex.matches("[0-9a-f]{64}"))return "sha256:"+hex;
  }
  return "";
 }
 static long headContentLength(String startUrl)throws IOException{
  String url=startUrl;
  for(int hops=0;hops<4;hops++){
   HttpURLConnection c=open(url);
   c.setRequestMethod("HEAD");
   try{
    int code=c.getResponseCode();
    if(code==301||code==302||code==307||code==308){
     String loc=c.getHeaderField("Location");
     if(loc==null||loc.isEmpty())throw new IOException();
     URL next=new URL(c.getURL(),loc);
     if(!"https".equals(next.getProtocol())||next.getUserInfo()!=null||next.getPort()!=-1||
       !Arrays.asList("github.com","release-assets.githubusercontent.com","objects.githubusercontent.com").contains(next.getHost()))throw new IOException();
     url=next.toString();continue;
    }
    if(code!=200)throw new IOException();
    return c.getContentLengthLong();
   }finally{c.disconnect();}
  }
  throw new IOException();
 }
 static String readFollowingRedirects(String startUrl,int cap)throws IOException{
  String url=startUrl;
  for(int hops=0;hops<4;hops++){
   HttpURLConnection c=open(url);
   try{
    int code=c.getResponseCode();
    if(code==301||code==302||code==307||code==308){
     String loc=c.getHeaderField("Location");
     if(loc==null||loc.isEmpty())throw new IOException();
     URL next=new URL(c.getURL(),loc);
     if(!"https".equals(next.getProtocol())||next.getUserInfo()!=null||next.getPort()!=-1||
       !Arrays.asList("github.com","release-assets.githubusercontent.com","objects.githubusercontent.com").contains(next.getHost()))throw new IOException();
     url=next.toString();continue;
    }
    if(code!=200)throw new IOException();
    return read(c,cap);
   }finally{c.disconnect();}
  }
  throw new IOException();
 }
 static Release webLatestFallback(String installed)throws Exception{
  HttpURLConnection c=open("https://github.com/"+REPO+"/releases/latest");
  String loc;
  try{
   int code=c.getResponseCode();
   if(code!=301&&code!=302&&code!=307&&code!=308)throw new IOException();
   loc=c.getHeaderField("Location");
  }finally{c.disconnect();}
  if(loc==null)throw new IOException();
  URL resolved=new URL(new URL("https://github.com/"+REPO+"/releases/latest"),loc);
  if(!"https".equals(resolved.getProtocol())||!"github.com".equals(resolved.getHost()))throw new IOException();
  String prefix="/"+REPO+"/releases/tag/";
  String path=resolved.getPath();
  if(path==null||!path.startsWith(prefix))throw new IOException();
  String tag=Uri.decode(path.substring(prefix.length()));
  if(tag==null||tag.contains("/"))throw new IOException();
  String version=apkVersion(tag);
  if(version.isEmpty())throw new IOException("Latest release is not Android"); // Inconclusive, never cache as current.
  if(!newer(version,installed))return null;
  String name="Nodi-Browser-"+version+".apk";
  String sumsUrl="https://github.com/"+REPO+"/releases/download/"+tag+"/SHA256SUMS.txt";
  String sha=parseSha256Sums(readFollowingRedirects(sumsUrl,64*1024),name);
  if(!sha.matches("sha256:[0-9a-f]{64}"))throw new IOException();
  String apkUrl="https://github.com/"+REPO+"/releases/download/"+tag+"/"+name;
  long size=headContentLength(apkUrl);
  if(size<=0||size>100*1024*1024)throw new IOException();
  Release r=new Release();
  r.version=version;r.url=apkUrl;r.sha=sha;r.size=size;
  return r;
 }
 static JSONObject select(JSONArray releases,String installed,JSONObject best)throws Exception{
  for(int i=0;i<releases.length();i++){
   JSONObject data=releases.getJSONObject(i);
   String tag=data.optString("tag_name","");
   String version=apkVersion(tag);
   if(data.optBoolean("draft")||data.optBoolean("prerelease")||!newer(version,installed))continue;
   JSONArray assets=data.optJSONArray("assets");
   if(assets==null)continue;
   String name="Nodi-Browser-"+version+".apk";
   boolean found=false;
   for(int j=0;j<assets.length();j++){
    JSONObject a=assets.optJSONObject(j);
    if(a!=null&&name.equals(a.optString("name"))&&(!a.has("state")||"uploaded".equals(a.optString("state","uploaded"))))found=true;
   }
   if(!found)continue;
   if(best==null||newer(version,apkVersion(best.getString("tag_name")))||
      (version.equals(apkVersion(best.getString("tag_name")))&&tag.startsWith("android-v")))best=data;
  }
  return best;
 }
 interface PageReader{String read(String url,int cap)throws IOException;}
 static synchronized Release latest(Context ctx)throws Exception{
  String version=ctx.getPackageManager().getPackageInfo(ctx.getPackageName(),0).versionName;
  long now=System.currentTimeMillis();
  if(NetworkShield.shouldBlockWithoutVpn(ctx))throw new IOException("VPN Kill-Switch active");
  if(hasCache&&version.equals(cachedForVersion)&&now>=cachedAt&&now-cachedAt<CACHE_TTL)return cachedRelease;
  Release r;
  try{
   r=latest(version,(url,cap)->{
    HttpURLConnection c=open(url);
    try{
     int code=c.getResponseCode();
     if(code==403||code==429){
      String rem=c.getHeaderField("X-RateLimit-Remaining");
      if(code==429||"0".equals(rem)||"api.github.com".equals(c.getURL().getHost()))
       throw new RateLimitException("GitHub API rate limit reached");
     }
     if(code!=200)throw new IOException("HTTP "+code);
     return read(c,cap);
    }finally{c.disconnect();}
   });
  }catch(RateLimitException rateLimited){
   try{
    r=webLatestFallback(version);
   }catch(Exception fallbackErr){
    throw rateLimited;
   }
  }
  cachedRelease=r;cachedForVersion=version;cachedAt=now;hasCache=true;
  state(ctx).edit().putLong("checked",now).apply();
  return r;
 }
 static Release latest(String version,PageReader reader)throws Exception{
  JSONObject best=null;
  for(int page=1;page<=5;page++){
   JSONArray releases=new JSONArray(reader.read("https://api.github.com/repos/"+REPO+"/releases?per_page=100&page="+page,4*1024*1024));
   best=select(releases,version,best);
   if(releases.length()<100)return best==null?null:parse(best,version);
  }
  if(best!=null)return parse(best,version);
  throw new IOException("Too many releases");
 }

 static String read(HttpURLConnection c,int cap)throws IOException{
  try(InputStream in=c.getInputStream();ByteArrayOutputStream bytes=new ByteArrayOutputStream()){
   byte[] buf=new byte[8192];for(int n;(n=in.read(buf))!=-1;){
    if(bytes.size()+n>cap)throw new IOException();
    bytes.write(buf,0,n);
   }
   return bytes.toString("UTF-8");
  }
 }
 static void check(Browser b){
  if(!available(b))return;
  b.toast("Checking GitHub releases…");
  final Context app=b.getApplicationContext();
  final java.lang.ref.WeakReference<Browser> ref=new java.lang.ref.WeakReference<>(b);
  worker.execute(()->{
   try{
    Release r=latest(app);
    Browser ui=ref.get();
    if(ui==null)return;
    ui.runOnUiThread(()->{
     if(ui.isDestroyed()||ui.isFinishing())return;
     if(r==null){ui.toast("No newer stable release");return;}
     new Prompt.Builder(ui).setTitle("Nodi Browser "+r.version)
      .setMessage("Download "+ui.size(r.size)+" from GitHub? Android will ask before installation.")
      .setNegativeButton("Later",null).setPositiveButton("Download",(d,i)->download(ui,r)).show();
    });
   }catch(Exception e){
    Browser ui=ref.get();
    final String msg;
    if(NetworkShield.shouldBlockWithoutVpn(app))
     msg="VPN Kill-Switch is active. Connect VPN to check updates.";
    else if(e instanceof RateLimitException)
     msg="GitHub API limit reached on this network. Try again in a few minutes.";
    else if(e instanceof UnknownHostException||e instanceof SocketTimeoutException||e instanceof ConnectException)
     msg="Network unstable or offline. Check internet and try again.";
    else
     msg="Could not verify the latest release. Try again later.";
    if(ui!=null)ui.runOnUiThread(()->{if(!ui.isDestroyed())ui.toast(msg);});
   }
  });
 }
 static void download(Browser b,Release r){
  if(!available(b))return;
  if(!downloading.compareAndSet(false,true)){b.toast("Update already downloading");return;}
  b.toast("Downloading update…");
  final Context app=b.getApplicationContext();
  final java.lang.ref.WeakReference<Browser> ref=new java.lang.ref.WeakReference<>(b);
  worker.execute(()->{
   File tmp=new File(app.getCacheDir(),"release-part.apk");
   try{
    fetch(r,tmp);verify(app,tmp,r.version);
    File dest=UpdateFile.apk(app);
    if(dest.exists())dest.delete();
    if(!tmp.renameTo(dest))throw new IOException();
    state(app).edit().putString("ready",r.version).apply();
    Browser ui=ref.get();
    if(ui!=null)ui.runOnUiThread(()->{
     if(!ui.isFinishing()&&!ui.isDestroyed()&&ui.hasWindowFocus())install(ui);
     else if(!ui.isDestroyed())ui.toast("Update ready in Settings");
    });
   }catch(Exception e){
    Browser ui=ref.get();
    if(ui!=null)ui.runOnUiThread(()->{if(!ui.isDestroyed())ui.toast("Update download or verification failed");});
   }
   finally{tmp.delete();downloading.set(false);}
  });
 }
 static void fetch(Release r,File file)throws Exception{
  String url=r.url;
  for(int hops=0;hops<4;hops++){
   HttpURLConnection c=open(url);
   try{
    int code=c.getResponseCode();
    if(code==301||code==302||code==307||code==308){
     URL next=new URL(c.getURL(),c.getHeaderField("Location"));
     if(!"https".equals(next.getProtocol())||next.getUserInfo()!=null||next.getPort()!=-1||
       !Arrays.asList("github.com","release-assets.githubusercontent.com","objects.githubusercontent.com").contains(next.getHost()))throw new IOException();
     url=next.toString();continue;
    }
    if(code!=200)throw new IOException();
    try(InputStream in=c.getInputStream()){fetchStream(r,in,file);}
    return;
   }finally{c.disconnect();}
  }
  throw new IOException();
 }
 static void fetchStream(Release r,InputStream in,File file)throws Exception{
  MessageDigest md=MessageDigest.getInstance("SHA-256");
  try(FileOutputStream out=new FileOutputStream(file)){
   byte[] buf=new byte[32768];long size=0;
   for(int n;(n=in.read(buf))!=-1;){
    size+=n;if(size>r.size)throw new IOException();md.update(buf,0,n);out.write(buf,0,n);
   }
   if(size!=r.size)throw new IOException();
  }
  StringBuilder hash=new StringBuilder("sha256:");
  for(byte v:md.digest())hash.append(String.format(Locale.ROOT,"%02x",v&255));
  if(!r.sha.contentEquals(hash))throw new IOException();
 }
 static void verify(Context b,File file,String version)throws Exception{
  PackageManager pm=b.getPackageManager();
  PackageInfo installed=pm.getPackageInfo(b.getPackageName(),PackageManager.GET_SIGNING_CERTIFICATES);
  PackageInfo apk=pm.getPackageArchiveInfo(file.getAbsolutePath(),PackageManager.GET_SIGNING_CERTIFICATES);
  if(apk==null||!installed.packageName.equals(apk.packageName)||!version.equals(apk.versionName)
    ||apk.getLongVersionCode()<=installed.getLongVersionCode()||apk.signingInfo==null||installed.signingInfo==null||
    !Arrays.equals(installed.signingInfo.getApkContentsSigners(),apk.signingInfo.getApkContentsSigners()))throw new IOException();
 }
 static void install(Browser b){
  if(!available(b))return;
  try{
   if(!b.getPackageManager().canRequestPackageInstalls()){
    new Prompt.Builder(b).setTitle("Allow app updates").setMessage("Allow Nodi to install apps, then return here to confirm this update.")
     .setNegativeButton("Later",null).setPositiveButton("Settings",(d,i)->{
      try{b.startActivityForResult(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+b.getPackageName())),180);}
      catch(Exception e){b.toast("Install permission unavailable");}
     }).show();return;
   }
   String ready=readyVersion(b);
   if(ready.isEmpty()){b.toast("No newer update downloaded. Check for updates again.");return;}
   verify(b,UpdateFile.apk(b),ready);
   b.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(UpdateFile.URI,UpdateFile.MIME)
     .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
  }catch(Exception e){b.toast("Unable to install. Check for updates again.");}
 }
}
