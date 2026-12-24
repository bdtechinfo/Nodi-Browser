package io.nodi.browser;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.zip.*;
import java.util.regex.*;
import javax.xml.parsers.*;
import org.w3c.dom.*;
import org.xml.sax.InputSource;

/** Preserve relative media trees and original manifests in a ZIP. No decoding or remux. */
final class StreamArchive {
 final Transfer.Observer observer;
 final Map<String,URL> files=new LinkedHashMap<>();
 final Map<String,byte[]> manifests=new HashMap<>();
 final URL base;
 StreamArchive(String url,Transfer.Observer o)throws IOException{base=new URL(url);observer=o;}
 static boolean dash(String url){return url.split("[?#]",2)[0].toLowerCase(Locale.ROOT).endsWith(".mpd");}
 static void require(boolean ok,String reason)throws IOException{if(!ok)throw new Playlist.Unsupported(reason);}
 String add(URL url)throws IOException{
  require(url.getProtocol().equals("https")||url.getProtocol().equals("http"),"Invalid segment protocol");
  String path;
  String root=base.getPath().substring(0,base.getPath().lastIndexOf('/')+1);
  if(url.getAuthority().equals(base.getAuthority())&&url.getProtocol().equals(base.getProtocol())&&url.getPath().startsWith(root)){
   path=url.getPath().substring(root.length());
  }else{
   String host=url.getHost()==null?"cdn":url.getHost().replaceAll("[^a-zA-Z0-9._-]","_");
   String leaf=url.getPath();
   int slash=leaf.lastIndexOf('/');
   leaf=slash>=0?leaf.substring(slash+1):leaf;
   leaf=leaf.replaceAll("[^a-zA-Z0-9._-]","_");
   if(leaf.isEmpty())leaf="part";
   path="ext/"+host+"/"+files.size()+"-"+leaf;
  }
  require(!path.isEmpty()&&path.length()<512&&!path.contains(":")&&!path.contains("\\")&&!path.startsWith("/")&&!path.contains("..")&&!path.contains("%"),"Unsupported segment path");
  require(!files.containsKey(path)||files.get(path).toString().equals(url.toString()),"Conflicting segment paths");
  require(files.size()<20000,"Too many segments");
  files.put(path,url);return path;
 }
 void manifest(URL url,int depth)throws IOException{
  require(depth<4&&manifests.size()<24,"Too many nested playlists");
  String path=add(url);if(manifests.containsKey(path))return;
  HttpURLConnection c=Playlist.open(url,observer);
  ByteArrayOutputStream bytes=new ByteArrayOutputStream();
  try(InputStream in=c.getInputStream()){
   byte[] b=new byte[8192];for(int n;(n=in.read(b))!=-1;){
    observer.check();require(bytes.size()+n<=1048576,"Manifest too large");bytes.write(b,0,n);
   }
  }finally{c.disconnect();}
  manifests.put(path,bytes.toByteArray());
  String text=bytes.toString("UTF-8").replaceFirst("^\\uFEFF","").trim();
  if(dash(url.toString())){parseDash(text,url);return;}
  require(text.startsWith("#EXTM3U"),"Invalid playlist or login required");
  require(!text.contains("#EXT-X-KEY:")&&!text.contains("#EXT-X-SESSION-KEY:"),"Encrypted HLS unsupported");
  require(text.contains("#EXT-X-ENDLIST")||text.contains("#EXT-X-STREAM-INF:"),"Live HLS unsupported");
  boolean variant=false;
  for(String line:text.split("\n")){
   line=line.trim();if(line.isEmpty())continue;
   boolean playlist=variant;
   if(line.startsWith("#EXT-X-STREAM-INF:")){variant=true;continue;}
   if(line.startsWith("#")){
    playlist=!line.startsWith("#EXT-X-MAP:");
    if(!line.startsWith("#EXT-X-MAP:")&&!line.startsWith("#EXT-X-MEDIA:")&&!line.startsWith("#EXT-X-I-FRAME-STREAM-INF:"))continue;
    Matcher m=Pattern.compile("URI=\"([^\"]+)\"").matcher(line);
    if(!m.find())continue;
    line=m.group(1);
   }
   variant=false;
   URL next=new URL(url,line);
   if(playlist||Playlist.matches(next.toString()))manifest(next,depth+1);else add(next);
  }
  require(!variant,"Missing variant playlist");
 }
 static Element child(Element parent,String tag){
  for(Node n=parent.getFirstChild();n!=null;n=n.getNextSibling())
   if(n instanceof Element&&tag.equals(n.getLocalName()))return (Element)n;
  return null;
 }
 static long attr(Element e,String name,long fallback){
  return e.hasAttribute(name)?Long.parseLong(e.getAttribute(name)):fallback;
 }
 void parseDash(String text,URL url)throws IOException{
  require(!text.contains("<!DOCTYPE")&&!text.contains("<!ENTITY"),"External XML unsupported");
  try{
   DocumentBuilderFactory f=DocumentBuilderFactory.newInstance();f.setNamespaceAware(true);
   DocumentBuilder parser=f.newDocumentBuilder();
   parser.setEntityResolver((publicId,systemId)->{throw new org.xml.sax.SAXException();});
   Document doc=parser.parse(new InputSource(new StringReader(text)));
   Element root=doc.getDocumentElement();
   require("MPD".equals(root.getLocalName())&&!"dynamic".equals(root.getAttribute("type")),"Only static DASH is supported");
   require(doc.getElementsByTagNameNS("*","ContentProtection").getLength()==0,"Protected DASH unsupported");
   require(doc.getElementsByTagNameNS("*","BaseURL").getLength()==0,"DASH BaseURL unsupported");
   NodeList reps=doc.getElementsByTagNameNS("*","Representation");
   require(reps.getLength()>0,"Missing representations");
   for(int i=0;i<reps.getLength();i++){
    Element rep=(Element)reps.item(i),group=(Element)rep.getParentNode();
    Element list=child(rep,"SegmentList");if(list==null)list=child(group,"SegmentList");
    if(list!=null){
     Element init=child(list,"Initialization");
     if(init!=null)add(new URL(url,init.getAttribute("sourceURL")));
     NodeList segments=list.getElementsByTagNameNS("*","SegmentURL");
     require(segments.getLength()>0,"Empty SegmentList");
     for(int j=0;j<segments.getLength();j++)add(new URL(url,((Element)segments.item(j)).getAttribute("media")));
     continue;
    }
    Element t=child(rep,"SegmentTemplate");if(t==null)t=child(group,"SegmentTemplate");
    require(t!=null&&child(t,"SegmentTimeline")!=null,"DASH needs SegmentList or SegmentTimeline");
    long number=attr(t,"startNumber",1),time=0;
    if(t.hasAttribute("initialization"))add(new URL(url,expand(t.getAttribute("initialization"),rep,number,time)));
    NodeList spans=t.getElementsByTagNameNS("*","S");
    require(spans.getLength()>0,"Missing timeline");
    int count=0;
    for(int j=0;j<spans.getLength();j++){
     Element span=(Element)spans.item(j);
     time=attr(span,"t",time);long duration=attr(span,"d",0),repeat=attr(span,"r",0);
     require(duration>0&&repeat>=0&&repeat<20000,"Unbounded timeline");
     for(int k=0;k<=repeat;k++){
      require(++count<=20000,"Too many segments");
      add(new URL(url,expand(t.getAttribute("media"),rep,number++,time)));time+=duration;
     }
    }
   }
  }catch(IOException e){throw e;}catch(Exception e){throw new Playlist.Unsupported("Invalid or unsupported DASH XML");}
 }
 String expand(String s,Element r,long number,long time)throws IOException{
  s=s.replace("$RepresentationID$",r.getAttribute("id")).replace("$Bandwidth$",r.getAttribute("bandwidth")).replace("$Time$",Long.toString(time)).replace("$Number$",Long.toString(number));
  for(int i=1;i<=9;i++)if(s.contains("$Number%0"+i+"d$"))s=s.replace("$Number%0"+i+"d$",String.format(Locale.ROOT,"%0"+i+"d",number));
  require(!s.isEmpty()&&!s.contains("$"),"Unsupported DASH template");return s;
 }
 void save(File file)throws IOException{
  manifest(base,0);
  require(files.size()>manifests.size(),"No stream segments");
  long done=0;
  try(ZipOutputStream out=new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(file)))){
   out.setLevel(0);
   byte[] block=new byte[65536];
   for(Map.Entry<String,URL> e:files.entrySet()){
    observer.check();out.putNextEntry(new ZipEntry(e.getKey()));
    byte[] text=manifests.get(e.getKey());
    if(text!=null)out.write(text);
    else{
     HttpURLConnection c=Playlist.open(e.getValue(),observer);long before=done;
     try(InputStream in=c.getInputStream()){
      require(!String.valueOf(c.getContentType()).startsWith("text/html"),"Login or expired segment");
      for(int n;(n=in.read(block))!=-1;){observer.check();out.write(block,0,n);done+=n;observer.update(done,-1,"");}
      if(done==before||c.getContentLengthLong()>=0&&done-before!=c.getContentLengthLong())throw new IOException("Incomplete segment");
     }finally{c.disconnect();}
    }
    out.closeEntry();
   }
  }
  observer.update(file.length(),file.length(),"");
 }
}
