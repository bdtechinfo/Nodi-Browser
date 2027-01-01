package io.nodi.browser;
import android.app.Dialog;
import android.widget.*;
import android.view.*;
import java.time.*;
import java.util.*;
import org.json.*;
import static io.nodi.browser.Transfers.prefs;

final class VisitLog {
 static final String WEB="visits1",VIDEO="playback1";
 static void forget(android.content.SharedPreferences.Editor ed,Set<String> urls){
  try{JSONArray records=new JSONArray(prefs.getString(WEB,"[]")),kept=new JSONArray();for(int i=0;i<records.length();i++){JSONArray r=records.optJSONArray(i);if(r!=null&&!urls.contains(r.optString(0)))kept.put(r);}ed.putString(WEB,kept.toString());}catch(JSONException ignored){}
 }
 static void query(String text){
  if(text.isEmpty()||text.length()>160||text.matches("(?is).*(://|@|=|[\\r\\n]|password|token|secret|otp).*")||!prefs.getBoolean("saveHistory",true))return;
  LinkedHashSet<String> q=new LinkedHashSet<>();q.add(text);Collections.addAll(q,prefs.getString("submitted","").split("\n"));q.remove("");
  prefs.edit().putString("submitted",String.join("\n",new ArrayList<>(q).subList(0,Math.min(50,q.size())))).apply();
 }
 static ArrayList<JSONArray> rows(boolean video){
  ArrayList<JSONArray> a=new ArrayList<>();String k=video?VIDEO:WEB;
  Set<String> legacy=new LinkedHashSet<>(Arrays.asList(prefs.getString("history","").split("\n")));
  try{
   JSONArray data=new JSONArray(prefs.getString(k,"[]"));
   for(int i=0;i<data.length();i++){
    JSONArray row=data.optJSONArray(i);
    if(row!=null&&(video||legacy.contains(row.optString(0))))a.add(row);
   }
  }catch(JSONException invalid){throw new IllegalStateException(invalid);}
  if(!video){
   for(JSONArray r:a)legacy.remove(r.optString(0));
   for(String u:legacy)if(!u.isEmpty()&&!MediaLinks.transientUrl(u))a.add(new JSONArray().put(u).put(prefs.getLong("visit:"+u,0)).put(""));
  }
  a.sort((x,y)->Long.compare(y.optLong(1),x.optLong(1)));return a;
 }
 static void record(String url,String title,boolean video,long elapsed,long duration){
  if(!prefs.getBoolean("saveHistory",true)||MediaLinks.transientUrl(url))return;
  String key=video?VIDEO:WEB;
  try{
   JSONArray prior=new JSONArray(prefs.getString(key,"[]")),next=new JSONArray();
   next.put(new JSONArray().put(url).put(System.currentTimeMillis()).put(title==null?"":title).put(elapsed).put(duration));
   for(int i=0;i<prior.length()&&next.length()<300;i++){
    JSONArray r=prior.optJSONArray(i);
    if(r!=null&&(!video||!r.optString(0).equals(url)))next.put(r);
   }
   prefs.edit().putString(key,next.toString()).apply();
  }catch(JSONException invalid){/* Keep the prior data intact. */}
 }
 static LocalDate day(long time){return Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).toLocalDate();}
 final Browser b;final Dialog d;final LinearLayout list;final Set<LocalDate> expanded=new HashSet<>();
 final Set<String> picked=new HashSet<>();boolean video=true,editing;
 Button videos,sites;
 VisitLog(Browser owner){
  b=owner;LinearLayout body=b.box(false),head=b.box(true);body.setBackgroundColor(b.base);
  head.addView(b.glyph("back","Back",this::back));b.cell(head,b.label("History",19,b.ink));
  head.addView(b.glyph("menu","Edit or search",this::menu));head.addView(b.glyph("trash","Clear history",this::clear));body.addView(head);
  LinearLayout tabs=b.box(true);b.cell(tabs,videos=b.btn("Video",()->select(true)));b.cell(tabs,sites=b.btn("Website",()->select(false)));body.addView(tabs);
  ScrollView sc=new ScrollView(b);list=b.box(false);sc.addView(list);body.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
  d=new Dialog(b,b.panelTheme());d.setContentView(body);d.setOnKeyListener((x,k,e)->{if(k!=KeyEvent.KEYCODE_BACK)return false;if(e.getAction()==1)back();return true;});
  b.openFullPanel(d);select(true);
 }
 void select(boolean v){video=v;editing=false;picked.clear();expanded.clear();expanded.add(LocalDate.now());render();}
 void back(){if(editing)select(video);else d.dismiss();}
 void menu(){b.choose("History",new String[]{"Select entries","Search websites","Clear saved queries"},i->{
  if(i==0){editing=true;render();}
  if(i==1){d.dismiss();b.links("history");}
  if(i==2)new Prompt.Builder(b).setTitle("Clear submitted searches?").setNegativeButton("Cancel",null).setPositiveButton("Clear",(x,j)->prefs.edit().remove("submitted").apply()).show();
 });}
 String group(JSONArray r){return day(r.optLong(1))+" "+r.optString(0);}
 void clear(){
  if(!picked.isEmpty()){confirm(new HashSet<>(picked),0);return;}
  b.choose("Clear "+(video?"Video":"Website"),new String[]{"Today","Last 7 days","Last 30 days","All"},i->confirm(null,new int[]{1,7,30,0}[i]));
 }
 void confirm(Set<String> targets,int days){
  boolean category=video;ArrayList<JSONArray> all;
  try{all=rows(category);}catch(Exception e){b.toast("Cannot read history");return;}
  LocalDate min=LocalDate.now().minusDays(Math.max(0,days-1));
  ArrayList<JSONArray> drop=new ArrayList<>();
  for(JSONArray r:all)if(targets!=null?targets.contains(group(r)):days==0||!day(r.optLong(1)).isBefore(min))drop.add(r);
  if(drop.isEmpty()){b.toast("No matching visits");return;}
  new Prompt.Builder(b).setTitle("Delete "+drop.size()+(category?" video entries?":" website visits?"))
   .setMessage((targets!=null?"Selected date groups":days==0?"All dates":"Since "+min)+". Bookmarks and saved queries remain.")
   .setNegativeButton("Cancel",null).setPositiveButton("Delete",(x,i)->{
    try{
     ArrayList<JSONArray> keep=rows(category);
     Map<String,Integer> counts=new HashMap<>();for(JSONArray r:drop)counts.merge(r.toString(),1,Integer::sum);
     keep.removeIf(r->counts.computeIfPresent(r.toString(),(k,n)->n-1)!=null&&counts.get(r.toString())>=0);
     android.content.SharedPreferences.Editor ed=prefs.edit().putString(category?VIDEO:WEB,new JSONArray(keep).toString());
     if(!category){
      Set<String> remain=new LinkedHashSet<>();
      for(JSONArray r:keep)if(remain.add(r.optString(0)))ed.putLong("visit:"+r.optString(0),r.optLong(1));
      for(JSONArray r:drop)if(!remain.contains(r.optString(0)))LibraryInfo.forget(ed,"history",r.optString(0));
      ed.putString("history",String.join("\n",remain));
     }
     ed.apply();if(b.urlSuggestions!=null)b.urlSuggestions.hide();picked.clear();editing=false;render();
    }catch(Exception invalid){b.toast("Could not update history");}
   }).show();
 }
 void render(){
  list.removeAllViews();videos.setSelected(video);sites.setSelected(!video);
  for(Button t:new Button[]{videos,sites})t.setPaintFlags((t.getPaintFlags()&~8)|(t.isSelected()?8:0));
  Map<LocalDate,Map<String,JSONArray>> groups=new LinkedHashMap<>();
  Map<String,Integer> totals=new HashMap<>();
  try{for(JSONArray r:rows(video)){
   groups.computeIfAbsent(day(r.optLong(1)),k->new LinkedHashMap<>()).putIfAbsent(r.optString(0),r);totals.merge(group(r),1,Integer::sum);
  }}catch(Exception e){list.addView(b.btn("Cannot read history · Retry",this::render));return;}
  if(groups.isEmpty())list.addView(b.label(video?"No recent video playback":"No website visits",14,b.muted));
  Set<String> marks=new HashSet<>(Arrays.asList(prefs.getString("marks","").split("\n")));
  for(LocalDate date:groups.keySet()){
   long n=LocalDate.now().toEpochDay()-date.toEpochDay();
   String name=n==0?"Today":n==1?"Yesterday":n==2?"Two days ago":date.toString();
   Button header=b.btn((expanded.contains(date)?"− ":"+ ")+name+" · "+groups.get(date).size(),()->{if(!expanded.remove(date))expanded.add(date);render();});
   header.setContentDescription(name+(expanded.contains(date)?", expanded":", collapsed"));list.addView(header,-1,-2);
   if(!expanded.contains(date))continue;
   for(JSONArray row:groups.get(date).values()){
    String u=row.optString(0),title=prefs.getString("pageTitle:"+u,row.optString(2)),id=group(row);
    boolean saved=marks.contains(u);
    LinearLayout r=ListUi.row(b,null,b.blue,video?"play":"history",(picked.contains(id)?"✓ ":"")+(title.isEmpty()?android.net.Uri.parse(u).getHost():title),
     (video?row.optLong(3)+"s / "+row.optLong(4)+"s · ":"")+u+(totals.get(id)>1?" ×"+totals.get(id):""));
    r.setOnClickListener(v->{if(editing){if(!picked.remove(id))picked.add(id);render();return;}d.dismiss();b.go(u);if(video)b.flow.state(b.web).resume=row.optLong(3);});
    r.setOnLongClickListener(v->{b.choose("Visit",new String[]{"Open in background","Delete grouped visits","Add to navigation"},i->{
     if(i==0)b.flow.background(u);else if(i==1)confirm(Collections.singleton(id),0);
     else{for(RecentSites.Site s:RecentSites.saved())if(s.url.equals(u)){b.toast("Already saved");return;}RecentSites.save(new RecentSites.Site(u,title,true),false);b.toast("Saved");}
    });return true;});
    r.addView(b.glyph("book",saved?"Remove bookmark":"Bookmark",()->{
     if(!saved)b.remember("marks",u);else{
      ArrayList<String> links=new ArrayList<>(Arrays.asList(prefs.getString("marks","").split("\n")));links.remove(u);
      android.content.SharedPreferences.Editor edit=prefs.edit().putString("marks",String.join("\n",links));LibraryInfo.forget(edit,"marks",u);edit.apply();
     }render();
    }));((ImageButton)r.getChildAt(r.getChildCount()-1)).setColorFilter(saved?b.blue:b.muted);list.addView(r);
   }
  }
 }
}
