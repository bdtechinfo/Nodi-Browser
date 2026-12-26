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
 static void schedule(Browser b){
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
   r.size=a.getLong("size");r.sha=a.getString("digest");
   if(r.size>0&&r.size<=100*1024*1024&&r.sha.matches("sha256:[0-9a-f]{64}"))return r;
  }
  throw new IOException();
 }
 static HttpURLConnection open(String url)throws IOException{
  HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
  c.setConnectTimeout(10000);c.setReadTimeout(20000);c.setInstanceFollowRedirects(false);
  c.setRequestProperty("User-Agent","NodiBrowser-Android");c.setRequestProperty("Accept-Encoding","identity");
  return c;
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
   for(int j=0;j<assets.length();j++){JSONObject a=assets.optJSONObject(j);if(a!=null&&name.equals(a.optString("name")))found=true;}
   if(!found)continue;
   if(best==null||newer(version,apkVersion(best.getString("tag_name")))||
      (version.equals(apkVersion(best.getString("tag_name")))&&tag.startsWith("android-v")))best=data;
  }
  return best;
 }
 interface PageReader{String read(String url,int cap)throws IOException;}
 static Release latest(Context ctx)throws Exception{
  String version=ctx.getPackageManager().getPackageInfo(ctx.getPackageName(),0).versionName;
  Release r=latest(version,(url,cap)->{
   HttpURLConnection c=open(url);
   try{
    if(c.getResponseCode()!=200)throw new IOException();
    return read(c,cap);
   }finally{c.disconnect();}
  });
  state(ctx).edit().putLong("checked",System.currentTimeMillis()).apply();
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
    if(ui!=null)ui.runOnUiThread(()->{if(!ui.isDestroyed())ui.toast("Could not verify the latest release. Try again later.");});
   }
  });
 }
 static void download(Browser b,Release r){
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
