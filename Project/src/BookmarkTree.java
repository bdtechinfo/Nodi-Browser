package io.nodi.browser;

import android.app.Dialog;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.function.Consumer;

/** Folder labels select a filter. The separate arrow only changes visibility. */
final class BookmarkTree extends BaseAdapter {
 static final String SEP=" / ";
 static final class Node {
  final String name,path;
  final int depth;
  final Map<String,Node> children=new TreeMap<>(String.CASE_INSENSITIVE_ORDER.thenComparing(Comparator.naturalOrder()));
  int count;
  boolean open;
  Node(String name,String path,int depth){this.name=name;this.path=path;this.depth=depth;}
 }
 final Node root=new Node("All folders",null,-1),unfiled=new Node("Unfiled","",0);
 final ArrayList<Node> rows=new ArrayList<>();
 final Browser b;
 final String selected;
 final Consumer<String> pick;
 Node current;
 Dialog dialog;

 BookmarkTree(Browser b,List<String> links,String active,String selected,Consumer<String> pick){
  this.b=b;this.selected=selected;this.pick=pick;
  if(!links.contains(active)&&active.matches("https?://[^/?#]+/?"))active=active.endsWith("/")?active.substring(0,active.length()-1):active+"/";
  for(String link:links){
   root.count++;
   String path=LibraryInfo.folder(link);
   Node node=root;
   if(path.isEmpty()){unfiled.count++;node=unfiled;}
   else for(String part:path.split(SEP,-1)){
    Node parent=node;
    node=parent.children.computeIfAbsent(part,k->new Node(k,parent==root?k:parent.path+SEP+k,parent.depth+1));
    node.count++;
    if(link.equals(active))node.open=true;
   }
   if(link.equals(active))current=node;
  }
  rebuild();
 }
 void rebuild(){
  rows.clear();rows.add(root);
  if(unfiled.count>0)rows.add(unfiled);
  ArrayDeque<Iterator<Node>> stack=new ArrayDeque<>();
  stack.push(root.children.values().iterator());
  while(!stack.isEmpty()){
   Iterator<Node> it=stack.peek();
   if(!it.hasNext()){stack.pop();continue;}
   Node n=it.next();rows.add(n);
   if(n.open&&!n.children.isEmpty())stack.push(n.children.values().iterator());
  }
 }
 public int getCount(){return rows.size();}
 public Node getItem(int i){return rows.get(i);}
 public long getItemId(int i){return i;}
 public View getView(int i,View unused,ViewGroup parent){
  Node n=getItem(i);
  boolean checked=Objects.equals(selected,n.path);
  LinearLayout row=ListUi.row(b,null,b.blue,"folder",n.name+" ("+n.count+")",null);
  row.setPadding(b.dp(10+Math.min(5,Math.max(0,n.depth))*13),0,b.dp(5),0);
  row.setMinimumHeight(b.dp(44));
  TextView label=ListUi.title(row);
  label.setMaxLines(2);label.setEllipsize(android.text.TextUtils.TruncateAt.END);
  if(checked||n==current){
   label.setTextColor(b.blue);
   if(n==current||current==null)row.setBackground(b.control(0xff374741,14));
   if(checked)ListUi.end(b,row,"tick",b.blue);
  }
  row.setTag("folder:"+n.path);row.setFocusable(true);
  row.setOnClickListener(v->{dialog.dismiss();pick.accept(n.path);});
  if(n!=root&&!n.children.isEmpty()){
   ImageButton arrow=b.glyph("next",(n.open?"Collapse ":"Expand ")+n.path,()->{
    ListView list=(ListView)parent;
    int top=row.getTop();
    n.open=!n.open;rebuild();notifyDataSetChanged();list.setSelectionFromTop(i,top);
   });
   arrow.setRotation(n.open?90:0);
   arrow.setPadding(b.dp(13),b.dp(13),b.dp(13),b.dp(13));
   row.addView(arrow,b.dp(42),b.dp(42));
  }
  return row;
 }
 void show(){
  LinearLayout body=b.box(false),head=b.box(true);
  body.setPadding(b.dp(12),b.dp(8),b.dp(12),b.dp(12));
  b.cell(head,b.label("Bookmark folders",19,b.ink));body.addView(head);
  ListView list=new ListView(b);list.setItemsCanFocus(true);list.setAdapter(this);
  list.setDivider(null);list.setBackground(b.bg(b.panel,18));body.addView(list,-1,-2);
  dialog=b.sheet(body);dialog.getWindow().setBackgroundDrawable(b.bg(b.base,22));
  head.addView(b.glyph("close","Close",dialog::dismiss));
  if(current!=null)list.post(()->list.setSelectionFromTop(rows.indexOf(current),list.getHeight()/3));
 }
}
