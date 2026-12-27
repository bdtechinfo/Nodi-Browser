package io.nodi.browser;

import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.net.URI;
import java.util.*;
import org.json.*;
import static io.nodi.browser.Transfers.prefs;

/** Local shortcut list. History suggestions never copy paths, queries or credentials. */
final class RecentSites extends HorizontalScrollView implements SharedPreferences.OnSharedPreferenceChangeListener {
 static final String KEY="homeShortcuts";
 final Browser b;
 final LinearLayout row;
 static class Site {
  final String url,name;
  final boolean pin;
  Site(String url,String name,boolean pin){this.url=url;this.name=name;this.pin=pin;}
 }
 RecentSites(Browser owner){
  super(owner);b=owner;row=b.box(true);addView(row);setHorizontalScrollBarEnabled(false);
  render();
 }
 protected void onAttachedToWindow(){super.onAttachedToWindow();prefs.registerOnSharedPreferenceChangeListener(this);}
 protected void onDetachedFromWindow(){prefs.unregisterOnSharedPreferenceChangeListener(this);super.onDetachedFromWindow();}
 public void onSharedPreferenceChanged(SharedPreferences p,String k){
  if(k==null||KEY.equals(k)||"history".equals(k)||"saveHistory".equals(k))render();
 }
 static URI parse(String value){
  try{
   URI u=new URI(value.contains("://")?value:"https://"+value);
   if(u.getHost()==null||u.getUserInfo()!=null||u.getPort()>65535)return null;
   return "https".equals(u.getScheme())||"http".equals(u.getScheme())?u:null;
  }catch(Exception invalid){return null;}
 }
 static List<Site> saved(){
  List<Site> out=new ArrayList<>();
  try{
   JSONArray data=new JSONArray(prefs.getString(KEY,"[]"));
   for(int i=0;i<data.length();i++){
    JSONObject o=data.getJSONObject(i);
    if(!o.optString("name").trim().isEmpty()&&parse(o.getString("url"))!=null)out.add(new Site(o.getString("url"),o.getString("name"),o.optBoolean("pin")));
   }
  }catch(JSONException ignored){}
  return out;
 }
 static void save(Site site,boolean remove){
  List<Site> list=saved();list.removeIf(s->s.url.equals(site.url));
  if(!remove)list.add(site);
  JSONArray data=new JSONArray();
  for(Site s:list){
   Map<String,Object> m=new HashMap<>();m.put("url",s.url);m.put("name",s.name);m.put("pin",s.pin);
   data.put(new JSONObject(m));
  }
  prefs.edit().putString(KEY,data.toString()).apply();
 }
 static List<Site> sites(){
  List<Site> result=saved();
  Collections.sort(result,(x,y)->Boolean.compare(y.pin,x.pin));
  if(!prefs.getBoolean("saveHistory",true))return result;
  Set<String> seen=new HashSet<>();
  for(Site s:result)seen.add(parse(s.url).getAuthority().toLowerCase(Locale.ROOT));
  int n=0;
  for(String link:prefs.getString("history","").split("\n")){
   URI u=parse(link);
   if(u==null||!seen.add(u.getAuthority().toLowerCase(Locale.ROOT)))continue;
   result.add(new Site(u.getScheme()+"://"+u.getAuthority()+"/",u.getHost(),false));
   if(++n==8)break;
  }
  return result;
 }
 void render(){
  row.removeAllViews();
  tile("Add",false,true).setOnClickListener(v->editor());
  List<Site> stored=saved();
  for(Site site:sites()){
   boolean manual=stored.stream().anyMatch(s->s.url.equals(site.url));
   View cell=tile(site.name,site.pin,false);
   cell.setOnClickListener(v->b.go(site.url));
   cell.setOnLongClickListener(v->{
    String action=site.pin?"Unpin":"Pin";
    b.choose(site.name,manual?new String[]{action,"Remove shortcut"}:new String[]{action},i->{
     save(new Site(site.url,site.name,!site.pin),i==1);
     if(i==0&&!site.pin)post(()->scrollTo(0,0));
    });return true;
   });
  }

 }
 View tile(String title,boolean pinned,boolean add){
  LinearLayout cell=b.box(false);cell.setGravity(Gravity.CENTER);cell.setBackground(b.control(0,16));
  cell.setPadding(b.dp(4),b.dp(8),b.dp(4),b.dp(8));
  TextView mark=b.label(add?"+":title.substring(0,title.offsetByCodePoints(0,1)).toUpperCase(Locale.ROOT),add?21:16,b.blue);
  mark.setTypeface(Typeface.DEFAULT_BOLD);mark.setGravity(Gravity.CENTER);mark.setBackground(b.bg(0xff394944,20));
  cell.addView(mark,b.dp(36),b.dp(36));
  TextView name=b.label((pinned?"★ ":"")+title,11,pinned?b.blue:b.ink);
  name.setSingleLine();name.setGravity(Gravity.CENTER);name.setEllipsize(TextUtils.TruncateAt.END);
  name.setPadding(0,b.dp(4),0,0);cell.addView(name,-1,-2);
  row.addView(cell,b.dp(78),-2);return cell;
 }
 void editor(){
  LinearLayout form=b.box(false);EditText title=b.input("Name"),url=b.input("URL");
  url.setInputType(17);b.line(form,title);b.line(form,url);
  Prompt dialog=new Prompt.Builder(b).setTitle("Add shortcut").setView(form)
    .setNegativeButton("Cancel",null).setPositiveButton("Save",null).show();
  dialog.getButton(-1).setOnClickListener(v->{
   URI u=parse(url.getText().toString().trim());
   if(u==null){url.setError("Enter a valid website address");return;}
   String label=title.getText().toString().trim();
   String link=u.toString();
   for(Site s:saved())if(s.url.equals(link)){url.setError("Already saved");return;}
   save(new Site(link,label.isEmpty()?u.getHost():label,false),false);dialog.dismiss();
  });
 }
}
