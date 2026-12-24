package io.nodi.browser;

import com.sun.net.httpserver.HttpServer;
import java.io.*;
import java.net.InetSocketAddress;
import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipFile;

public class VideoTest extends Check {
 public static void main(String[] args)throws Exception{
  Path dir=Paths.get(args[0]);
  byte[] video=Files.readAllBytes(dir.resolve("clip.mp4"));
  HttpServer server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  server.createContext("/",e->{
   try{
    String key=e.getRequestURI().getPath().substring(1);
    if(!key.matches("[a-zA-Z0-9_.-]+")||key.contains("..")){e.sendResponseHeaders(404,-1);return;}
    if(key.equals("joined.ts")){
     byte[] all=Files.readAllBytes(dir.resolve(key));
     String[] range=e.getRequestHeaders().getFirst("Range").substring(6).split("-");
     int from=Integer.parseInt(range[0]),to=Integer.parseInt(range[1]);
     e.getResponseHeaders().set("Content-Range","bytes "+from+"-"+to+"/"+all.length);
     e.sendResponseHeaders(206,to-from+1);e.getResponseBody().write(all,from,to-from+1);return;
    }
    if(key.equals("overflow")){
     e.getResponseHeaders().set("Content-Range","bytes 0-99999999999999999999999/100");
     e.sendResponseHeaders(206,1);e.getResponseBody().write(1);return;
    }
    if(key.equals("gone")){e.sendResponseHeaders(410,-1);return;}
    if(key.equals("range")||key.equals("changed")){
     String range=e.getRequestHeaders().getFirst("Range");
     int start=range==null?0:Integer.parseInt(range.substring(6,range.length()-1));
     int end=Math.min(start+16384,video.length);
     e.getResponseHeaders().set("Content-Range","bytes "+start+"-"+(end-1)+"/"+video.length);
     e.getResponseHeaders().set("ETag",start>0&&key.equals("changed")?"\"v2\"":"\"v1\"");
     e.sendResponseHeaders(206,end-start);
     e.getResponseBody().write(video,start,end-start);
    }else{
     if(key.equals("watch")){
      key="index.m3u8";
      e.getResponseHeaders().set("Content-Type","application/vnd.apple.mpegurl");
     }
     byte[] data=Files.readAllBytes(dir.resolve(key));
     e.sendResponseHeaders(200,data.length);e.getResponseBody().write(data);
    }
   }finally{e.close();}
  });
  server.start();
  try{
   String base="http://127.0.0.1:"+server.getAddress().getPort();
   if(Files.exists(dir.resolve("sample.mp4")))MediaCheck.main(new String[]{base,args[0]});
   VideoTest o=new VideoTest();
   File f=dir.resolve("copy.mp4").toFile();
   Transfer.fetch(base+"/range",f,"",o);
   assert video.length>16384&&Arrays.equals(video,Files.readAllBytes(f.toPath()));
   assert Filespec.verified(f,"clip.bin","video/unknown").equals("clip.mp4");
   File partial=dir.resolve("partial").toFile();
   try{Transfer.fetch(base+"/changed",partial,"",o);throw new AssertionError();}catch(Transfer.Restart expected){}
   assert partial.length()==16384;
   try{Transfer.fetch(base+"/gone",partial,o.tag,o);throw new AssertionError();}catch(Playlist.Unsupported expected){assert expected.getMessage().contains("410");}
   assert Arrays.equals(Arrays.copyOf(video,16384),Files.readAllBytes(partial.toPath()));
   File overflow=dir.resolve("overflow.tmp").toFile();
   try{Transfer.fetch(base+"/overflow",overflow,"",o);throw new AssertionError();}catch(Transfer.Restart expected){assert overflow.length()==0;}
   File replacement=dir.resolve("replacement.mp4").toFile();
   Transfer.fetch(base+"/clip.mp4",replacement,"",o);
   assert Arrays.equals(video,Files.readAllBytes(replacement.toPath()));
   assert Arrays.equals(Arrays.copyOf(video,16384),Files.readAllBytes(partial.toPath()));
   Files.writeString(dir.resolve("expired.mp4"),"\uFEFF{\"error\":\"expired\"}");
   try{Filespec.verified(dir.resolve("expired.mp4").toFile(),"expired.mp4","video/mp4");throw new AssertionError();}
   catch(Playlist.Unsupported expected){assert expected.getMessage().contains("Web page");}
   System.out.println("HTTP 410 replacement, preserved partial, malformed range and JSON rejection OK");
   File stream=dir.resolve("stream.ts").toFile();
   try{Transfer.fetch(base+"/watch",stream,"",o);throw new AssertionError();}catch(Transfer.UnsupportedHls expected){}
   Playlist.fetch(base+"/watch",stream,"",o);
   HlsCheck.main(new String[]{base,dir.resolve("result.ts").toString()});
   ByteArrayOutputStream joined=new ByteArrayOutputStream();
   for(String line:Files.readAllLines(dir.resolve("index.m3u8")))if(line.endsWith(".ts"))joined.write(Files.readAllBytes(dir.resolve(line)));
   for(String name:new String[]{"stream.ts","result.ts"})assert Arrays.equals(joined.toByteArray(),Files.readAllBytes(dir.resolve(name)));
   StringBuilder ranges=new StringBuilder("#EXTM3U\n#EXT-X-VERSION:4\n");
   for(String name:Files.readAllLines(dir.resolve("index.m3u8")))if(name.endsWith(".ts")){
    ranges.append("#EXTINF:2,\n#EXT-X-BYTERANGE:").append(Files.size(dir.resolve(name)))
     .append(ranges.indexOf("joined.ts")<0?"@0":"").append("\njoined.ts\n");
   }
   ranges.append("#EXT-X-ENDLIST\n");
   Files.write(dir.resolve("joined.ts"),joined.toByteArray());
   Files.writeString(dir.resolve("ranges.m3u8"),ranges);
   File single=dir.resolve("single.ts").toFile();
   Playlist.fetch(base+"/ranges.m3u8",single,"",o);
   assert Arrays.equals(joined.toByteArray(),Files.readAllBytes(single.toPath()));
   Files.writeString(dir.resolve("wrong.m3u8"),ranges.toString().replace("joined.ts","clip.mp4"));
   File wrong=dir.resolve("wrong.ts").toFile();
   try{Playlist.fetch(base+"/wrong.m3u8",wrong,"",o);throw new AssertionError();}catch(Playlist.Unsupported expected){assert wrong.length()==0;}
   Files.writeString(dir.resolve("nested.m3u8"),"#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=1234\nwatch\n");
   File nested=dir.resolve("nested.zip").toFile();
   new StreamArchive(base+"/nested.m3u8",o).save(nested);
   try(ZipFile zip=new ZipFile(nested)){
    for(String name:Files.readAllLines(dir.resolve("index.m3u8")))if(name.endsWith(".ts"))
     assert Arrays.equals(zip.getInputStream(zip.getEntry(name)).readAllBytes(),Files.readAllBytes(dir.resolve(name)));
   }
   Files.writeString(dir.resolve("bad.ts"),"G"+"x".repeat(375));
   Files.writeString(dir.resolve("broken.m3u8"),"#EXTM3U\n#EXTINF:2,\nbad.ts\n#EXT-X-ENDLIST\n");
   File bad=dir.resolve("bad-copy.ts").toFile();
   try{Playlist.fetch(base+"/broken.m3u8",bad,"",o);throw new AssertionError();}catch(IOException expected){assert bad.length()==0;}
   System.out.println("HLS byte ranges, nested archive and damaged packet rejection OK");
   File archive=dir.resolve("parts.zip").toFile();
   new StreamArchive(base+"/watch",o).save(archive);
   try(ZipFile zip=new ZipFile(archive)){
    assert zip.size()>2;
    for(var entry:Collections.list(zip.entries())){
     String name=entry.getName().equals("watch")?"index.m3u8":entry.getName();
     assert Arrays.equals(zip.getInputStream(entry).readAllBytes(),Files.readAllBytes(dir.resolve(name)));
    }
   }
   MediaInfoCheck.main(new String[]{dir.resolve("clip.mp4").toString(),"320×180","00:12"});
   System.out.println("MP4 ranges, changed ETag, expired link, extensionless HLS, TS and ZIP bytes OK");
  }finally{server.stop(0);}
 }
}
