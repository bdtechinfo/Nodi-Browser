package io.nodi.browser;

import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import static io.nodi.browser.Transfers.prefs;

/** Live history, bookmark & pinned-shortcut autocomplete dropdown while typing in the URL/search box. */
final class UrlSuggestions {
 static final class Item {
  final String url,title,subtitle,icon;
  final int tint;
  final boolean fromHistory;
  final int score;
  Item(String url,String title,String subtitle,String icon,int tint,boolean fromHistory,int score){
   this.url=url;this.title=title;this.subtitle=subtitle;this.icon=icon;this.tint=tint;this.fromHistory=fromHistory;this.score=score;
  }
 }

 final Browser b;
 final LinearLayout overlayCard;
 LinearLayout inlineCard;
 EditText activeInput;
 private static final ExecutorService SEARCH=Executors.newSingleThreadExecutor();
 private Future<?> running;
 private Runnable pending;
 private int generation;
 void cancelPending(){
  generation++;
  if(pending!=null){b.clock.removeCallbacks(pending);pending=null;}
  if(running!=null){running.cancel(true);running=null;}
 }

 UrlSuggestions(Browser owner){
  b=owner;
  overlayCard=createCard();
  overlayCard.setTag("urlSuggestionsOverlay");
  overlayCard.setElevation(b.dp(10));
 }

 private LinearLayout createCard(){
  LinearLayout card=b.box(false);
  DrawableBg(card);
  card.setPadding(0,b.dp(4),0,b.dp(4));
  card.setVisibility(View.GONE);
  return card;
 }

 private void DrawableBg(LinearLayout card){
  GradientDrawable glass=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
   b.light?new int[]{Color.WHITE,0xfff3f6f8}:new int[]{0xff1b2731,0xff141d25});
  glass.setCornerRadius(b.dp(18));
  glass.setStroke(Math.max(1,b.dp(1)),0x486df2ce);
  card.setBackground(glass);
 }

 void attachInlineSlot(LinearLayout parent,int width){
  inlineCard=createCard();
  inlineCard.setTag("urlSuggestionsInline");
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(width,-2);
  lp.topMargin=b.dp(6);
  parent.addView(inlineCard,lp);
 }

 void ensureOverlayAttached(){
  if(b.frame==null)return;
  if(overlayCard.getParent()!=b.frame){
   if(overlayCard.getParent() instanceof ViewGroup)((ViewGroup)overlayCard.getParent()).removeView(overlayCard);
   FrameLayout.LayoutParams fp=new FrameLayout.LayoutParams(-1,-2,Gravity.TOP);
   fp.setMargins(b.dp(12),b.dp(4),b.dp(12),0);
   b.frame.addView(overlayCard,fp);
  }else{
   overlayCard.bringToFront();
  }
 }

 void hide(){
  cancelPending();
  overlayCard.setVisibility(View.GONE);
  overlayCard.removeAllViews();
  if(inlineCard!=null){
   inlineCard.setVisibility(View.GONE);
   inlineCard.removeAllViews();
  }
 }

 static List<Item> match(Browser b,String rawQuery,String currentTabUrl){
  String q=rawQuery==null?"":rawQuery.trim().toLowerCase(Locale.ROOT);
  String strippedQ=stripPrefix(q);
  Map<String,Item> found=new LinkedHashMap<>();

  if(prefs.getBoolean("flowHistory",true))for(String query:prefs.getString("submitted","").split("\n")){
   if(query.isEmpty())continue;int score=scoreMatch(strippedQ,query,query,65);
   if(score>=0)found.put(query,new Item(query,query,"","search",b.blue,false,score));
  }
  // 1) Browsing History FIRST (sorted by latest visit timestamp so newest searches/sites stay on top)
  String histRaw=prefs.getString("history","");
  if(!histRaw.isEmpty()){
   ArrayList<String> histList=new ArrayList<>(Arrays.asList(histRaw.split("\n")));
   histList.remove("");
   Collections.sort(histList,(x,y)->Long.compare(prefs.getLong("visit:"+y,0L),prefs.getLong("visit:"+x,0L)));
   int recencyBonus=68;
   for(String u:histList){
    if(!b.safe(u)||MediaLinks.transientUrl(u)||found.containsKey(u))continue;
    if(currentTabUrl!=null&&u.equals(currentTabUrl)&&strippedQ.isEmpty())continue;
    String host=prefs.getString("pageTitle:"+u,hostLabel(u));
    int sc=scoreMatch(strippedQ,host,u,Math.max(36,recencyBonus));
    recencyBonus=Math.max(36,recencyBonus-3);
    if(sc<0)continue;
    String when=LibraryInfo.date(u);
    String sub=cleanUrl(u)+(when.isEmpty()?"":"  ·  "+when);
    found.put(u,new Item(u,host,sub,"history",SettingsPanel.AMBER,true,sc));
    if(found.size()>=18)break;
   }
  }

  // 2) Pinned & saved Home shortcuts
  for(RecentSites.Site s:RecentSites.saved()){
   if(!b.safe(s.url)||MediaLinks.transientUrl(s.url)||found.containsKey(s.url))continue;
   int sc=scoreMatch(strippedQ,s.name,s.url,s.pin?30:20);
   if(sc<0)continue;
   found.put(s.url,new Item(s.url,s.name,cleanUrl(s.url),s.pin?"pin":"home",b.blue,false,sc));
  }

  // 3) Saved Bookmarks
  for(String u:prefs.getString("marks","").split("\n")){
   if(Thread.currentThread().isInterrupted())return Collections.emptyList();
   if(!b.safe(u)||MediaLinks.transientUrl(u)||found.containsKey(u))continue;
   String name=LibraryInfo.name(u);
   String folder=LibraryInfo.folder(u);
   String label=name.isEmpty()?hostLabel(u):name;
   int sc=scoreMatch(strippedQ,label+" "+folder,u,24);
   if(sc<0)continue;
   String sub=(folder.isEmpty()?"":folder+" · ")+cleanUrl(u);
   found.put(u,new Item(u,label,sub,"book",SettingsPanel.LAVENDER,false,sc));
  }

  if(found.isEmpty()&&!q.isEmpty()&&!q.contains("://"))found.put(q,new Item(rawQuery,rawQuery,"Search","search",b.blue,false,0));
  List<Item> list=new ArrayList<>(found.values());
  Collections.sort(list,(a,c)->Integer.compare(c.score,a.score));
  return list.size()>6?new ArrayList<>(list.subList(0,6)):list;
 }

 private static String stripPrefix(String value){
  int offset=value.startsWith("https://")?8:value.startsWith("http://")?7:0;
  return value.substring(value.startsWith("www.",offset)?offset+4:offset);
 }
 private static int scoreMatch(String q,String title,String url,int baseBonus){
  String clean=stripPrefix(url.toLowerCase(Locale.ROOT));
  String t=title==null?"":title.toLowerCase(Locale.ROOT);
  if(q.isEmpty())return baseBonus;
  if(clean.startsWith(q))return 120+baseBonus;
  if(t.startsWith(q))return 105+baseBonus;
  int slash=clean.indexOf('/');
  String host=slash>0?clean.substring(0,slash):clean;
  if(host.contains("."+q)||host.contains(q))return 85+baseBonus;
  if(t.contains(q))return 70+baseBonus;
  if(clean.contains(q))return 55+baseBonus;
  return -1;
 }

 private static String hostLabel(String url){
  try{
   String h=Uri.parse(url).getHost();
   if(h==null||h.isEmpty())return cleanUrl(url);
   return h.startsWith("www.")&&h.length()>4?h.substring(4):h;
  }catch(Exception e){return url;}
 }

 static String cleanUrl(String url){
  if(url==null)return "";
  String s=Browser.displayLink(url).replaceFirst("^https?://","");
  if(s.endsWith("/")&&s.indexOf('/')==s.length()-1)s=s.substring(0,s.length()-1);
  return s;
 }

 void update(EditText source,boolean inline){
  cancelPending();
  if(source==null||!source.hasFocus()){
   hide();
   return;
  }
  activeInput=source;
  String text=source.getText()==null?"":source.getText().toString();
  String trimmed=text.trim();
  String activeUrl=b.web==null?"":b.url(b.web);
  boolean onHome=b.web==null||activeUrl.isEmpty()||b.homeOverlay.contains(b.web);

  // When focused on a loaded page, don't cover the page until user modifies or clears the URL, or selects/types
  if(!onHome&&trimmed.equals(activeUrl)){
   hide();
   return;
  }
  // In inline Reduce-motion Home search, show suggestions as soon as the user types at least 1 character
  if(inline&&trimmed.isEmpty()&&!prefs.getBoolean("flowHistory",true)){
   hide();
   return;
  }

  if(prefs.getString("marks","").length()>4096||prefs.getString("history","").length()>4096){
   hide();
   int request=generation;
   pending=()->{
    pending=null;
    running=SEARCH.submit(()->{
     List<Item> results=match(b,trimmed,activeUrl);
     if(Thread.currentThread().isInterrupted())return;
     b.clock.post(()->{
      if(generation!=request||!b.appVisible||b.isFinishing()||b.isDestroyed()
         ||b.urlSuggestions!=this||!source.hasFocus()||!text.contentEquals(source.getText()))return;
      running=null;
      showResults(source,inline,trimmed,results);
     });
    });
   };
   b.clock.postDelayed(pending,70);
   return;
  }
  showResults(source,inline,trimmed,match(b,trimmed,activeUrl));
 }

 private void showResults(EditText source,boolean inline,String trimmed,List<Item> items){
  if(items.isEmpty()){
   hide();
   return;
  }

  LinearLayout target=inline&&inlineCard!=null?inlineCard:overlayCard;
  if(target==overlayCard){
   if(inlineCard!=null)inlineCard.setVisibility(View.GONE);
   ensureOverlayAttached();
  }else{
   overlayCard.setVisibility(View.GONE);
  }

  target.removeAllViews();

  // Header caption inside suggestion dropdown
  LinearLayout capRow=b.box(true);
  capRow.setPadding(b.dp(13),b.dp(4),b.dp(10),b.dp(2));
  TextView cap=b.label(trimmed.isEmpty()?"RECENT HISTORY & SAVED":"SUGGESTIONS",10,b.blue);
  cap.setPadding(0,0,0,0);
  cap.setLetterSpacing(0.09f);
  cap.setTypeface(Typeface.create("sans-serif-medium",0));
  capRow.addView(cap,new LinearLayout.LayoutParams(0,-2,1));
  target.addView(capRow);

  boolean paired=items.size()>1&&b.getResources().getConfiguration().screenWidthDp>=360&&!b.largeText();
  for(Item candidate:items)if(!"search".equals(candidate.icon)||candidate.title.length()>12)paired=false;
  LinearLayout pair=null;
  for(int i=0;i<items.size();i++){
   final Item item=items.get(i);
   if(i>0&&!paired){
    View div=new View(b);
    div.setBackgroundColor(b.light?b.divider():0x1fffffff);
    LinearLayout.LayoutParams dlp=new LinearLayout.LayoutParams(-1,1);
    dlp.setMargins(b.dp(38),0,b.dp(12),0);
    target.addView(div,dlp);
   }
   LinearLayout row=b.box(true);
   row.setMinimumHeight(b.dp(40));
   row.setPadding(b.dp(10),b.dp(2),b.dp(5),b.dp(2));
   row.setBackground(new RippleDrawable(ColorStateList.valueOf(0x24a1e3cf),null,b.bg(Color.WHITE,12)));
   row.setTag("urlSuggest"+i);

   ImageView icon=new ImageView(b);
   icon.setImageDrawable(b.icon(item.icon,12,item.tint));
   GradientDrawable ibg=b.bg(0x1c000000|(item.tint&0xffffff),7);
   ibg.setStroke(1,0x2e000000|(item.tint&0xffffff));
   icon.setBackground(ibg);
   icon.setPadding(b.dp(4),b.dp(4),b.dp(4),b.dp(4));
   row.addView(icon,b.dp(20),b.dp(20));

   LinearLayout textCol=b.box(false);
   textCol.setPadding(b.dp(8),0,b.dp(6),0);
   TextView t1=b.label(item.title,13,b.ink);
   t1.setPadding(0,0,0,0);
   t1.setSingleLine();
   t1.setEllipsize(TextUtils.TruncateAt.END);
   t1.setTypeface(Typeface.create("sans-serif-medium",0));
   textCol.addView(t1);

   TextView t2=b.label(item.subtitle,11,b.muted);
   t2.setPadding(0,b.dp(1),0,0);
   t2.setSingleLine();
   t2.setEllipsize(TextUtils.TruncateAt.MIDDLE);
   if(!item.subtitle.isEmpty())textCol.addView(t2);
   if(!trimmed.isEmpty())for(TextView field:new TextView[]{t1,t2}){
    String str=field.getText().toString();int at=str.toLowerCase(Locale.ROOT).indexOf(trimmed.toLowerCase(Locale.ROOT));
    if(at>=0&&at+trimmed.length()<=str.length()){
     android.text.SpannableString hi=new android.text.SpannableString(str);
     hi.setSpan(new android.text.style.StyleSpan(Typeface.BOLD),at,at+trimmed.length(),0);field.setText(hi);
    }
   }
   row.addView(textCol,new LinearLayout.LayoutParams(0,-2,1));

   // Keep the touch target larger than the visible glyph.
   if(item.fromHistory){
    ImageButton delBtn=b.glyph("trash","Remove "+item.url,()->{
     removeHistoryItem(item.url);
     update(source,inline);
     b.toast("Removed from history");
    });
    delBtn.setMinimumWidth(b.dp(28));
    delBtn.setMinimumHeight(b.dp(28));
    delBtn.setScaleType(ImageView.ScaleType.FIT_CENTER);
    delBtn.setPadding(b.dp(9),b.dp(9),b.dp(9),b.dp(9));
    delBtn.setImageDrawable(b.icon("trash",12,0xffff7b72));
    row.addView(delBtn,b.dp(32),b.dp(36));
   }

   // Fill-into-address-bar button (↖) so user can edit URL before navigating
   ImageButton fillBtn=b.glyph("fill_up","Fill URL "+item.url,()->{
    if(activeInput!=null){
     activeInput.setText(item.url);
     activeInput.setSelection(activeInput.getText().length());
     if(b.safe(item.url))b.getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(activeInput.getWindowToken(),0);
    }
   });
   fillBtn.setMinimumWidth(b.dp(28));
   fillBtn.setMinimumHeight(b.dp(28));
   fillBtn.setScaleType(ImageView.ScaleType.FIT_CENTER);
   fillBtn.setPadding(b.dp(9),b.dp(9),b.dp(9),b.dp(9));
   fillBtn.setImageDrawable(b.icon("fill_up",12,b.muted));
   row.addView(fillBtn,b.dp(32),b.dp(36));

   row.setOnClickListener(v->{
    hide();
    b.go(item.url);
   });
   if(item.fromHistory){
    row.setOnLongClickListener(v->{
     removeHistoryItem(item.url);
     update(source,inline);
     b.toast("Removed from history");
     return true;
    });
   }
   if(paired){
    if(i%2==0){pair=b.box(true);target.addView(pair);}
    b.cell(pair,row);
   }else target.addView(row);
  }

  if(target.getVisibility()!=View.VISIBLE){
   target.setVisibility(View.VISIBLE);
   if(b.motion()){
    target.setAlpha(0f);
    target.setTranslationY(-b.dp(6));
    target.animate().alpha(1f).translationY(0f).setDuration(150).setInterpolator(Browser.SMOOTH_OUT).start();
   }
  }
 }

 static void removeHistoryItem(String targetUrl){
  ArrayList<String> list=new ArrayList<>(Arrays.asList(prefs.getString("history","").split("\n")));
  list.remove("");
  if(list.remove(targetUrl)){
   android.content.SharedPreferences.Editor ed=prefs.edit();
   LibraryInfo.forget(ed,"history",targetUrl);VisitLog.forget(ed,Collections.singleton(targetUrl));
   if(list.isEmpty())ed.remove("history");
   else ed.putString("history",String.join("\n",list));
   ed.apply();
  }
 }
}
