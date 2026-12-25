package io.nodi.browser;
import java.io.*;
import java.net.*;
import java.util.regex.*;

class Transfer {
 interface Observer {
  void check() throws IOException;
  default String userAgent(){return "";}
  default String referer(){return "";}
  default String cookie(String url){return "";}
  default boolean external(){return false;}
  default void validateTarget(URL url)throws IOException{
   if(!external())return;
   if(!"https".equals(url.getProtocol())||url.getUserInfo()!=null||url.getPort()!=-1&&url.getPort()!=443)
    throw new Playlist.Unsupported("Unsafe external URL");
   for(InetAddress address:InetAddress.getAllByName(url.getHost())){
    if(address.isAnyLocalAddress()||address.isLoopbackAddress()||address.isSiteLocalAddress()
      ||address.isLinkLocalAddress()||address.isMulticastAddress()||(address.getAddress().length==16&&(address.getAddress()[0]&0xfe)==0xfc))
     throw new Playlist.Unsupported("Local addresses are unavailable for external downloads");
   }
  }
  default void headers(String cd,String mime,long size)throws IOException{}
  void update(long done,long size,String validator);
 }
 static void validateAccess(int code)throws IOException{
  if(code==401||code==403)throw new Playlist.Unsupported("Login required, access denied or link expired (HTTP "+code+")");
  if(code==410)throw new Playlist.Unsupported("Link no longer available (HTTP 410). Get a fresh link.");
  if(code==429)throw new Playlist.Unsupported("Too many requests (HTTP 429). Wait before retrying.");
  if(code==451)throw new Playlist.Unsupported("Unavailable for legal reasons (HTTP 451)");
  if(code==404)throw new Playlist.Unsupported("Missing or expired link (HTTP "+code+")");
 }
 static class Restart extends IOException {}
 static long rangeNumber(String field)throws Restart{
  try{return Long.parseLong(field);}catch(NumberFormatException invalid){throw new Restart();}
 }
 static void fetch(String url,File file,String validator,Observer observer)throws IOException{
  if(Playlist.matches(url)){Playlist.fetch(url,file,validator,observer);return;}
  long expected=-1;
  for(;;){
   long offset=file.length();
  if(offset>0 && (validator.isEmpty()||validator.startsWith("W/")))throw new Restart();
  HttpURLConnection c=null;
  String current=url;
  int code=0;
  for(int hop=0;hop<6;hop++){
   observer.validateTarget(new URL(current));
   c=(HttpURLConnection)new URL(current).openConnection();
   c.setInstanceFollowRedirects(false);
   if(!observer.userAgent().isEmpty())c.setRequestProperty("User-Agent",observer.userAgent());
   if(!observer.referer().isEmpty())c.setRequestProperty("Referer",observer.referer());
   String ck=observer.cookie(current);
   if(ck!=null&&!ck.isEmpty())c.setRequestProperty("Cookie",ck);
   c.setRequestProperty("Accept","*/*");
   c.setConnectTimeout(12000);c.setReadTimeout(12000);
   c.setRequestProperty("Accept-Encoding","identity");
   if(offset>0){
    c.setRequestProperty("Range","bytes="+offset+"-");
    c.setRequestProperty("If-Range",validator);
   }
   observer.check();
   code=c.getResponseCode();
   if(code==301||code==302||code==303||code==307||code==308){
    String loc=c.getHeaderField("Location");
    URL base=c.getURL();
    c.disconnect();
    if(loc==null||loc.isEmpty())throw new IOException("HTTP "+code);
    current=new URL(base,loc).toString();
    continue;
   }
   break;
  }
  try{
   if(code==416&&offset>0)throw new Restart();
   Transfer.validateAccess(code);
   String tag=c.getHeaderField("ETag");
   if(tag==null||tag.isEmpty()||tag.startsWith("W/"))tag=c.getHeaderField("Last-Modified");
   if(tag==null)tag="";
   if(offset>0&&(code==200||code==416))throw new Restart();
   if(code!=200&&code!=206)throw new IOException("HTTP "+code);
   long total=c.getContentLengthLong();
   long end=total;
   if(code==206){
    Matcher m=Pattern.compile("bytes (\\d+)-(\\d+)/(\\d+)").matcher(String.valueOf(c.getHeaderField("Content-Range")));
    if(!m.matches()||rangeNumber(m.group(1))!=offset||
        (offset>0&&!tag.isEmpty()&&!validator.equals(tag)))throw new Restart();
    total=rangeNumber(m.group(3));
    end=rangeNumber(m.group(2))+1;
    if(end<=offset||end>total||expected>=0&&expected!=total)throw new Restart();
    if(c.getContentLengthLong()>=0&&c.getContentLengthLong()!=end-offset)throw new Restart();
    if(tag.isEmpty())tag=validator;
   }
   String content=String.valueOf(c.getContentType()).split(";")[0].trim().toLowerCase(java.util.Locale.ROOT);
   if(content.endsWith("mpegurl"))throw new UnsupportedHls();
   if(content.equals("text/html")||content.equals("application/xhtml+xml"))
    throw new Playlist.Unsupported("Web page returned. Check login or link expiry.");
   observer.headers(c.getHeaderField("Content-Disposition"),c.getContentType(),total);
   observer.update(offset,total,tag);
   try(InputStream in=c.getInputStream();FileOutputStream out=new FileOutputStream(file,offset>0)){
    byte[] b=new byte[65536];
    for(int n;(n=in.read(b))!=-1;){
     observer.check();
     if(end>=0&&offset+n>end)throw new IOException("Invalid response length");
     out.write(b,0,n);offset+=n;observer.update(offset,total,tag);
    }
   }
   if(offset==0||end>=0&&offset!=end)throw new IOException("Incomplete");
   if(total<0||offset==total)return;
   if(tag.isEmpty())throw new Playlist.Unsupported("Cannot join ranges without a file validator");
   expected=total;validator=tag;
  }finally{c.disconnect();}
  }
 }
 static class UnsupportedHls extends Playlist.Unsupported {
  UnsupportedHls(){super("HLS playlist detected. Choose a stream format.");}
 }
}
