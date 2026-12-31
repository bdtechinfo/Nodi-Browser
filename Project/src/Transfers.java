package io.nodi.browser;
import android.app.*;
import android.content.*;
import android.net.*;
import android.os.*;
import android.provider.MediaStore;
import java.io.*;
import java.util.*;
import org.json.*;

public class Transfers extends Service {
 static final String PAUSE="io.nodi.browser.PAUSE_ALL",RESUME="io.nodi.browser.RESUME_ALL";
 static final int PAUSED_NOTICE=12;
 static final List<Task> tasks=new ArrayList<>();
 static SharedPreferences prefs;
 static class Task {
  String id=UUID.randomUUID().toString(),url,name,type,page;
  volatile String status="Queued",tag="",uri="";
  volatile boolean ready,hls,deleting,external;
  volatile boolean pause,running,remove,cancel,edited,interrupted;
  String agent="";
  String replaceId="",requestName="";
  volatile long done,total=-1,speed;
  long created=System.currentTimeMillis();
  File part;
  boolean live(){
   return running||"Downloading".equals(status)||"Starting".equals(status)||"Queued".equals(status)
    ||"Pausing".equals(status)||"Saving".equals(status);
  }
  Task(Context c,String u,String n,String m,String p){
   url=u;hls=Playlist.matches(u);name=n;type=m;page=p;part=new File(c.getFilesDir(),id);
  }
  synchronized void save(){
   if(remove)return;
   JSONArray a=new JSONArray();
   for(String s:new String[]{url,name,type,page,tag,uri,status,Long.toString(total),Boolean.toString(edited),replaceId,Long.toString(created),Boolean.toString(ready),Boolean.toString(hls),agent,Boolean.toString(external)})a.put(s);
   a.put(interrupted||(!pause&&!cancel&&uri.isEmpty()&&("Queued".equals(status)||"Downloading".equals(status)
    ||status.startsWith("Waiting for ")||status.startsWith("Retrying "))));
   prefs.edit().putString("job"+id,a.toString()).apply();
  }
 }
 static void init(Context c){
  if(prefs!=null)return;
  prefs=c.getSharedPreferences("nodi",0);
  for(String k:prefs.getAll().keySet())if(k.startsWith("job"))try{
   JSONArray a=new JSONArray(prefs.getString(k,""));
   Task t=new Task(c,a.getString(0),a.getString(1),a.getString(2),a.getString(3));
   t.id=k.substring(3);t.part=new File(c.getFilesDir(),t.id);
   t.created=a.optLong(10,0);t.edited=a.optBoolean(8,false);t.replaceId=a.optString(9,"");t.tag=a.getString(4);t.uri=a.getString(5);t.total=a.getLong(7);
   t.done=t.uri.isEmpty()?t.part.length():t.total;
   t.status=t.uri.isEmpty()?("Restart?".equals(a.getString(6))?"Restart?":"Paused"):"Completed";
   t.hls=a.optBoolean(12,t.hls);t.agent=a.optString(13,"");t.external=a.optBoolean(14,false);
   t.ready=a.optBoolean(11,false)&&t.uri.isEmpty()&&t.total>0&&t.total==t.part.length();
   if(t.uri.isEmpty()&&a.getString(6).startsWith("Stopped"))t.status=a.getString(6);
   if(t.ready)t.status="Paused • Ready to save";
   t.interrupted=a.optBoolean(15,"Queued".equals(a.getString(6))||"Downloading".equals(a.getString(6)))
    &&t.uri.isEmpty()&&!t.ready&&"Paused".equals(t.status);
   tasks.add(t);
  }catch(Exception ignored){android.util.Log.w("Nodi","Skipped unreadable download metadata");}
  tasks.sort((a,b)->Long.compare(b.created,a.created));
 }
 static boolean canPause(Task t){
  return !t.pause&&!t.cancel&&!t.deleting&&!t.remove&&t.uri.isEmpty()&&!"Saving".equals(t.status)
   &&(t.running||"Queued".equals(t.status));
 }
 static boolean canResume(Task t){
  return !t.running&&!t.cancel&&!t.remove&&!t.deleting&&t.uri.isEmpty()&&t.status.startsWith("Paused");
 }
 static void pauseAll(boolean interrupted){
  for(Task t:tasks)if(canPause(t)){
   t.interrupted=interrupted;t.pause=true;t.status=t.running?"Pausing":"Paused";t.save();
  }
 }
 static void queue(Context c,Task t){
  if(t.agent.isEmpty())try{t.agent=android.webkit.WebSettings.getDefaultUserAgent(c);}catch(RuntimeException ignored){}
  t.interrupted=false;t.pause=false;t.status="Queued";t.save();
 }
 static void resumePaused(Context c,boolean interruptedOnly){
  List<Task> batch=new ArrayList<>();
  for(Task t:tasks)if(canResume(t)&&(!interruptedOnly||t.interrupted)){
   queue(c,t);batch.add(t);
  }
  if(!batch.isEmpty())launch(c,batch);
 }
 static void start(Context c,Task t){
  if(t.running||t.deleting||t.remove)return;
  queue(c,t);launch(c,Collections.singletonList(t));
 }
 static void launch(Context c,List<Task> batch){
  try{c.startForegroundService(new Intent(c,Transfers.class));}
  catch(IllegalStateException|SecurityException e){
   for(Task t:batch){t.status="Stopped • Reopen the app and retry the download";t.save();}
  }
 }
 Handler main=new Handler(Looper.getMainLooper());
 int count;
 boolean timedOut,showResume;
 String lastNoticeMsg="";
 final Runnable refreshNotice=new Runnable(){
  public void run(){
   if(count==0){lastNoticeMsg="";return;}
   long speed=0;int waiting=0,queued=0;
   for(Task t:tasks)if(t.running){speed+=t.speed;if(t.status.startsWith("Waiting"))waiting++;}
    else if("Queued".equals(t.status))queued++;
   String msg=count+" active • "+android.text.format.Formatter.formatFileSize(Transfers.this,speed)+"/s";
   if(queued>0)msg+=" • "+queued+" queued";
   if(waiting>0)msg+=" • "+waiting+" waiting";
   if(showResume)msg="Pausing…";
   String state=msg+prefs.getBoolean("downloadControls",true)+showResume;
   if(!state.equals(lastNoticeMsg)){
    lastNoticeMsg=state;
    getSystemService(NotificationManager.class).notify(10,notice(msg,showResume?null:PAUSE));
   }
   main.postDelayed(this,speed>0?1800:3500);
  }
 };
 public void onDestroy(){main.removeCallbacks(refreshNotice);lastNoticeMsg="";super.onDestroy();}

 Notification notice(String msg,String action){
  int smallIcon=getResources().getIdentifier("ic_download","drawable",getPackageName());
  if(smallIcon==0)smallIcon=android.R.drawable.stat_sys_download;
  Notification.Builder builder=new Notification.Builder(this,"downloads").setSmallIcon(smallIcon)
   .setContentTitle("Nodi • Downloads").setContentText(msg)
   .setContentIntent(PendingIntent.getActivity(this,0,new Intent(this,Browser.class).setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("files",true),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT))
   .setOnlyAlertOnce(true);
  if(action!=null&&prefs.getBoolean("downloadControls",true)){
   PendingIntent command=PendingIntent.getForegroundService(this,0,new Intent(this,Transfers.class).setAction(action),
    PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
   builder.addAction(new Notification.Action.Builder(null,PAUSE.equals(action)?"Pause all":"Resume all",command).build());
  }
  return builder.build();
 }
 public IBinder onBind(Intent i){return null;}
 public int onStartCommand(Intent i,int flags,int id){
  init(this);
  getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("downloads","Downloads",NotificationManager.IMPORTANCE_LOW));
  String action=i==null?null:i.getAction();
  boolean controls=prefs.getBoolean("downloadControls",true);
  lastNoticeMsg="";
  showResume=controls&&PAUSE.equals(action);
  startForeground(10,notice(showResume?"Pausing…":"Downloading…",showResume?null:PAUSE));
  getSystemService(NotificationManager.class).cancel(PAUSED_NOTICE);
  if(showResume)pauseAll(false);
  if(controls&&RESUME.equals(action))for(Task t:tasks)if(canResume(t))queue(this,t);
  pump();main.removeCallbacks(refreshNotice);
  if(count>0)main.postDelayed(refreshNotice,1500);
  return START_NOT_STICKY;
 }
 @Override public void onTimeout(int startId,int fgsType){
  timedOut=true;
  main.removeCallbacks(refreshNotice);
  pauseAll(true);
  stopForeground(STOP_FOREGROUND_REMOVE);
  stopSelf();
 }
 void pump(){
  if(timedOut)return;
  int limit=Math.min(5,Math.max(1,prefs.getInt("limit",3)));
  for(int index=tasks.size()-1;index>=0;index--){
   Task t=tasks.get(index);
   if(count>=limit)break;
   if(!t.running&&!t.pause&&t.status.equals("Queued")){
    count++;t.running=true;new Thread(()->runTask(t)).start();
   }
  }
  if(count==0){
   main.removeCallbacks(refreshNotice);
   if(showResume&&prefs.getBoolean("downloadControls",true)&&tasks.stream().anyMatch(Transfers::canResume))
    getSystemService(NotificationManager.class).notify(PAUSED_NOTICE,notice("Downloads paused",RESUME));
   stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();
  }
 }
 String waitReason(){
  if(prefs.getBoolean("charging",false)&&!getSystemService(BatteryManager.class).isCharging())return "charger";
  ConnectivityManager cm=getSystemService(ConnectivityManager.class);
  NetworkCapabilities n=cm.getNetworkCapabilities(cm.getActiveNetwork());
  if(n==null||!n.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET))return "network";
  if(prefs.getBoolean("vpnOnly",false)&&!NetworkShield.isVpnRoute(n))return "VPN";
  if(prefs.getBoolean("wifi",false)&&!n.hasTransport(NetworkCapabilities.TRANSPORT_WIFI))return "Wi-Fi";
  return "";
 }
 void waitForNetwork(Task t)throws IOException,InterruptedException{
  long start=SystemClock.elapsedRealtime();
  while(!t.pause){
   String reason=waitReason();
   if(reason.isEmpty())return;
   t.speed=0;t.status="Waiting for "+reason;
   if(SystemClock.elapsedRealtime()-start>=1800000)throw new IOException("Still waiting for "+reason+". Tap to retry.");
   Thread.sleep(1000);
  }
 }
 void checkNetwork(Task t)throws IOException{
  if(t.pause)throw new InterruptedIOException();
  if(prefs.getBoolean("wifi",false)||prefs.getBoolean("charging",false)||prefs.getBoolean("vpnOnly",false)){
   String reason=waitReason();
   if(!reason.isEmpty())throw new IOException("Waiting for "+reason);
  }
 }
 static void space(File f,long needed)throws IOException{
  if(f.getParentFile().getUsableSpace()-8388608L<needed)throw new Playlist.Unsupported("Low storage • free space and retry");
 }
 void runTask(Task t){
  try{
   for(int i=0;!t.ready;i++){
    waitForNetwork(t);if(t.pause)return;
    t.status="Downloading";
    try{
     Transfer.Observer listener=new Transfer.Observer(){
      public String userAgent(){return t.agent;}
      public String referer(){return t.page==null?"":t.page;}
      public boolean external(){return t.external;}
      final boolean playBuild=!UpdateJob.available(Transfers.this);
      public void validateTarget(java.net.URL url)throws IOException{
       if(playBuild&&HostRules.isRestrictedMediaHost(url.getHost()))
        throw new Playlist.Unsupported("Download unavailable for this site");
       Transfer.Observer.super.validateTarget(url);
      }
      public String cookie(String u){
       if(t.external)return "";
       try{
        String ck=android.webkit.CookieManager.getInstance().getCookie(u);
        return ck==null?"":ck;
       }catch(Throwable ignored){return "";}
      }
      long checked;
      long paceAt=SystemClock.elapsedRealtime(),paceBytes=t.part.length();

      public void headers(String cd,String mime,long size)throws IOException{
       space(t.part,Math.max(0,size-t.part.length()));
       String type=Filespec.mediaType(mime);if(!type.isEmpty())t.type=type;
       if(!t.edited&&t.replaceId.isEmpty())t.name=Filespec.name(t.url,cd,t.type,t.name);
       t.save();
      }
      long stamp=SystemClock.elapsedRealtime(),last=t.part.length();
      public void check()throws IOException{
       checkNetwork(t);
       if(t.done>=checked){space(t.part,1048576);checked=t.done+1048576;}
      }
      public void update(long d,long n,String tag){
       t.done=d;t.total=n;
       if(!tag.equals(t.tag)){t.tag=tag;t.save();}
       long now=SystemClock.elapsedRealtime();
       int cap=prefs.getInt("speedKB",0);
       if(cap>0&&d>=paceBytes){
        long due=paceAt+(d-paceBytes)*1000L/(cap*1024L);
        while(now<due&&!t.pause){SystemClock.sleep(Math.min(150,due-now));now=SystemClock.elapsedRealtime();}
       }
       if(now-paceAt>=1000||d<paceBytes){paceBytes=d;paceAt=now;}

       if(now-stamp>=900){t.speed=Math.max(0,d-last)*1000/(now-stamp);last=d;stamp=now;}
      }
     };
     if(t.type.equals("application/zip")&&(StreamArchive.dash(t.url)||t.hls)){
      if(t.part.length()>0)throw new Transfer.Restart();
      // A failed ZIP can contain a valid directory with missing entries.
      // Discard only this attempt's scratch file, never a previous partial.
      try{new StreamArchive(t.url,listener).save(t.part);}
      catch(IOException error){
       if(!t.part.exists()||t.part.delete()){t.done=0;t.tag="";t.speed=0;}
       throw error;
      }
     }else if(t.hls){
      Playlist.fetch(t.url,t.part,t.tag,listener);
     }else{
      Transfer.fetch(t.url,t.part,t.tag,listener);
      t.name=Filespec.verified(t.part,t.name,t.type);
      String known=Filespec.types.get(Filespec.extension(t.name));
      if(known!=null)t.type=known;
     }
     t.done=t.total=t.part.length();
     t.ready=true;t.save();
     break;
    }catch(Transfer.Restart e){t.status="Restart?";return;}
    catch(IOException e){
     if(e instanceof Playlist.Unsupported||e instanceof javax.net.ssl.SSLException)throw e;
     if(e.getMessage()!=null&&e.getMessage().contains("ENOSPC"))throw new Playlist.Unsupported("Low storage • free space and retry");
     if(t.pause)return;
     if(!waitReason().isEmpty()&&prefs.getBoolean("reconnect",true)){i--;continue;}
     if(i>=3||!prefs.getBoolean("reconnect",true))throw e;
     t.status="Retrying "+(i+1)+"/3";
     for(int j=0;j<10*(1<<i)&&!t.pause;j++)Thread.sleep(250);
     if(t.pause)return;
    }
   }
   if(t.pause)return;
   if(t.total<=0||t.part.length()!=t.total){t.ready=false;throw new IOException("Local file incomplete. Retry download.");}
   t.speed=0;t.status="Saving";
   t.requestName=t.name;space(t.part,t.part.length());publish(this,t);t.status="Completed";t.ready=false;t.total=t.done;t.save();t.part.delete();
  }catch(Exception e){
   String message=e.getMessage();
   if(e instanceof java.net.UnknownHostException)message="Server not reachable. Check the connection.";
   else if(e instanceof java.net.SocketTimeoutException)message="Connection timed out. Tap to retry.";
   else if(e instanceof javax.net.ssl.SSLException)message="Secure connection failed";
   else if(e instanceof java.net.ConnectException)message="Connection failed. Check your network and retry.";
   else if(e instanceof SecurityException)message="Storage access denied. Check Android permissions.";
   else if(message!=null&&message.contains("ENOSPC"))message="Low storage • free space and retry";
   else if(message==null||message.contains("://"))message="Could not fetch the file. Try a fresh link.";
   t.done=t.part.length();
   t.status="Stopped • "+message;
  }
  finally{main.post(()->{
   t.speed=0;
   if(t.pause&&t.uri.isEmpty())t.status="Paused";
   if(t.cancel&&t.uri.isEmpty()){
    t.part.delete();tasks.remove(t);t.remove=true;prefs.edit().remove("job"+t.id).apply();
   }
   if(!t.uri.isEmpty()&&!t.replaceId.isEmpty()){
    for(Task old:tasks)if(old.id.equals(t.replaceId)&&old.name.equalsIgnoreCase(t.requestName)&&!old.uri.isEmpty()
      &&!old.deleting&&!old.running&&!old.uri.equals(t.uri)){
     old.deleting=true;
     new Thread(()->replacePublished(t,old),"Nodi-Replace").start();
     return;
    }
   }
   finishTask(t);
  });}
 }
 // MediaStore can block on an external provider. Only change the task list on main.
 void replacePublished(Task t,Task old){
  boolean deleted=false;
  try{
   deleted=getContentResolver().delete(Uri.parse(old.uri),null,null)>0;
   if(deleted){
    ContentValues v=new ContentValues();v.put("_display_name",old.name);
    if(getContentResolver().update(Uri.parse(t.uri),v,null,null)>0)t.name=old.name;
   }else t.status="Saved • check both copies";
  }catch(Exception ignored){
   if(!deleted)t.status="Saved • check both copies";
  }
  final boolean removed=deleted;
  main.post(()->{
   old.deleting=false;
   if(removed){tasks.remove(old);old.remove=true;prefs.edit().remove("job"+old.id).apply();}
   finishTask(t);
  });
 }
 void finishTask(Task t){
   t.running=false;count--;
   t.save();
   if(t.status.equals("Completed")&&prefs.getBoolean("notify",true))
    getSystemService(NotificationManager.class).notify(t.id,11,notice(t.name,null));
   pump();
 }
 static void publish(Context context,Task t)throws Exception{
  ContentResolver cr=context.getContentResolver();
  ContentValues values=new ContentValues();
  values.put("_display_name",t.name);values.put("mime_type",t.type);
  String folder=prefs.getString("folder","Nodi");
  values.put("relative_path","Download/"+folder+(t.type.startsWith("video/")?"/video":""));
  values.put("is_pending",1);
  Uri uri=cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values);
  if(uri==null)throw new IOException("Storage unavailable");
  try{
   try(InputStream in=new FileInputStream(t.part);OutputStream out=cr.openOutputStream(uri)){
    byte[] buf=new byte[65536];
    for(int n;(n=in.read(buf))!=-1;)out.write(buf,0,n);
   }
   values.clear();values.put("is_pending",0);
   if(cr.update(uri,values,null,null)!=1)throw new IOException("Save failed");
   t.uri=uri.toString();
  }catch(Exception e){cr.delete(uri,null,null);throw e;}
  try(android.database.Cursor cur=cr.query(uri,new String[]{"_display_name"},null,null,null)){
   if(cur!=null&&cur.moveToFirst())t.name=cur.getString(0);
  }catch(Exception ignored){}
 }
}
