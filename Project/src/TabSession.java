package io.nodi.browser;

import android.content.*;
import android.os.Bundle;
import android.webkit.WebView;
import java.util.*;
import org.json.JSONArray;
import static io.nodi.browser.Transfers.prefs;

/** A stopped activity is not a new launch. Only a new session needs consent. */
final class TabSession {
 static final String[] LIMITS={"10","15","20","25","30"};
 static int validLimit(int value){return value>=10&&value<=30&&value%5==0?value:20;}
 static int limit(){return validLimit(prefs.getInt("tabLimit",20));}
 static final String[] OPTIONS={"1 hour","6 hours","24 hours","3 days","7 days","Always ask","Never restore"};
 static final int[] HOURS={1,6,24,72,168};
 static final int ALWAYS=5,NEVER=6;
 private static final String PROCESS=UUID.randomUUID().toString();
 private final Browser b;
 private final ArrayList<String> links=new ArrayList<>();
 private int active;
 private final ArrayList<org.json.JSONObject> meta=new ArrayList<>();
 private Bundle state;
 private Intent request;
 private boolean waiting;
 private Prompt prompt;
 TabSession(Browser owner){b=owner;}
 static int choice(){
  if(!prefs.getBoolean("restore",true))return NEVER;
  int i=prefs.getInt("restoreWindow",3);
  return i>=0&&i<=NEVER?i:3;
 }
 static void set(int i){
  prefs.edit().putBoolean("restore",i!=NEVER).putInt("restoreWindow",i).apply();
  if(i==NEVER)clear();
 }
 static boolean eligible(int option,long saved,long now){
  if(option==ALWAYS)return true;
  return option>=0&&option<HOURS.length&&saved>0&&now>=saved&&now-saved<HOURS[option]*3600000L;
 }
 private static void clear(){
  prefs.edit().remove("tabMeta").remove("tabs").remove("active").remove("tabsSavedAt").apply();
 }
 void prepare(Bundle saved){
  state=saved;
  boolean recreate=saved!=null&&PROCESS.equals(saved.getString("sessionProcess"))&&!saved.getBoolean("sessionPending");
  if(saved==null)request=b.getIntent();
  int mode=choice();
  long now=System.currentTimeMillis();
  long stamp=prefs.getLong("tabsSavedAt",now);
  if(mode!=NEVER&&(recreate||eligible(mode,stamp,now))){
   try{
    JSONArray data=new JSONArray(prefs.getString("tabs","[]"));
    JSONArray info=new JSONArray(prefs.getString("tabMeta","[]"));
    int index=prefs.getInt("active",0),limit=limit();
    for(int i=0;i<data.length()&&links.size()<limit;i++){
     String u=data.optString(i,"");
     if(MediaLinks.transientUrl(u)||!b.safe(u)&&!(u.isEmpty()&&(recreate||info.optJSONObject(i)!=null)))continue;
     if(i==index)active=links.size();
     links.add(u);meta.add(info.optJSONObject(i));
    }
    if(links.size()==limit&&index>=limit&&index<data.length()&&active==0){
     String current=data.optString(index,"");
     if(!MediaLinks.transientUrl(current)&&(b.safe(current)||recreate&&current.isEmpty())){
      active=limit-1;links.set(active,current);meta.set(active,info.optJSONObject(index));
     }
    }
   }catch(Exception invalid){links.clear();}
  }
  if(!recreate&&links.stream().allMatch(String::isEmpty)){links.clear();meta.clear();}
  if(recreate&&!links.isEmpty()){restore();return;}
  b.select(b.newTab());
  waiting=!links.isEmpty();
  if(!waiting){state=null;clear();}
  else if(!prefs.contains("tabsSavedAt"))prefs.edit().putLong("tabsSavedAt",now).apply();
 }
 void ready(){
  if(b.isFinishing()||b.isDestroyed())return;
  if(!waiting){dispatch();return;}
  int n=links.size();
  prompt=new Prompt.Builder(b).requireChoice().setTitle("Restore previous session?")
   .setMessage("You have "+n+(n==1?" tab":" tabs")+" from your last session.")
   .setNegativeButton("Start fresh",(d,i)->{
    waiting=false;clear();links.clear();state=null;dispatch();
   }).setPositiveButton("Restore tabs",(d,i)->{restore();dispatch();}).show();
 }
 private void restore(){
  WebView placeholder=b.web;
  if(placeholder!=null)b.tabs.remove(placeholder);
  int pos=0;HashSet<String> ids=new HashSet<>();
  for(String link:links){
   WebView tab=b.newTab(false);
   if(tab==null)break;
   tab.setTag(link);BrowseFlow.Page p=b.flow.state(tab);p.restoring=true;
   org.json.JSONObject record=meta.get(pos++);if(record!=null&&link.equals(record.optString("url"))){
    String id=record.optString("id");if(!id.isEmpty()&&ids.add(id))p.id=id;p.title=record.optString("title");p.scroll=record.optInt("y");if(record.optBoolean("home")&&!link.isEmpty())b.homeOverlay.add(tab);
   }
  }
  WebView current=b.tabs.get(Math.min(active,b.tabs.size()-1));
  if(state!=null&&b.url(current).equals(state.getString("activeUrl"))){
   Bundle history=state.getBundle("navigation");
   if(history!=null)try{current.restoreState(history);}catch(RuntimeException ignored){}
  }
  b.select(current);
  if(placeholder!=null)placeholder.destroy();
  state=null;waiting=false;links.clear();
 }
 private void dispatch(){
  Intent i=request;request=null;
  if(i!=null)b.handleIntent(i);
 }
 void incoming(Intent i){
  if(waiting||b.intro!=null){
   if(i.getBooleanExtra("quickSearch",false)||i.getBooleanExtra("files",false)||
      "io.nodi.browser.UPDATE".equals(i.getAction())||
      Intent.ACTION_VIEW.equals(i.getAction()))request=i;
  }else b.handleIntent(i);
 }
 void mark(Bundle out){
  out.putString("sessionProcess",PROCESS);out.putBoolean("sessionPending",waiting);
 }
 void save(){
  if(waiting)return;
  if(choice()==NEVER){clear();return;}
  JSONArray data=new JSONArray();
  JSONArray info=new JSONArray();
  for(WebView w:b.tabs){
   BrowseFlow.Page p=b.flow.state(w);String link=b.url(w);if(MediaLinks.transientUrl(link)||!b.safe(link))link="";
   data.put(link);org.json.JSONObject o=new org.json.JSONObject();
   try{o.put("id",p.id).put("url",link).put("title",link.isEmpty()?"":p.title).put("home",b.homeOverlay.contains(w)).put("y",Math.max(p.scroll,w.getScrollY()));}catch(org.json.JSONException impossible){return;}
   info.put(o);
  }
  prefs.edit().putString("tabMeta",info.toString()).putInt("tabSchema",1).putString("tabs",data.toString()).putInt("active",b.tabs.indexOf(b.web))
   .putLong("tabsSavedAt",System.currentTimeMillis()).apply();
 }
 void destroy(){if(prompt!=null&&prompt.isShowing())prompt.dismiss();}
}
