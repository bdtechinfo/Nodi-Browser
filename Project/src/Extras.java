package io.nodi.browser;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.*;
import android.os.*;
import android.provider.*;
import android.webkit.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import org.json.JSONArray;
import org.json.JSONObject;
import static io.nodi.browser.Transfers.prefs;

final class Extras {
 static final int FILES=21,QR=22,IMPORT=23,EXPORT=24,DICTATE=25,COPY=26;
 Uri copySource;
 EditText draft;
 final Browser b;
 ValueCallback<Uri[]> pending;
 Extras(Browser owner){b=owner;}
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
  if(code!=IMPORT&&code!=EXPORT&&code!=QR&&code!=COPY)return;
  if(result!=Activity.RESULT_OK||data==null||data.getData()==null)return;
  Uri uri=data.getData();
  if(!"content".equals(uri.getScheme()))return;
  new Thread(()->{
   try{
    if(code==COPY){
     Uri source=copySource;
     if(source==null||source.equals(uri))throw new IOException();
     try(InputStream in=b.getContentResolver().openInputStream(source);
         OutputStream out=b.getContentResolver().openOutputStream(uri,"wt")){
      byte[] bytes=new byte[65536];for(int n;(n=in.read(bytes))!=-1;)out.write(bytes,0,n);
     }
     message("Copy saved");
    }
    if(code==QR)decode(uri);
    if(code==IMPORT)restore(uri);
    if(code==EXPORT)backup(uri);
   }catch(Exception e){message(code==QR?"No readable QR code found":"Could not read or write backup");}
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
 void backups(){
  b.choose("Bookmarks • phone or cloud provider",new String[]{"Export URLs to JSON","Import and merge JSON"},i->{
   if(i==0)launch(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json").putExtra(Intent.EXTRA_TITLE,"Nodi-bookmarks.json"),EXPORT);
   else launch(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),IMPORT);
  });
 }
 void backup(Uri uri)throws Exception{
  JSONArray list=new JSONArray();
  for(String u:prefs.getString("marks","").split("\n"))if(b.safe(u)){
   list.put(new JSONObject().put("url",u).put("name",LibraryInfo.name(u)).put("folder",LibraryInfo.folder(u)));
  }
  try(OutputStream out=b.getContentResolver().openOutputStream(uri,"wt")){out.write(list.toString().getBytes("UTF-8"));}
  message("Exported "+list.length()+" bookmarks");
 }
 void restore(Uri uri)throws Exception{
  ByteArrayOutputStream bytes=new ByteArrayOutputStream();
  try(InputStream in=b.getContentResolver().openInputStream(uri)){
   byte[] buf=new byte[4096];for(int n;(n=in.read(buf))!=-1;){if(bytes.size()+n>2000000)throw new IOException();bytes.write(buf,0,n);}
  }
  JSONArray list=new JSONArray(bytes.toString("UTF-8"));
  Set<String> links=new LinkedHashSet<>();
  for(String u:prefs.getString("marks","").split("\n"))if(b.safe(u))links.add(u);
  int old=links.size();SharedPreferences.Editor changes=prefs.edit();
  for(int i=0;i<list.length()&&links.size()<300;i++){
   JSONObject entry=list.optJSONObject(i);
   String u=entry==null?list.optString(i):entry.optString("url");
   if(u.length()<8192&&b.safe(u)&&!u.contains("\n")&&!u.contains("\r")&&Uri.parse(u).getHost()!=null&&links.add(u)&&entry!=null)
    LibraryInfo.store(changes,u,entry.optString("name"),entry.optString("folder"));
  }
  b.runOnUiThread(()->{
   if(!b.isDestroyed())new Prompt.Builder(b).setTitle("Import bookmarks?").setMessage("Add "+(links.size()-old)+" bookmarks? Maximum 300.")
    .setPositiveButton("Merge",(d,i)->changes.putString("marks",String.join("\n",links)).apply()).setNegativeButton("Cancel",null).show();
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
  b.cell(actions,b.btn("Dictate",()->launch(new Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
    .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
    .putExtra(android.speech.RecognizerIntent.EXTRA_PREFER_OFFLINE,true),DICTATE)));
  b.cell(actions,b.btn("Save",()->{prefs.edit().putString("note",draft.getText().toString()).apply();d.dismiss();b.toast("Note saved");}));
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
