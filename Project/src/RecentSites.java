package io.nodi.browser;

import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.net.URI;
import java.util.*;
import org.json.*;
import static io.nodi.browser.Transfers.prefs;

/** Two-row local shortcut grid. Pinned sites stay fixed; history suggestions never copy paths, queries or credentials. */
final class RecentSites extends HorizontalScrollView implements SharedPreferences.OnSharedPreferenceChangeListener {
 static final String KEY="homeShortcuts";
 static final String HIDDEN_KEY="homeShortcutsHidden";
 private static final int[] PALETTE={0xffa1e3cf,0xffabcfff,0xffcbbefd,0xffffcc97,0xff9ef4db,0xfff2b8c6};
 final Browser b;
 final LinearLayout grid,rowTop,rowBottom;

 static class Site {
  final String url,name;
  final boolean pin;
  Site(String url,String name,boolean pin){this.url=url;this.name=name;this.pin=pin;}
 }

 RecentSites(Browser owner){
  super(owner);
  b=owner;
  setHorizontalScrollBarEnabled(false);
  setFillViewport(true);
  grid=b.box(false);
  grid.setPadding(b.dp(6),b.dp(6),b.dp(6),b.dp(6));
  rowTop=b.box(true);
  rowBottom=b.box(true);
  grid.addView(rowTop,new LinearLayout.LayoutParams(-1,-2));
  LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-1,-2);
  bp.topMargin=b.dp(2);
  grid.addView(rowBottom,bp);
  addView(grid,new LayoutParams(-1,-2));
  render();
 }

 protected void onAttachedToWindow(){super.onAttachedToWindow();prefs.registerOnSharedPreferenceChangeListener(this);}
 protected void onDetachedFromWindow(){prefs.unregisterOnSharedPreferenceChangeListener(this);super.onDetachedFromWindow();}
 public void onSharedPreferenceChanged(SharedPreferences p,String k){
  if(k==null||KEY.equals(k)||HIDDEN_KEY.equals(k)||"history".equals(k)||"saveHistory".equals(k))render();
 }

 static URI parse(String value){
  try{
   if(value==null)return null;
   String trimmed=value.trim();
   if(trimmed.isEmpty())return null;
   URI u=new URI(trimmed.contains("://")?trimmed:"https://"+trimmed);
   if(u.getHost()==null||u.getUserInfo()!=null||u.getPort()>65535)return null;
   return "https".equals(u.getScheme())||"http".equals(u.getScheme())?u:null;
  }catch(Exception invalid){return null;}
 }

 static String cleanHostLabel(String host){
  if(host==null)return "Site";
  String h=host.startsWith("www.")&&host.length()>4?host.substring(4):host;
  int dot=h.indexOf('.');
  String core=dot>0&&!h.matches("[0-9.]+")?h.substring(0,dot):h;
  if(core.isEmpty())return h;
  return core.substring(0,1).toUpperCase(Locale.ROOT)+core.substring(1);
 }

 static Set<String> hiddenHosts(){
  Set<String> set=new HashSet<>();
  String raw=prefs.getString(HIDDEN_KEY,"");
  if(!raw.isEmpty())for(String h:raw.split("\n"))if(!h.trim().isEmpty())set.add(h.trim().toLowerCase(Locale.ROOT));
  return set;
 }

 static void hideHost(String authority,boolean hide){
  if(authority==null||authority.isEmpty())return;
  Set<String> set=hiddenHosts();
  String key=authority.toLowerCase(Locale.ROOT);
  if(hide)set.add(key);else set.remove(key);
  prefs.edit().putString(HIDDEN_KEY,String.join("\n",set)).apply();
 }

 static String normalizeUrl(URI u){
  if(u==null)return "";
  return u.getPath()==null||u.getPath().isEmpty()?(u.toString()+"/"):u.toString();
 }

 static List<Site> saved(){
  List<Site> out=new ArrayList<>();
  Set<String> seenUrls=new HashSet<>();
  try{
   JSONArray data=new JSONArray(prefs.getString(KEY,"[]"));
   for(int i=0;i<data.length();i++){
    JSONObject o=data.getJSONObject(i);
    URI u=parse(o.optString("url"));
    String norm=normalizeUrl(u);
    if(!o.optString("name").trim().isEmpty()&&u!=null&&seenUrls.add(norm))
     out.add(new Site(norm,o.getString("name"),o.optBoolean("pin")));
   }
  }catch(JSONException ignored){}
  return out;
 }

 static void save(Site site,boolean remove){
  URI parsed=parse(site.url);
  String normUrl=parsed!=null?normalizeUrl(parsed):site.url;
  Site normalizedSite=new Site(normUrl,site.name,site.pin);
  List<Site> list=saved();
  list.removeIf(s->s.url.equals(normUrl));
  if(!remove){
   if(parsed!=null)hideHost(parsed.getAuthority(),false);
   list.add(normalizedSite);
  }
  JSONArray data=new JSONArray();
  for(Site s:list){
   Map<String,Object> m=new HashMap<>();
   m.put("url",s.url);m.put("name",s.name);m.put("pin",s.pin);
   data.put(new JSONObject(m));
  }
  prefs.edit().putString(KEY,data.toString()).apply();
 }

 static List<Site> sites(){
  List<Site> result=saved();
  Collections.sort(result,(x,y)->Boolean.compare(y.pin,x.pin));
  if(!prefs.getBoolean("saveHistory",true))return result;
  Set<String> seen=new HashSet<>(hiddenHosts());
  for(Site s:result){
   URI u=parse(s.url);
   if(u!=null)seen.add(u.getAuthority().toLowerCase(Locale.ROOT));
  }
  int n=0;
  for(String link:prefs.getString("history","").split("\n")){
   URI u=parse(link);
   if(u==null||!seen.add(u.getAuthority().toLowerCase(Locale.ROOT)))continue;
   result.add(new Site(u.getScheme()+"://"+u.getAuthority()+"/",cleanHostLabel(u.getHost()),false));
   if(++n==9)break;
  }
  return result;
 }

 int cellWidth(){
  int screenW=b.getResources().getDisplayMetrics().widthPixels;
  int cardW=Math.min(b.dp(440),screenW-b.dp(32))-b.dp(12);
  int cols=screenW<b.dp(330)?3:4;
  return Math.max(b.dp(68),cardW/cols);
 }

 void render(){
  rowTop.removeAllViews();
  rowBottom.removeAllViews();
  List<Site> stored=saved();
  List<Site> all=sites();
  int cellW=cellWidth();

  List<View> cells=new ArrayList<>();
  for(Site site:all){
   boolean manual=stored.stream().anyMatch(s->s.url.equals(site.url));
   View cell=tile(site.name,site.url,site.pin,false,cellW);
   cell.setOnClickListener(v->b.go(site.url));
   cell.setOnLongClickListener(v->{
    String pinLabel=site.pin?"Unpin shortcut":"Pin shortcut";
    String[] actions=manual||site.pin
     ?new String[]{pinLabel,"Edit shortcut","Remove shortcut"}
     :new String[]{pinLabel,"Edit shortcut","Hide from shortcuts"};
    b.choose(site.name,actions,i->{
     if(i==0){
      save(new Site(site.url,site.name,!site.pin),false);
      if(!site.pin)post(()->smoothScrollTo(0,0));
     }else if(i==1){
      editor(site);
     }else if(i==2){
      if(manual||site.pin)save(site,true);
      else{
       URI u=parse(site.url);
       if(u!=null)hideHost(u.getAuthority(),true);
      }
     }
    });
    return true;
   });
   cells.add(cell);
  }
  View addTile=tile("Add shortcut","",false,true,cellW);
  addTile.setTag("addShortcut");
  addTile.setOnClickListener(v->editor(null));
  cells.add(addTile);

  // Arrange cleanly into 2 balanced rows: first 4 in top row, next 4 in bottom row, overflow alternates horizontally
  int total=cells.size();
  int cols=Math.max(4,(total+1)/2);
  if(total<=4){
   for(View c:cells)rowTop.addView(c,new LinearLayout.LayoutParams(cellW,-2));
   rowBottom.setVisibility(View.GONE);
  }else{
   rowBottom.setVisibility(View.VISIBLE);
   int topCount=Math.min(cols,Math.max(4,(total+1)/2));
   for(int i=0;i<total;i++){
    LinearLayout target=i<topCount?rowTop:rowBottom;
    target.addView(cells.get(i),new LinearLayout.LayoutParams(cellW,-2));
   }
  }
 }

 View tile(String title,String url,boolean pinned,boolean add,int width){
  LinearLayout cell=b.box(false);
  cell.setGravity(Gravity.CENTER_HORIZONTAL);
  cell.setBackground(b.control(0,16));
  cell.setPadding(b.dp(4),b.dp(7),b.dp(4),b.dp(7));
  cell.setFocusable(true);
  b.press(cell);

  FrameLayout badgeWrap=new FrameLayout(b);
  int accent=add?b.blue:PALETTE[Math.abs((url.isEmpty()?title:url).hashCode())%PALETTE.length];
  GradientDrawable circle=b.bg(add?0x266df2ce:((accent&0x00ffffff)|0x1f000000),22);
  circle.setStroke(1,add?0x556df2ce:(pinned?0x88a1e3cf:((accent&0x00ffffff)|0x33000000)));

  if(add){
   ImageView plus=new ImageView(b);
   plus.setImageDrawable(b.icon("plus",18,b.blue));
   plus.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
   plus.setBackground(circle);
   badgeWrap.addView(plus,new FrameLayout.LayoutParams(b.dp(42),b.dp(42),Gravity.CENTER));
  }else{
   String initial=title.trim().isEmpty()?"•":title.trim().substring(0,title.trim().offsetByCodePoints(0,1)).toUpperCase(Locale.ROOT);
   TextView mark=b.label(initial,16,accent);
   mark.setPadding(0,0,0,0);
   mark.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));
   mark.setGravity(Gravity.CENTER);
   mark.setBackground(circle);
   badgeWrap.addView(mark,new FrameLayout.LayoutParams(b.dp(42),b.dp(42),Gravity.CENTER));
   if(pinned){
    ImageView pinBadge=new ImageView(b);
    pinBadge.setImageDrawable(b.icon("pin",10,b.base));
    pinBadge.setPadding(b.dp(2),b.dp(2),b.dp(2),b.dp(2));
    GradientDrawable pinBg=new GradientDrawable();
    pinBg.setShape(GradientDrawable.OVAL);
    pinBg.setColor(b.blue);
    pinBg.setStroke(Math.max(1,b.dp(1)),b.panel);
    pinBadge.setBackground(pinBg);
    badgeWrap.addView(pinBadge,new FrameLayout.LayoutParams(b.dp(15),b.dp(15),Gravity.END|Gravity.BOTTOM));
   }
  }
  cell.addView(badgeWrap,new LinearLayout.LayoutParams(b.dp(44),b.dp(44)));

  TextView name=b.label(add?"Add":title,11,pinned?b.blue:(add?b.muted:b.ink));
  name.setSingleLine();
  name.setGravity(Gravity.CENTER);
  name.setEllipsize(TextUtils.TruncateAt.END);
  name.setPadding(b.dp(2),b.dp(5),b.dp(2),0);
  cell.addView(name,new LinearLayout.LayoutParams(-1,-2));
  cell.setContentDescription((pinned?"Pinned shortcut: ":add?"":("Shortcut: "))+title);
  return cell;
 }

 void editor(Site existing){
  LinearLayout form=b.box(false);
  form.setPadding(b.dp(6),b.dp(4),b.dp(6),b.dp(2));

  TextView nameCap=b.label("Name",11,b.muted);
  nameCap.setPadding(b.dp(8),b.dp(2),b.dp(8),b.dp(2));
  form.addView(nameCap);
  EditText title=b.input("Shortcut name");
  title.setTag("shortcutName");
  if(existing!=null)title.setText(existing.name);
  b.line(form,title);

  TextView urlCap=b.label("URL",11,b.blue);
  urlCap.setPadding(b.dp(8),b.dp(8),b.dp(8),b.dp(2));
  form.addView(urlCap);
  EditText url=b.input("https://example.com");
  url.setTag("shortcutUrl");
  url.setInputType(17);
  if(existing!=null)url.setText(existing.url);
  b.line(form,url);

  CheckBox pinBox=new CheckBox(b);
  pinBox.setText("Pin to top (never replaced by history)");
  pinBox.setTextColor(b.ink);
  pinBox.setTextSize(13);
  pinBox.setChecked(existing==null||existing.pin);
  pinBox.setButtonTintList(android.content.res.ColorStateList.valueOf(b.blue));
  pinBox.setMinHeight(b.dp(42));
  b.line(form,pinBox);

  Prompt dialog=new Prompt.Builder(b).centered()
    .setTitle(existing==null?"Add shortcut":"Edit shortcut")
    .setView(form)
    .setNegativeButton("Cancel",null)
    .setPositiveButton("Save",null)
    .show();
  Button saveBtn=dialog.getButton(-1);
  saveBtn.setBackground(b.control(b.blue,18));
  saveBtn.setTextColor(b.base);
  Button cancelBtn=dialog.getButton(-2);
  cancelBtn.setBackground(b.control(Color.TRANSPARENT,18));
  cancelBtn.setTextColor(b.blue);
  saveBtn.setOnClickListener(v->{
   URI u=parse(url.getText().toString().trim());
   if(u==null){url.setError("Enter a valid website address");return;}
   String label=title.getText().toString().trim();
   String normalized=normalizeUrl(u);
   if(existing==null||!existing.url.equals(normalized)){
    for(Site s:saved())if(s.url.equals(normalized)){url.setError("Already saved");return;}
   }
   if(existing!=null&&!existing.url.equals(normalized))save(existing,true);
   save(new Site(normalized,label.isEmpty()?cleanHostLabel(u.getHost()):label,pinBox.isChecked()),false);
   dialog.dismiss();
  });
 }
}
