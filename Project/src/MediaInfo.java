package io.nodi.browser;
import java.io.*;
import java.net.*;
import java.nio.ByteBuffer;
import java.util.*;
import java.util.regex.*;

final class MediaInfo {
 volatile boolean hlsSource;
 String resolution="";
 static String hint(String file){
  if(file==null)return "";
  Matcher pair=Pattern.compile("(?i)(?<![0-9])([0-9]{2,5})[x×]([0-9]{2,5})(?![0-9])").matcher(file);
  if(pair.find())return pair.group(1)+"×"+pair.group(2);
  Matcher height=Pattern.compile("(?i)(?<![0-9])([0-9]{2,4})p(?![a-z0-9])").matcher(file);
  return height.find()?height.group(1)+"p":"";
 }
 long bytes=-1;double seconds;boolean approximate,live;
 String duration(){
  if(live)return "Live";
  if(!(seconds>0&&seconds<31536000))return "Unknown duration";
  long n=Math.round(seconds);
  return n>=3600?String.format(Locale.ROOT,"%d:%02d:%02d",n/3600,n/60%60,n%60):String.format(Locale.ROOT,"%02d:%02d",n/60,n%60);
 }
 static long positive(String text){
  try{return Math.max(0,Long.parseLong(text));}catch(Exception ex){return 0;}
 }
 static long length(HttpURLConnection c)throws IOException{
  String range=c.getHeaderField("Content-Range");
  if(c.getResponseCode()==206)return range==null?-1:positive(range.substring(range.lastIndexOf('/')+1));
  return c.getContentLengthLong();
 }
 static HttpURLConnection connect(URL u,String range)throws IOException{
  if(Thread.currentThread().isInterrupted()||!MediaLinks.secure(u.toString()))throw new IOException();
  for(InetAddress ip:InetAddress.getAllByName(u.getHost()))
   if(ip.isLoopbackAddress()||ip.isAnyLocalAddress()||ip.isSiteLocalAddress()||ip.isLinkLocalAddress()||ip.isMulticastAddress())throw new IOException();
  HttpURLConnection c=(HttpURLConnection)u.openConnection();
  c.setConnectTimeout(3500);c.setReadTimeout(4000);c.setInstanceFollowRedirects(false);
  c.setRequestProperty("Accept-Encoding","identity");
  if(range!=null)c.setRequestProperty("Range","bytes="+range);
  try{
   int status=c.getResponseCode();
   if((status!=200&&status!=206)||String.valueOf(c.getContentType()).startsWith("text/html"))throw new IOException();
   return c;
  }catch(IOException ex){c.disconnect();throw ex;}
 }
 static byte[] read(HttpURLConnection c,int limit)throws IOException{
  try(InputStream in=c.getInputStream()){
   ByteArrayOutputStream data=new ByteArrayOutputStream();byte[] block=new byte[8192];
   while(data.size()<limit){
    if(Thread.currentThread().isInterrupted())throw new IOException();
    int n=in.read(block,0,Math.min(block.length,limit-data.size()));if(n<0)break;
    data.write(block,0,n);
   }
   return data.toByteArray();
  }
 }
 void mp4(byte[] data){
  ByteBuffer b=ByteBuffer.wrap(data);
  for(int i=4;i+24<=data.length;i++){
   if(b.getInt(i)==0x746b6864){
    int len=b.getInt(i-4);
    if(len>=92&&len<=data.length-i+4){
     int w=b.getInt(i+len-12)>>>16,h=b.getInt(i+len-8)>>>16;
     if(w>0&&h>0)resolution=w+"×"+h;
    }
   }
   if(b.getInt(i)!=0x6d766864)continue;
   boolean wide=data[i+4]==1;int scalePos=i+(wide?24:16);
   if(scalePos+(wide?12:8)>data.length)continue;
   long scale=b.getInt(scalePos)&0xffffffffL;
   long ticks=wide?b.getLong(scalePos+4):b.getInt(scalePos+4)&0xffffffffL;
   if(scale>0&&ticks>0&&ticks!=0xffffffffL){seconds=(double)ticks/scale;}
  }
 }
 void estimate(long bits){if(seconds>0&&bits>0){bytes=Math.round(seconds*bits/8);approximate=true;}}
 void dash(String text){
  if(!text.contains("<MPD")||text.contains("ContentProtection"))return;
  Matcher video=Pattern.compile("<Representation\\b[^>]*>").matcher(text);
  Set<String> dimensions=new HashSet<>();
  while(video.find()){
   Matcher w=Pattern.compile("\\bwidth=[\"']([0-9]+)").matcher(video.group());
   Matcher h=Pattern.compile("\\bheight=[\"']([0-9]+)").matcher(video.group());
   if(w.find()&&h.find())dimensions.add(w.group(1)+"×"+h.group(1));
  }
  if(dimensions.size()==1)resolution=dimensions.iterator().next();
  else if(dimensions.size()>1)resolution="Multiple";
  Matcher time=Pattern.compile("mediaPresentationDuration=[\"'](PT[0-9.HMS]+)").matcher(text);
  if(time.find())seconds=java.time.Duration.parse(time.group(1)).toMillis()/1000.0;
  Matcher rate=Pattern.compile("<Representation\\b[^>]*?\\bbandwidth=[\"']([0-9]+)").matcher(text);
  if(rate.find()){long bits=positive(rate.group(1));if(!rate.find())estimate(bits);}
 }
 void hls(URL u,String text,long rate,int depth)throws Exception{
  if(!text.startsWith("#EXTM3U")||text.contains("#EXT-X-KEY:")||text.contains("#EXT-X-SESSION-KEY:"))return;
  String best=null,sample=null,variant="";long peak=-1,current=-1,ranges=0,part=0;
  int count=0,ranged=0;double span=0,sampleTime=0;
  for(String raw:text.split("\n")){
   String line=raw.trim();
   if(line.startsWith("#EXT-X-STREAM-INF:")){
    variant=hint(line);
    Matcher m=Pattern.compile("[:,]BANDWIDTH=(\\d+)").matcher(line);current=m.find()?positive(m.group(1)):0;
   }else if(line.startsWith("#EXTINF:"))span=Double.parseDouble(line.substring(8).split(",",2)[0]);
   else if(line.startsWith("#EXT-X-BYTERANGE:"))part=positive(line.substring(17).split("@",2)[0]);
   else if(!line.isEmpty()&&!line.startsWith("#")){
    if(current>=0){if(current>peak){peak=current;best=line;resolution=variant.isEmpty()?hint(line):variant;}current=-1;}
    else if(span>0){
     seconds+=span;count++;
     if(part>0){ranges+=part;ranged++;}
     if(sample==null||count==3){sample=line;sampleTime=span;}
     span=0;part=0;
    }
   }
  }
  if(best!=null){if(depth==0)inspect(new URL(u,best),peak,1);return;}
  if(!text.contains("#EXT-X-ENDLIST")){live=true;return;}
  if(count==0)return;
  if(ranged==count){bytes=ranges;approximate=text.contains("#EXT-X-MAP:");return;}
  if(rate>0){estimate(rate);return;}
  URL target=new URL(u,sample);
  if(!target.getHost().equalsIgnoreCase(u.getHost()))return;
  HttpURLConnection c=connect(target,"0-0");
  try{long n=length(c);if(n>0){bytes=Math.round(n*seconds/sampleTime);approximate=true;}}
  finally{c.disconnect();}
 }
 void inspect(URL u,long rate,int depth)throws Exception{
  String path=u.getPath().toLowerCase(Locale.ROOT);
  boolean manifest=depth>0||path.endsWith(".m3u8")||path.endsWith(".mpd");
  HttpURLConnection c=connect(u,manifest?null:"0-32767");
  byte[] data;boolean partial;
  try{
   partial=c.getResponseCode()==206;
   if(depth==0&&String.valueOf(c.getContentType()).split(";")[0].trim().toLowerCase(Locale.ROOT).endsWith("mpegurl")){
    hlsSource=true;manifest=true;
   }
   if(!manifest)bytes=length(c);
   data=read(c,manifest?524289:32768);
  }finally{c.disconnect();}
  if(!manifest&&data.length>=7&&new String(data,0,Math.min(32,data.length),"UTF-8").replaceFirst("^\\uFEFF","").trim().startsWith("#EXTM3U")){
   hlsSource=true;manifest=true;bytes=-1;
  }
  if(manifest){
   if(data.length>524288)return;
   if(depth==0&&!path.endsWith(".m3u8")&&!path.endsWith(".mpd")&&partial&&
     (bytes<=0||bytes>data.length)){
    HttpURLConnection full=connect(u,null);
    try{data=read(full,524289);}finally{full.disconnect();}
    if(data.length>524288)return;
   }
   String text=new String(data,"UTF-8").replaceFirst("^\\uFEFF","").trim();
   if(path.endsWith(".mpd"))dash(text);else hls(u,text,rate,depth);
  }else{
   mp4(data);
   if((seconds==0||resolution.isEmpty())&&bytes>32768&&data.length>=8&&ByteBuffer.wrap(data).getInt(4)==0x66747970){
    HttpURLConnection tail=connect(u,Math.max(0,bytes-131072)+"-");
    try{if(tail.getResponseCode()==206)mp4(read(tail,131072));}finally{tail.disconnect();}
   }
  }
 }
}
