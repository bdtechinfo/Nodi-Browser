package io.nodi.browser;
import java.net.*;
import java.util.*;
import java.util.regex.*;
class Filespec {
 static String decode(String s){
  try{return URLDecoder.decode(s.replace("+","%2B"),"UTF-8");}catch(Exception e){return s;}
 }
 static String clean(String s){
  s=s.replaceAll("[\\p{Cntrl}\\u202a-\\u202e\\u2066-\\u2069%|?:*/<>\\\\\"]","").trim().replaceAll("\\s+"," ").replaceAll("^[.]+|[. ]+$","");
  s=s.replaceFirst("^[. ]+","");
  // Budget in UTF-8 bytes, keeping the suffix and never splitting a code point.
  if(s.length()>95||s.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>240){
   int split=s.offsetByCodePoints(s.length(),-16);
   String tail=s.substring(split);
   int budget=240-tail.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
   int pos=0;
   while(pos<split){
    int cp=s.codePointAt(pos),next=pos+Character.charCount(cp);
    budget-=cp<128?1:cp<2048?2:cp<65536?3:4;
    if(budget<0||next+tail.length()>95)break;
    pos=next;
   }
   s=(s.substring(0,pos)+tail).replace("  "," ");
  }
  return s.isEmpty()?"download":s;
 }
 static String submitted(String value,String suggested,boolean archive,boolean hls){
  String cleaned=clean(value);
  if(archive||hls)return replace(cleaned,archive?"zip":"ts");
  String suffix=extension(suggested);
  if(!suffix.isEmpty()&&types.containsKey(suffix)&&extension(cleaned).isEmpty())return replace(cleaned,suffix);
  return cleaned;
 }
 static String name(String url,String cd,String mime,String title){
  String s="";
  if(cd!=null){
   Matcher m=Pattern.compile("(?i)(?:^|;)\\s*filename\\*\\s*=\\s*UTF-8'[^']*'([^;]+)").matcher(cd);
   if(m.find())s=decode(m.group(1));
   else {
    m=Pattern.compile("(?i)(?:^|;)\\s*filename\\s*=\\s*(?:\"([^\"]+)\"|([^;]+))").matcher(cd);
    if(m.find())s=m.group(1)==null?m.group(2):m.group(1);
   }
  }
  String path="";
  try{path=new URL(url).getPath();path=decode(path.substring(path.lastIndexOf('/')+1));}catch(Exception ignored){}
  String original=clean(s.isEmpty()?path:s);
  String base=s.isEmpty()&&title!=null&&!title.isEmpty()?clean(title):original;
  String e=extension(original);
  if(!types.containsKey(e))e=byMime(mime);
  if(e.isEmpty()&&mime!=null&&mime.startsWith("video/"))e="bin";
  return e.isEmpty()?base:replace(base,e);
 }
 static final Map<String,String> types=new LinkedHashMap<>();
 static {
  String[] pairs={"mp4 video/mp4","m4v video/x-m4v","mkv video/x-matroska","webm video/webm","mov video/quicktime","avi video/x-msvideo","3gp video/3gpp","flv video/x-flv","mpeg video/mpeg","mpg video/mpeg","ts video/mp2t","mts video/mp2t","m2ts video/mp2t","wmv video/x-ms-wmv","asf video/x-ms-asf","ogv video/ogg","pdf application/pdf","mp3 audio/mpeg","jpg image/jpeg","png image/png","zip application/zip","bin application/octet-stream"};
  for(String p:pairs){String[] a=p.split(" ");types.put(a[0],a[1]);}
 }
 static String mediaType(String mime){
  if(mime==null)return "";
  int end=mime.indexOf(';');
  return (end<0?mime:mime.substring(0,end)).trim().toLowerCase(Locale.ROOT);
 }
 static String byMime(String mime){
  mime=mediaType(mime);
  if(!mime.isEmpty())for(Map.Entry<String,String> e:types.entrySet())
   if(!e.getKey().equals("bin")&&e.getValue().equals(mime))return e.getKey();
  return "";
 }
 static String extension(String n){
  int pos=n.lastIndexOf('.');
  return pos<0?"":n.substring(pos+1).toLowerCase(Locale.ROOT);
 }
 static String replace(String name,String ext){
  String e=extension(name);
  if(e.equals(ext))return name;
  if(types.containsKey(e)||e.equals("mpd")||e.equals("m3u8"))name=name.substring(0,name.lastIndexOf('.'));
  return clean(clean(name)+"."+ext);
 }
 static String detect(byte[] head,int n,String hint){
  String s=new String(head,0,n,java.nio.charset.StandardCharsets.ISO_8859_1);
  if(s.startsWith("ftyp",4)){
   if(s.startsWith("qt  ",8))return "mov";
   if(s.startsWith("3g",8))return "3gp";
   if(s.startsWith("M4V",8)||hint.equals("m4v"))return "m4v";
   if(s.startsWith("avif",8)||s.startsWith("heic",8)||s.startsWith("M4A",8))return "";
   if(s.matches("(?s)^....ftyp(isom|iso[2-9]|mp4[12]|avc1|dash|MSNV).*"))return "mp4";
  }
  if(s.startsWith("\032E\337\243"))return s.contains("webm")?"webm":s.contains("matroska")?"mkv":"";
  if(s.startsWith("RIFF")&&s.startsWith("AVI ",8))return "avi";
  if(s.startsWith("FLV"))return "flv";
  if(s.startsWith("OggS")&&(s.contains("theora")||hint.equals("ogv")))return "ogv";
  if(s.startsWith("\060\046\262\165\216\146\317\021"))return hint.equals("wmv")?"wmv":"asf";
  if(s.startsWith("\000\000\001\272")||s.startsWith("\000\000\001\263"))return hint.equals("mpg")?"mpg":"mpeg";
  if(n>388&&head[4]==71&&head[196]==71&&head[388]==71)return hint.equals("mts")?"mts":"m2ts";
  if(n>376&&head[0]==71&&head[188]==71&&head[376]==71)return "ts";
  if(s.startsWith("%PDF-"))return "pdf";
  return "";
 }
 static String verified(java.io.File file,String proposed,String mime)throws java.io.IOException{
  byte[] b=new byte[8192];int n=0;
  try(java.io.InputStream in=new java.io.FileInputStream(file)){
   while(n<b.length){int r=in.read(b,n,b.length-n);if(r<0)break;n+=r;}
  }
  String start=new String(b,0,n,java.nio.charset.StandardCharsets.UTF_8).replaceFirst("^\\uFEFF","").trim().toLowerCase(Locale.ROOT);
  if(start.startsWith("#extm3u"))throw new Transfer.UnsupportedHls();
  if(start.startsWith("<mpd")||start.startsWith("<?xml")&&start.contains("<mpd"))
   throw new Playlist.Unsupported("Manifest detected. Use a direct .mpd or .m3u8 link.");
  if(start.startsWith("<html")||start.startsWith("<!doctype html"))throw new Playlist.Unsupported("Web page received. Check login or link expiry.");
  String hint=extension(proposed),detected=detect(b,n,hint);
  if((types.getOrDefault(hint,"").startsWith("video/")||mime!=null&&mime.startsWith("video/"))&&
     (start.startsWith("{")||start.startsWith("[")||start.startsWith("<error")||start.startsWith("<?xml")))
   throw new Playlist.Unsupported("Web page or error returned instead of video. Check login or link expiry.");
  if(!detected.isEmpty())return replace(proposed,detected);
  if(hint.equals("mp4")||hint.equals("bin")||hint.isEmpty()&&mime.startsWith("video/"))return replace(proposed,"bin");
  return proposed;
 }
}
