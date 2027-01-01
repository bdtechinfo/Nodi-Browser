package io.nodi.browser;
import android.app.Dialog;
import android.content.SharedPreferences;
import android.view.*;
import android.widget.*;
import java.util.*;
import static io.nodi.browser.Transfers.prefs;
final class FolderPanel {
 static final String SEP=BookmarkTree.SEP;
 static final String[] SORT={"Manual","Newest","Oldest","Last opened","A–Z","Z–A"};
 final Browser b;final Dialog d;final TextView heading;final EditText search;final ListView list;
 String path="";boolean compact=prefs.getBoolean("folderCompact",false);
 int sort=Browser.option("folderSort",0,SORT.length);
 static String parent(String p){int i=p.lastIndexOf(SEP);return i<0?"":p.substring(0,i);}
 static String name(String p){int i=p.lastIndexOf(SEP);return i<0?p:p.substring(i+SEP.length());}
 static String join(String a,String z){return a.isEmpty()?z:a+SEP+z;}
 static boolean inside(String p,String base){return base.isEmpty()||p.equals(base)||p.startsWith(base+SEP);}
 static String direct(String p,String base){
  if(p.equals(base)||!inside(p,base))return null;
  int i=p.indexOf(SEP,base.isEmpty()?0:base.length()+SEP.length());return i<0?p:p.substring(0,i);
 }
 static ArrayList<String> read(String key){ArrayList<String> a=new ArrayList<>(Arrays.asList(prefs.getString(key,"").split("\n")));a.remove("");return a;}
 static LinkedHashSet<String> folders(){
  LinkedHashSet<String> a=new LinkedHashSet<>(read("emptyFolders"));
  for(String u:read("marks")){String p=LibraryInfo.folder(u);while(!p.isEmpty()&&a.add(p))p=parent(p);}
  return a;
 }
 FolderPanel(Browser owner){
  b=owner;d=new Dialog(b,b.panelTheme());
  LinearLayout body=b.box(false),head=b.box(true);body.setBackgroundColor(b.base);
  head.addView(b.glyph("back","Back",this::back));b.cell(head,heading=b.label("Bookmarks bar",18,b.ink));heading.setSingleLine();
  head.addView(b.glyph("plus","New folder",()->editFolder(null)));
  head.addView(b.glyph("menu","Sort and layout",this::options));head.addView(b.glyph("close","Close",d::dismiss));body.addView(head);
  search=b.input("Search this folder");list=new ListView(b);list.addHeaderView(search,null,false);list.setDivider(null);body.addView(list,new LinearLayout.LayoutParams(-1,0,1));
  search.addTextChangedListener(new android.text.TextWatcher(){
   public void beforeTextChanged(CharSequence s,int i,int j,int k){}
   public void onTextChanged(CharSequence s,int i,int j,int k){}
   public void afterTextChanged(android.text.Editable s){render();}
  });
  d.setContentView(body);d.setOnKeyListener((x,k,e)->{if(k!=KeyEvent.KEYCODE_BACK)return false;if(e.getAction()==1)back();return true;});
  body.setFocusableInTouchMode(true);body.requestFocus();b.openFullPanel(d);render();
 }
 void options(){b.choose("Bookmarks",new String[]{compact?"Visual":"Compact","Sort","All bookmarks · select and edit"},i->{
  if(i==0){compact=!compact;prefs.edit().putBoolean("folderCompact",compact).apply();render();}
  if(i==1)b.choose("Sort",SORT,j->{sort=j;prefs.edit().putInt("folderSort",j).apply();render();});
  if(i==2){d.dismiss();b.links("marks");}
 });}
 void back(){if(search.length()>0)search.setText("");else if(path.isEmpty())d.dismiss();else enter(parent(path));}
 void enter(String p){path=p;search.setText("");search.clearFocus();render();list.setSelection(0);}
 void render(){
  if(!path.isEmpty()){
   Set<String> available=folders();String start=path;
   while(!path.isEmpty()&&!available.contains(path))path=parent(path);
   if(!path.equals(start))b.toast("Folder no longer available");
  }
  heading.setText(path.isEmpty()?"Bookmarks bar":name(path));
  String q=search.getText().toString().trim().toLowerCase(Locale.ROOT);
  LinkedHashMap<String,Integer> counts=new LinkedHashMap<>();
  ArrayList<String> urls=read("marks"),rows=new ArrayList<>();Set<String> dirs=new HashSet<>();
  for(String u:urls){
   String folder=LibraryInfo.folder(u);if(!inside(folder,path))continue;
   String child=direct(folder,path);
   if(child!=null){if(!counts.containsKey(child)&&q.isEmpty())rows.add("\n"+child);counts.merge(child,1,Integer::sum);}
   if(q.isEmpty()?child==null:(LibraryInfo.name(u)+" "+u+" "+folder).toLowerCase(Locale.ROOT).contains(q))rows.add(u);
  }
  for(String f:read("emptyFolders")){String child=direct(f,path);if(child!=null){if(!counts.containsKey(child)&&q.isEmpty())rows.add("\n"+child);counts.putIfAbsent(child,0);}}
  for(String f:counts.keySet())if(name(f).toLowerCase(Locale.ROOT).contains(q))dirs.add(f);
  if(sort==2)Collections.reverse(rows);
  if(sort==3)rows.sort(Comparator.comparingLong(u->-prefs.getLong("opened:"+u,0)));
  if(!q.isEmpty())for(String f:counts.keySet())if(dirs.contains(f))rows.add("\n"+f);
  if(sort>=4)rows.sort((x,y)->(sort==4?1:-1)*title(x).compareToIgnoreCase(title(y)));
  list.setAdapter(new BaseAdapter(){
   public int getCount(){return Math.max(rows.size(),1);}
   public String getItem(int i){return rows.isEmpty()?"":rows.get(i);}
   public boolean hasStableIds(){return true;}
   public long getItemId(int i){String key=getItem(i);if(key.startsWith("\n"))key=prefs.getString("folderId:"+key.substring(1),key);return UUID.nameUUIDFromBytes(key.getBytes(java.nio.charset.StandardCharsets.UTF_8)).getMostSignificantBits();}
   public View getView(int i,View old,ViewGroup parent){
    String key=getItem(i);if(key.isEmpty())return b.label(q.isEmpty()?"This folder is empty":"No matches",14,b.muted);
    boolean folder=key.startsWith("\n");String value=folder?key.substring(1):key;
    String text=title(key),detail=folder?counts.get(value)+" bookmarks":(q.isEmpty()?"":LibraryInfo.folder(value)+" · ")+value;
    if(compact&&folder){text+=" ("+counts.get(value)+")";detail=null;}
    LinearLayout row=ListUi.row(b,null,b.blue,folder?"folder":"book",text,detail);
    if(compact){row.setPadding(b.dp(8),0,b.dp(4),0);ListUi.title(row).setTextSize(13);}
    row.setMinimumHeight(b.dp(compact?48:60));ListUi.title(row).setSingleLine();
    row.setOnClickListener(v->{if(folder)enter(value);else{prefs.edit().putLong("opened:"+value,System.currentTimeMillis()).apply();d.dismiss();b.go(value);}});
    row.addView(b.glyph("menu","Actions for "+text,()->actions(value,folder)));return row;
   }
  });
 }
 String title(String key){if(key.startsWith("\n"))return name(key.substring(1));String n=LibraryInfo.name(key);return n.isEmpty()?key:n;}
 void editFolder(String old){
  EditText input=b.input("Folder name");if(old!=null)input.setText(name(old));
  new Prompt.Builder(b).setTitle(old==null?"New folder":"Rename folder").setView(input).setNegativeButton("Cancel",null).setPositiveButton("Save",(x,i)->{
   String n=input.getText().toString().trim();if(n.isEmpty()||n.contains("/")||n.contains("\n")){b.toast("Invalid folder name");return;}
   change(old,join(old==null?path:parent(old),n),true);
  }).show();
 }
 void actions(String value,boolean folder){
  b.choose(folder?name(value):title(value),new String[]{"Edit","Move","Delete"},i->{
   if(i==0){if(folder){editFolder(value);return;}
    EditText label=b.input("Bookmark title");label.setText(LibraryInfo.name(value));
    new Prompt.Builder(b).setTitle("Edit bookmark").setView(label).setNegativeButton("Cancel",null).setPositiveButton("Save",(x,j)->{
     String old=LibraryInfo.name(value);prefs.edit().putString("name:"+value,label.getText().toString()).apply();render();
     b.flow.notice("Saved","Undo",()->{prefs.edit().putString("name:"+value,old).apply();render();});
    }).show();
   }else if(i==1){
    ArrayList<String> choices=new ArrayList<>(folders());choices.removeIf(p->folder&&inside(p,value));choices.add(0,"Bookmarks bar");
    b.choose("Move to",choices.toArray(new String[0]),j->{String dest=j==0?"":choices.get(j);change(value,folder?join(dest,name(value)):dest,folder);});
   }else{
    int count=0;for(String u:read("marks"))if(folder?inside(LibraryInfo.folder(u),value):u.equals(value))count++;
    new Prompt.Builder(b).setTitle("Delete "+count+" bookmarks"+(folder?" and this folder tree":"")+"?").setNegativeButton("Cancel",null).setPositiveButton("Delete",(x,j)->change(value,null,folder)).show();
   }
  });
 }
 void change(String old,String dest,boolean folder){
  LinkedHashSet<String> dirs=folders();
  if(folder&&dest!=null&&(dirs.contains(dest)||old!=null&&inside(dest,old))){b.toast("Choose a different folder");return;}
  SharedPreferences.Editor e=prefs.edit();ArrayList<String> urls=read("marks");
  if(old!=null){
   for(String u:new ArrayList<>(urls)){
    String p=LibraryInfo.folder(u);if(folder?!inside(p,old):!u.equals(old))continue;
    if(dest==null){urls.remove(u);LibraryInfo.forget(e,"marks",u);e.remove("opened:"+u);}
    else e.putString("folder:"+u,folder?dest+p.substring(old.length()):dest);
   }
   if(folder)for(String f:new ArrayList<>(dirs))if(inside(f,old)){
    dirs.remove(f);String id=prefs.getString("folderId:"+f,"\n"+f);e.remove("folderId:"+f);
    if(dest!=null){String moved=dest+f.substring(old.length());dirs.add(moved);e.putString("folderId:"+moved,id);}
   }
  }
  if(folder&&dest!=null){dirs.add(dest);if(old==null)e.putString("folderId:"+dest,UUID.randomUUID().toString());}
  e.putString("emptyFolders",String.join("\n",dirs)).putString("marks",String.join("\n",urls)).apply();render();
 }
}
