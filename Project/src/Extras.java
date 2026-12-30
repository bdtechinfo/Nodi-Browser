package io.nodi.browser;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.*;
import android.os.*;
import android.provider.*;
import android.text.Html;
import android.webkit.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.regex.*;
import org.json.JSONArray;
import org.json.JSONObject;
import static io.nodi.browser.Transfers.prefs;

final class Extras {
 static final int FILES=21,QR=22,IMPORT=23,EXPORT=24,DICTATE=25,COPY=26,EXPORT_HTML=27;
 Uri copySource;
 EditText draft;
 Runnable bookmarkChangeCallback;
 final Browser b;
 ValueCallback<Uri[]> pending;
 Extras(Browser owner){b=owner;}

 static final class BookmarkEntry {
  final String url,name,folder;
  BookmarkEntry(String url,String name,String folder){
   this.url=url;this.name=name==null?"":name.trim();this.folder=folder==null?"":folder.trim();
  }
 }

 void launch(Intent i,int request){
  try{b.startActivityForResult(i,request);}
  catch(ActivityNotFoundException e){b.toast("No app can open this action");if(request==FILES)cancelFiles();}
 }
 void cancelFiles(){if(pending!=null){ValueCallback<Uri[]> old=pending;pending=null;old.onReceiveValue(null);}}
 boolean pick(ValueCallback<Uri[]> callback,WebChromeClient.FileChooserParams params){
  cancelFiles();pending=callback;
  Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
  ArrayList<String> valid=new ArrayList<>();
  for(String type:params.getAcceptTypes())if(type!=null&&type.contains("/"))valid.add(type);
  if(!valid.isEmpty())i.putExtra(Intent.EXTRA_MIME_TYPES,valid.toArray(new String[0]));
  i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,params.getMode()==WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE);
  launch(i,FILES);return true;
 }

 /** Safe OutputStream opener across all Android SAF providers (Google Drive, Samsung Files, Local Storage). */
 static OutputStream openSafeWriteStream(ContentResolver cr,Uri uri)throws IOException{
  OutputStream out=null;
  try{out=cr.openOutputStream(uri,"wt");}
  catch(Exception fallback){out=cr.openOutputStream(uri);}
  if(out==null)throw new IOException("Output stream unavailable");
  return out;
 }

 void result(int code,int result,Intent data){
  if(code==DICTATE){
   if(result==Activity.RESULT_OK&&data!=null&&draft!=null){
    ArrayList<String> words=data.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS);
    if(words!=null&&!words.isEmpty())draft.append((draft.length()==0?"":" ")+words.get(0));
   }return;
  }
  if(code==FILES){
   if(pending==null)return;
   List<Uri> chosen=new ArrayList<>();
   if(result==Activity.RESULT_OK&&data!=null){
    if(data.getClipData()!=null){
     for(int i=0;i<data.getClipData().getItemCount();i++)chosen.add(data.getClipData().getItemAt(i).getUri());
    }else chosen.add(data.getData());
   }
   chosen.removeIf(u->u==null||!"content".equals(u.getScheme()));
   ValueCallback<Uri[]> cb=pending;pending=null;cb.onReceiveValue(chosen.isEmpty()?null:chosen.toArray(new Uri[0]));return;
  }
  if(code!=IMPORT&&code!=EXPORT&&code!=EXPORT_HTML&&code!=QR&&code!=COPY)return;
  if(result!=Activity.RESULT_OK||data==null||data.getData()==null)return;
  Uri uri=data.getData();
  if(!"content".equals(uri.getScheme()))return;
  new Thread(()->{
   try{
    if(code==COPY){
     Uri source=copySource;
     if(source==null||source.equals(uri))throw new IOException();
     try(InputStream in=b.getContentResolver().openInputStream(source);
         OutputStream out=openSafeWriteStream(b.getContentResolver(),uri)){
      if(in==null)throw new IOException();
      byte[] bytes=new byte[65536];for(int n;(n=in.read(bytes))!=-1;)out.write(bytes,0,n);
     }
     message("Copy saved");
    }
    if(code==QR)decode(uri);
    if(code==IMPORT)restore(uri);
    if(code==EXPORT)backup(uri,false);
    if(code==EXPORT_HTML)backup(uri,true);
   }catch(Exception e){
    message(code==QR?"No readable QR code found"
     :(code==IMPORT?"Invalid bookmark file (use Nodi JSON or Browser HTML)":"Could not save bookmark backup"));
   }
  }).start();
 }

 void message(String s){b.runOnUiThread(()->{if(!b.isDestroyed())b.toast(s);});}

 void qrMenu(){
  b.choose("QR code",new String[]{"Read QR from image","Show QR for this page"},i->{
   if(i==0)launch(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE),QR);
   else{
    String url=b.url(b.web);if(!b.safe(url)){b.toast("Open a page first");return;}
    try{
     int n=512;
     Bitmap bmp=Bitmap.createBitmap(Qr.pixels(url,n),n,n,Bitmap.Config.ARGB_8888);
     ImageView view=new ImageView(b);view.setImageBitmap(bmp);view.setAdjustViewBounds(true);
     new Prompt.Builder(b).setTitle("Scan to open this page").setView(view).setPositiveButton("Done",null).show();
    }catch(Exception e){b.toast("URL too long for QR");}
   }
  });
 }

 void decode(Uri uri)throws Exception{
  Bitmap image=ImageDecoder.decodeBitmap(ImageDecoder.createSource(b.getContentResolver(),uri),(dec,info,src)->{
   int longest=Math.max(info.getSize().getWidth(),info.getSize().getHeight());
   dec.setTargetSampleSize(Math.max(1,(longest+1599)/1600));dec.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
  });
  int w=image.getWidth(),h=image.getHeight();int[] pixels=new int[w*h];image.getPixels(pixels,0,w,0,0,w,h);image.recycle();
  String value=Qr.read(pixels,w,h);
  b.runOnUiThread(()->{
   if(b.isDestroyed())return;
   Prompt.Builder dialog=new Prompt.Builder(b).setTitle("QR contents").setMessage(value).setNegativeButton("Cancel",null);
   if(value.startsWith("https://"))dialog.setPositiveButton("Open URL",(d,i)->b.go(value));
   dialog.setNeutralButton("Copy",(d,i)->b.getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("QR",value))).show();
  });
 }

 int savedBookmarkCount(){
  int count=0;
  for(String u:prefs.getString("marks","").split("\n"))if(b.safe(u))count++;
  return count;
 }

 void backups(){backups(null);}

 void backups(Runnable onChanged){
  bookmarkChangeCallback=onChanged;
  int count=savedBookmarkCount();
  b.choose("Bookmark backup ("+count+" saved)",
   new String[]{"Export bookmarks (.json)","Export universal HTML (.html)","Import bookmarks (.json or .html)"},i->{
   if(i==0){
    if(count==0){b.toast("No saved bookmarks to export yet");return;}
    launch(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
     .setType("application/json").putExtra(Intent.EXTRA_TITLE,"Nodi-bookmarks.json"),EXPORT);
   }else if(i==1){
    if(count==0){b.toast("No saved bookmarks to export yet");return;}
    launch(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
     .setType("text/html").putExtra(Intent.EXTRA_TITLE,"Nodi-bookmarks.html"),EXPORT_HTML);
   }else{
    Intent open=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
    open.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"application/json","text/html","text/plain","application/octet-stream","*/*"});
    launch(open,IMPORT);
   }
  });
 }

 static String formatBookmarksJson(){
  JSONArray list=new JSONArray();
  for(String u:prefs.getString("marks","").split("\n")){
   if(u!=null&&(u.startsWith("https://")||u.startsWith("http://"))){
    try{
     list.put(new JSONObject().put("url",u).put("name",LibraryInfo.name(u)).put("folder",LibraryInfo.folder(u)));
    }catch(Exception ignored){}
   }
  }
  return list.toString();
 }

 static String formatBookmarksHtml(){
  StringBuilder sb=new StringBuilder();
  sb.append("<!DOCTYPE NETSCAPE-Bookmark-file-1>\n")
    .append("<META HTTP-EQUIV=\"Content-Type\" CONTENT=\"text/html; charset=UTF-8\">\n")
    .append("<TITLE>Nodi Browser Bookmarks</TITLE>\n<H1>Bookmarks</H1>\n<DL><p>\n");
  Map<String,List<String>> byFolder=new TreeMap<>(Comparator.comparing(p->p.replace(BookmarkTree.SEP,"\000")));
  for(String u:prefs.getString("marks","").split("\n")){
   if(u!=null&&(u.startsWith("https://")||u.startsWith("http://"))){
    String f=LibraryInfo.folder(u);
    byFolder.computeIfAbsent(f,k->new ArrayList<>()).add(u);
   }
  }
  String[] previous={};
  for(Map.Entry<String,List<String>> group:byFolder.entrySet()){
   String folder=group.getKey();
   String[] parts=folder.isEmpty()?new String[0]:folder.split(BookmarkTree.SEP,-1);
   int shared=0;
   while(shared<previous.length&&shared<parts.length&&previous[shared].equals(parts[shared]))shared++;
   for(int i=previous.length;i>shared;i--)sb.append("</DL><p>\n");
   for(int i=shared;i<parts.length;i++)
    sb.append("<DT><H3>").append(Html.escapeHtml(parts[i])).append("</H3>\n<DL><p>\n");
   previous=parts;
   for(String u:group.getValue()){
    String name=LibraryInfo.name(u);
    String title=name.isEmpty()?u:name;
    sb.append(folder.isEmpty()?"    ":"        ")
      .append("<DT><A HREF=\"").append(Html.escapeHtml(u)).append("\">")
      .append(Html.escapeHtml(title)).append("</A>\n");
   }
  }
  for(String ignored:previous)sb.append("</DL><p>\n");
  sb.append("</DL><p>\n");
  return sb.toString();
 }

 void backup(Uri uri,boolean asHtml)throws Exception{
  String payload=asHtml?formatBookmarksHtml():formatBookmarksJson();
  int exported=savedBookmarkCount();
  try(OutputStream out=openSafeWriteStream(b.getContentResolver(),uri)){
   out.write(payload.getBytes("UTF-8"));
   out.flush();
  }
  message("Exported "+exported+" bookmarks ("+(asHtml?"HTML":"JSON")+")");
 }

 /** Parses Nodi JSON array, Cloud/wrapper JSON object, Netscape Bookmark HTML (Chrome/Firefox/Edge), or URL lines. */
 static List<BookmarkEntry> parseBookmarkPayload(String raw)throws Exception{
  if(raw==null)throw new IOException("Empty file");
  String text=raw.startsWith("\uFEFF")?raw.substring(1).trim():raw.trim();
  if(text.isEmpty())throw new IOException("Empty file");
  List<BookmarkEntry> out=new ArrayList<>();

  if(text.startsWith("[")||text.startsWith("{")){
   JSONArray arr;
   if(text.startsWith("[")){
    arr=new JSONArray(text);
   }else{
    JSONObject obj=new JSONObject(text);
    arr=obj.optJSONArray("marks");
    if(arr==null)arr=obj.optJSONArray("bookmarks");
    if(arr==null)throw new IOException("Unrecognized JSON bookmark structure");
   }
   for(int i=0;i<arr.length();i++){
    JSONObject entry=arr.optJSONObject(i);
    String u=entry==null?arr.optString(i):entry.optString("url",entry.optString("href",""));
    String name=entry==null?"":entry.optString("name",entry.optString("title",""));
    String folder=entry==null?"":entry.optString("folder",entry.optString("category",""));
    if(validImportUrl(u))out.add(new BookmarkEntry(u.trim(),name,folder));
   }
   return out;
  }

  String lower=text.toLowerCase(Locale.ROOT);
  if(lower.contains("<a ")||lower.contains("netscape-bookmark")){
   Pattern tokenPat=Pattern.compile("(?is)<h3[^>]*>(.*?)</h3>|</dl>|<a\\s+[^>]*?href\\s*=\\s*[\"']([^\"']+)[\"'][^>]*>(.*?)</a>");
   Matcher m=tokenPat.matcher(text);
   boolean nativeExport=text.contains("<TITLE>Nodi Browser Bookmarks</TITLE>");
   Deque<String> folders=new ArrayDeque<>();
   while(m.find()){
    String h3=m.group(1);
    String href=m.group(2);
    String label=m.group(3);
    String full=m.group(0);
    if(h3!=null){
     String cleanFolder=Html.fromHtml(h3,Html.FROM_HTML_MODE_LEGACY).toString().trim();
     if(!folders.isEmpty()||nativeExport||!cleanFolder.equalsIgnoreCase("Bookmarks")&&!cleanFolder.equalsIgnoreCase("Bookmarks bar")&&!cleanFolder.equalsIgnoreCase("Bookmarks Menu"))
      folders.push(cleanFolder);
     else folders.push("");
    }else if(full.regionMatches(true,0,"</dl>",0,5)){
     if(!folders.isEmpty())folders.pop();
    }else if(href!=null){
     String decodedUrl=Html.fromHtml(href,Html.FROM_HTML_MODE_LEGACY).toString().trim();
     String decodedName=label==null?"":Html.fromHtml(label,Html.FROM_HTML_MODE_LEGACY).toString().trim();
     StringBuilder folderPath=new StringBuilder();
     java.util.Iterator<String> it=folders.descendingIterator();
     while(it.hasNext()){
      String f=it.next();
      if(f!=null&&!f.isEmpty()){
       if(folderPath.length()>0)folderPath.append(" / ");
       folderPath.append(f);
      }
     }
     String curFolder=folderPath.toString();
     if(validImportUrl(decodedUrl)){
      out.add(new BookmarkEntry(decodedUrl,decodedName.equals(decodedUrl)?"":decodedName,curFolder));
     }
    }
   }
   if(out.isEmpty())throw new IOException("No valid HTTP/HTTPS bookmarks found in HTML");
   return out;
  }

  // Plain-text URL list fallback (one URL per line)
  for(String line:text.split("\\r?\\n")){
   String u=line.trim();
   if(validImportUrl(u))out.add(new BookmarkEntry(u,"",""));
  }
  if(out.isEmpty())throw new IOException("No valid bookmarks found");
  return out;
 }

 private static boolean validImportUrl(String u){
  if(u==null)return false;
  String s=u.trim();
  if(s.length()<8||s.length()>=8192||s.contains("\n")||s.contains("\r"))return false;
  if(!s.startsWith("https://")&&!s.startsWith("http://"))return false;
  try{
   Uri parsed=Uri.parse(s);
   return parsed.getHost()!=null&&!parsed.getHost().isEmpty();
  }catch(Exception e){return false;}
 }

 void restore(Uri uri)throws Exception{
  ByteArrayOutputStream bytes=new ByteArrayOutputStream();
  try(InputStream in=b.getContentResolver().openInputStream(uri)){
   if(in==null)throw new IOException("Input stream unavailable");
   byte[] buf=new byte[4096];
   for(int n;(n=in.read(buf))!=-1;){
    if(bytes.size()+n>2000000)throw new IOException("Bookmark file too large");
    bytes.write(buf,0,n);
   }
  }
  List<BookmarkEntry> parsed=parseBookmarkPayload(bytes.toString("UTF-8"));
  Set<String> links=new LinkedHashSet<>();
  for(String u:prefs.getString("marks","").split("\n"))if(b.safe(u))links.add(u);
  final int existingCount=links.size();
  int metadataUpdated=0;
  SharedPreferences.Editor changes=prefs.edit();
  for(BookmarkEntry entry:parsed){
   if(links.size()>=5000&&!links.contains(entry.url))continue;
   boolean added=links.add(entry.url);
   if(added){
    if(!entry.name.isEmpty()||!entry.folder.isEmpty())
     LibraryInfo.store(changes,entry.url,entry.name,entry.folder);
   }else if((LibraryInfo.name(entry.url).isEmpty()&&!entry.name.isEmpty())||(LibraryInfo.folder(entry.url).isEmpty()&&!entry.folder.isEmpty())){
    LibraryInfo.store(changes,entry.url,
     LibraryInfo.name(entry.url).isEmpty()?entry.name:LibraryInfo.name(entry.url),
     LibraryInfo.folder(entry.url).isEmpty()?entry.folder:LibraryInfo.folder(entry.url));
    metadataUpdated++;
   }
  }
  final int addedCount=links.size()-existingCount;
  final int updatedMeta=metadataUpdated;
  final int skippedCount=Math.max(0,parsed.size()-addedCount);
  b.runOnUiThread(()->{
   if(b.isDestroyed())return;
   if(addedCount==0&&updatedMeta==0){
    b.toast("All "+parsed.size()+" bookmarks are already saved");
    return;
   }
   String summary=addedCount>0
    ?("Add "+addedCount+" new bookmark"+(addedCount==1?"":"s")+(skippedCount>0?" ("+skippedCount+" already saved)":"")+"? Maximum 5,000 bookmarks.")
    :("Update names or folders for "+updatedMeta+" saved bookmark"+(updatedMeta==1?"":"s")+"?");
   new Prompt.Builder(b).setTitle("Import bookmarks?").setMessage(summary)
    .setPositiveButton("Merge",(d,i)->{
     changes.putString("marks",String.join("\n",links)).apply();
     b.toast(addedCount>0?("Imported "+addedCount+" bookmark"+(addedCount==1?"":"s")):("Updated "+updatedMeta+" bookmark"+(updatedMeta==1?"":"s")));
     if(bookmarkChangeCallback!=null)bookmarkChangeCallback.run();
    }).setNegativeButton("Cancel",null).show();
  });
 }

 void translate(){
  String link=b.url(b.web);
  if(!link.startsWith("https://")){b.toast("Open an HTTPS page first");return;}
  new Prompt.Builder(b).setTitle("Translate into বাংলা").setMessage("Send this page URL to Google Translate? Avoid private links.")
   .setNegativeButton("Cancel",null).setPositiveButton("Translate",(d,i)->
    b.openInNewTab("https://translate.google.com/translate?sl=auto&tl=bn&u="+Uri.encode(link))).show();
 }
 void export(Transfers.Task t){
  copySource=Uri.parse(t.uri);
  launch(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType(t.type).putExtra(Intent.EXTRA_TITLE,t.name),COPY);
 }
 void chooseExport(){
  ArrayList<Transfers.Task> files=new ArrayList<>();
  for(Transfers.Task t:Transfers.tasks)if(!t.uri.isEmpty())files.add(t);
  if(files.isEmpty()){b.toast("No completed files");return;}
  String[] names=new String[files.size()];for(int i=0;i<names.length;i++)names[i]=files.get(i).name;
  b.choose("Select file to copy",names,i->export(files.get(i)));
 }
 void reader(){
  if(!b.safe(b.url(b.web))){b.toast("Open an article first");return;}
  b.web.evaluateJavascript("(document.querySelector('article,main')||document.body).innerText.slice(0,100000)",raw->{
   try{
    String value=new JSONArray("["+raw+"]").getString(0);
    TextView text=b.label(value,18,b.ink);text.setLineSpacing(b.dp(5),1);text.setTextIsSelectable(true);
    LinearLayout body=b.box(false);body.setPadding(b.dp(14),b.dp(10),b.dp(14),b.dp(14));
    LinearLayout head=b.box(true);b.cell(head,b.label("Reader view",19,b.ink));body.addView(head);
    ScrollView scroll=new ScrollView(b);text.setBackground(b.bg(b.panel,18));scroll.addView(text);body.addView(scroll);
    Dialog reader=b.sheet(body);head.addView(b.glyph("close","Close",reader::dismiss));
   }catch(Exception e){b.toast("No article available");}
  });
 }
 void notes(){
  LinearLayout l=b.box(false);l.setPadding(b.dp(12),b.dp(10),b.dp(12),b.dp(12));
  LinearLayout head=b.box(true);b.cell(head,b.label("Local notes",20,b.ink));l.addView(head);
  draft=b.input("Type a note");draft.setSingleLine(false);draft.setMinLines(4);draft.setMaxLines(9);
  draft.setText(prefs.getString("note",""));draft.setSelection(draft.length());
  b.line(l,draft);b.line(l,b.label("Dictation uses your Android speech provider. It may send audio to its service.",12,b.muted));
  LinearLayout actions=b.box(true);b.line(l,actions);
  ScrollView sc=new ScrollView(b);sc.addView(l);Dialog d=b.sheet(sc);
  head.addView(b.glyph("close","Close",d::dismiss));
  b.cell(actions,b.iconBtn("sound",15,b.ink,"Dictate",()->launch(new Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
    .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
    .putExtra(android.speech.RecognizerIntent.EXTRA_PREFER_OFFLINE,true),DICTATE)));
  Button saveNote=b.iconBtn("tick",15,b.base,"Save",()->{prefs.edit().putString("note",draft.getText().toString()).apply();d.dismiss();b.toast("Note saved");});
  saveNote.setBackground(b.control(b.blue,12));saveNote.setTextColor(b.base);
  b.cell(actions,saveNote);
 }
 void screenshot(){
  if(b.frame.getWidth()==0||b.frame.getHeight()==0)return;
  int[] p=new int[2];b.frame.getLocationInWindow(p);
  int w=b.frame.getWidth(),h=b.frame.getHeight();
  Bitmap image=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
  android.view.PixelCopy.request(b.getWindow(),new Rect(p[0],p[1],p[0]+w,p[1]+h),image,result->{
   if(result!=android.view.PixelCopy.SUCCESS){image.recycle();b.toast("Unable to capture page");return;}
   new Thread(()->{
    ContentResolver cr=b.getContentResolver();Uri uri=null;
    try{
     ContentValues values=new ContentValues();values.put("_display_name","Nodi-"+System.currentTimeMillis()+".png");values.put("mime_type","image/png");
     values.put("relative_path","Pictures/Nodi");values.put("is_pending",1);
     uri=cr.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,values);
     if(uri==null)throw new IOException();
     try(OutputStream out=cr.openOutputStream(uri)){if(!image.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException();}
     values.clear();values.put("is_pending",0);if(cr.update(uri,values,null,null)!=1)throw new IOException();
     message("Saved in Pictures/Nodi");
    }catch(Exception e){if(uri!=null)cr.delete(uri,null,null);message("Could not save image");}
    finally{image.recycle();}
   }).start();
  },b.clock);
 }
}
