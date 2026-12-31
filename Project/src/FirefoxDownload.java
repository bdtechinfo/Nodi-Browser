package io.nodi.browser;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;
import java.net.URI;
import java.util.Locale;
import java.util.UUID;
import static io.nodi.browser.Transfers.*;

/** External entry point. Never navigate a browser tab or import caller credentials. */
public final class FirefoxDownload extends Activity {
 static String source(Intent intent){
  if(intent==null||!Intent.ACTION_VIEW.equals(intent.getAction()))return null;
  Uri link=intent.getData();
  if(link==null||!"nodidm".equals(link.getScheme())||!"download".equals(link.getEncodedAuthority())
    ||!"/v1".equals(link.getPath())||link.getFragment()!=null||link.toString().length()>25000
    ||link.getQueryParameters("url").size()!=1)return null;
  String url=link.getQueryParameter("url");
  if(!MediaLinks.secure(url)||MediaLinks.initSegment(url))return null;
  URI parsed=URI.create(url);
  String host=parsed.getHost().toLowerCase(Locale.ROOT);
  if(!host.contains(".")||host.endsWith(".local")||host.endsWith(".localhost")||host.matches("[0-9.]+")
    ||parsed.getPort()!=-1&&parsed.getPort()!=443)return null;
  String path=parsed.getPath().toLowerCase(Locale.ROOT);
  if(!path.matches(".*\\.(mp4|webm|mkv|m4v|mov|avi|3gp|flv|mpeg|mpg|ogv|ogg|mp3|m4a|ts|m3u8|mpd)"))return null;
  return url;
 }
 static Task create(Activity owner,String url){
  boolean hls=Playlist.matches(url);
  boolean archive=StreamArchive.dash(url)||hls&&prefs.getInt("hls_choice",0)==1;
  String name=Filespec.submitted(Filespec.name(url,null,"video/unknown",null),"",archive,hls);
  String type=archive?"application/zip":hls?"video/mp2t":Filespec.types.getOrDefault(Filespec.extension(name),"video/unknown");
  Task task=new Task(owner,url,name,type,"");
  for(Task old:tasks){
   if(old.url.equals(url)&&old.uri.isEmpty()&&!old.remove&&!old.cancel)return null;
   if(old.name.equalsIgnoreCase(name))task.name=Filespec.clean(UUID.randomUUID().toString().substring(0,8)+"-"+name);
  }
  task.external=true;
  task.edited=true;
  return task;
 }
 protected void onCreate(Bundle state){
  super.onCreate(state);
  if(state!=null){finish();return;}
  String url=source(getIntent());
  if(url==null||!UpdateJob.available(this)&&HostRules.isRestrictedMediaHost(url)){done("Unsupported video link");return;}
  init(this);
  if(!prefs.getBoolean("externalDownloads",false)){
   new AlertDialog.Builder(this).setTitle("Allow direct downloads?")
    .setMessage("Apps and websites can request video downloads through NodiDM links. Allow direct downloads? You can turn this off in Settings → Downloads.")
    .setNegativeButton("Cancel",(dialog,which)->finish())
    .setPositiveButton("Allow",(dialog,which)->{
     prefs.edit().putBoolean("externalDownloads",true).apply();
     queue(url);
    }).setOnCancelListener(dialog->finish()).show();
   return;
  }
  queue(url);
 }
 private void queue(String url){
  Task task=create(this,url);
  if(task==null){done("Already in Downloads");return;}
  tasks.add(0,task);
  start(this,task);
  done(task.status.startsWith("Stopped")?task.status:"Download started: "+task.name);
 }
 private void done(String text){
  Toast.makeText(this,text,Toast.LENGTH_SHORT).show();
  finish();
 }
}
