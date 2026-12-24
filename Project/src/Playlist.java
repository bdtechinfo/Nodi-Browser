package io.nodi.browser;
import java.net.*;
import java.io.*;
import java.util.*;
import java.util.regex.*;
import java.security.MessageDigest;

/** Unencrypted, finite HLS playlists with self-contained MPEG-TS segments. */
final class Playlist {
 static class Unsupported extends IOException {
  Unsupported(String reason){super(reason);}
 }
 static boolean matches(String url){
  return url.split("[?#]",2)[0].toLowerCase(Locale.ROOT).endsWith(".m3u8");
 }
 static final class Part {
  final URL url;
  final long offset,length;
  Part(URL url,long offset,long length){this.url=url;this.offset=offset;this.length=length;}
  public String toString(){return url.toString()+(length==0?"":"\t"+offset+":"+length);}
 }
 static HttpURLConnection open(URL url,Transfer.Observer o)throws IOException{return open(new Part(url,0,0),o);}
 static HttpURLConnection open(Part part,Transfer.Observer o)throws IOException{
  URL url=part.url;
  o.check();
  if(!url.getProtocol().equals("https")&&!url.getProtocol().equals("http"))throw new Unsupported("Invalid stream address");
  HttpURLConnection c=(HttpURLConnection)url.openConnection();
  if(!o.userAgent().isEmpty())c.setRequestProperty("User-Agent",o.userAgent());
  if(!o.referer().isEmpty())c.setRequestProperty("Referer",o.referer());
  String ck=o.cookie(url.toString());
  if(ck!=null&&!ck.isEmpty())c.setRequestProperty("Cookie",ck);
  c.setRequestProperty("Accept","*/*");
  c.setConnectTimeout(12000);c.setReadTimeout(15000);
  c.setRequestProperty("Accept-Encoding","identity");
  long end=part.offset+part.length-1;
  if(part.length>0)c.setRequestProperty("Range","bytes="+part.offset+"-"+end);
  try{
   int status=c.getResponseCode();Transfer.validateAccess(status);
   if(part.length>0){
    String range=String.valueOf(c.getHeaderField("Content-Range"));
    String prefix="bytes "+part.offset+"-"+end+"/";
    if(status!=206||!range.startsWith(prefix)||number(range.substring(prefix.length()))<=end)
     throw new Unsupported("Server did not return the requested video range");
   }else if(status!=200)throw new IOException("HTTP "+status);
   return c;
  }catch(IOException e){c.disconnect();throw e;}
 }
 static long number(String s)throws Unsupported{
  try{long n=Long.parseLong(s);if(n>=0)return n;}catch(NumberFormatException ignored){}
  throw new Unsupported("Invalid HLS byte range");
 }
 static List<Part> read(URL url,Transfer.Observer o,int level)throws IOException{
  if(level>2)throw new Unsupported("Invalid playlist");
  HttpURLConnection c=open(url,o);
  ByteArrayOutputStream buf=new ByteArrayOutputStream();
  try(InputStream in=c.getInputStream()){
   byte[] block=new byte[8192];
   for(int n;(n=in.read(block))!=-1;){
    o.check();
    if(buf.size()+n>2097152)throw new Unsupported("Playlist too large");
    buf.write(block,0,n);
   }
   url=c.getURL();
  }finally{c.disconnect();}
  String text=buf.toString("UTF-8").replaceFirst("^\\uFEFF","").trim();
  if(text.toLowerCase(Locale.ROOT).matches("(?s)^(?:<html|<!doctype html|\\{).*"))throw new Unsupported("Web page returned instead of playlist. Check login or link expiry.");
  if(!text.startsWith("#EXTM3U"))throw new Unsupported("Invalid playlist");
  if(text.contains("#EXT-X-KEY:")||text.contains("#EXT-X-SESSION-KEY:"))
   throw new Unsupported("Encrypted playlist not supported");
  if(Pattern.compile("(?m)^#EXT-X-MEDIA:.*\\bTYPE=AUDIO\\b.*\\bURI=|^#EXT-X-MEDIA:.*\\bURI=.*\\bTYPE=AUDIO\\b").matcher(text).find())
   throw new Unsupported("Separate audio and video tracks not supported");
  List<Part> parts=new ArrayList<>();
  long offset=0,length=0;
  URL best=null;long rate=-1,selected=-1;
  for(String line:text.split("\n")){
   line=line.trim();
   if(line.startsWith("#EXT-X-MAP:")){
    Matcher um=Pattern.compile("URI=\"([^\"]+)\"").matcher(line);
    if(um.find()){
     URL mapUrl=new URL(url,um.group(1));
     long mapOff=0,mapLen=0;
     Matcher bm=Pattern.compile("BYTERANGE=\"([0-9]+)(?:@([0-9]+))?\"").matcher(line);
     if(bm.find()){
      mapLen=number(bm.group(1));
      mapOff=bm.group(2)!=null?number(bm.group(2)):0;
     }
     parts.add(new Part(mapUrl,mapOff,mapLen));
    }
   }else if(line.startsWith("#EXT-X-BYTERANGE:")){
    if(length!=0)throw new Unsupported("Duplicate byte range");
    String[] fields=line.substring(17).trim().split("@",-1);
    length=number(fields[0]);
    if(length==0||fields.length>2)throw new Unsupported("Invalid byte range");
    offset=fields.length==2?number(fields[1]):-1;
   }else if(line.startsWith("#EXT-X-STREAM-INF:")){
    Matcher m=Pattern.compile("[:,]BANDWIDTH=([0-9]{1,12})").matcher(line);
    rate=m.find()?Long.parseLong(m.group(1)):0;
   }else if(!line.startsWith("#")&&!line.isEmpty()){
    URL child=new URL(url,line);
    if(rate>=0){
     if(rate>selected){best=child;selected=rate;}
     rate=-1;
    }else{
     if(offset<0){
      Part previous=parts.isEmpty()?null:parts.get(parts.size()-1);
      if(previous==null||previous.length==0||!previous.url.toString().equals(child.toString()))
       throw new Unsupported("Missing byte range offset");
      offset=previous.offset+previous.length;
     }
     if(length>Long.MAX_VALUE-offset)throw new Unsupported("Invalid byte range");
     parts.add(new Part(child,offset,length));offset=length=0;
    }
   }
  }
  if(length!=0||rate>=0)throw new Unsupported("Incomplete playlist");
  if(best!=null)return read(best,o,level+1);
  if(!text.contains("#EXT-X-ENDLIST")||parts.isEmpty())throw new Unsupported("Live stream not supported");
  return parts;
 }
 static boolean isFmp4(List<Part> parts){
  for(Part p:parts){
   String path=p.url.getPath().toLowerCase(Locale.ROOT);
   if(path.endsWith(".mp4")||path.endsWith(".m4s")||path.endsWith(".m4v")||path.endsWith(".cmfv"))return true;
  }
  return false;
 }
 static void fetch(String url,File file,String tag,Transfer.Observer o)throws IOException{
  List<Part> parts=read(new URL(url),o,0);
  boolean fmp4=isFmp4(parts);
  if(fmp4)o.headers(null,"video/mp4",-1);
  String prefix;
  try{
   MessageDigest hash=MessageDigest.getInstance("SHA-256");
   for(Part part:parts)hash.update((part.toString()+"\n").getBytes("UTF-8"));
   prefix=Base64.getEncoder().encodeToString(hash.digest())+":";
  }catch(java.security.NoSuchAlgorithmException e){throw new IOException(e);}
  try(RandomAccessFile out=new RandomAccessFile(file,"rw")){
   int start=0;
   if(out.length()>0){
    if(!tag.startsWith(prefix))throw new Transfer.Restart();
    String[] checkpoint=tag.substring(prefix.length()).split(":");
    if(checkpoint.length!=2)throw new Transfer.Restart();
    long length;
    try{start=Integer.parseInt(checkpoint[0]);length=Long.parseLong(checkpoint[1]);}
    catch(NumberFormatException bad){throw new Transfer.Restart();}
    if(start<0||start>parts.size()||length<0||(!fmp4&&length%188!=0)||(start==0)!=(length==0)||out.length()<length)throw new Transfer.Restart();
    out.setLength(length);out.seek(length);
   }
   byte[] data=new byte[65536];
   for(int i=start;i<parts.size();i++){
    long before=out.length();
    String mark=prefix+i+":"+before;
    o.update(before,-1,mark);
    HttpURLConnection c=open(parts.get(i),o);
    try(InputStream in=c.getInputStream()){
     for(int n;(n=in.read(data))!=-1;){
      o.check();
      long received=out.length()-before;
      if(received==0&&(data[0]=='<'||data[0]=='{'))throw new Unsupported("Login or expired segment");
      if(parts.get(i).length>0&&n>parts.get(i).length-received)throw new IOException("Excess segment bytes");
      if(!fmp4){
       for(int p=(int)((188-received%188)%188);p<n;p+=188)
        if(data[p]!=0x47)throw new Unsupported(received+p==0?"Expected MPEG-TS video":"Damaged MPEG-TS segment");
      }
      out.write(data,0,n);o.update(out.length(),-1,mark);
     }
     long size=out.length()-before;
     if(size==0||parts.get(i).length>0&&size!=parts.get(i).length||(!fmp4&&size%188!=0)||(c.getContentLengthLong()>=0&&size!=c.getContentLengthLong()))
      throw new IOException("Incomplete segment");
    }catch(IOException e){out.setLength(before);throw e;}
    finally{c.disconnect();}
    o.update(out.length(),-1,prefix+(i+1)+":"+out.length());
   }
   o.update(out.length(),out.length(),prefix+parts.size()+":"+out.length());
  }
 }
}
