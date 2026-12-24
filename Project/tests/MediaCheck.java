package io.nodi.browser;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
public class MediaCheck implements Transfer.Observer {
 public void check(){}
 public void update(long d,long n,String tag){}
 public static void main(String[] args)throws Exception{
  String base=args[0]+"/";
  File dir=new File(args[1]);
  MediaCheck o=new MediaCheck();
  for(String ext:"mp4 m4v mkv webm mov avi 3gp flv mpeg mpg ts mts m2ts wmv asf ogv".split(" ")){
   String path="sample."+ext;
   File original=new File(dir,path);
   String proposed=Filespec.name(base+path,null,"video/unknown","Title");
   assert proposed.equals("Title."+ext):proposed;
   File f=new File(dir,"result");f.delete();
   Transfer.fetch(base+path,f,"",o);
   assert Arrays.equals(Files.readAllBytes(f.toPath()),Files.readAllBytes(original.toPath()));
   String actual=Filespec.verified(f,proposed,"video/unknown");
   System.out.println(path+" -> "+actual);
   assert actual.equals(proposed):actual;
  }
  assert Filespec.name(base+"opaque",null,"video/unknown","Title").equals("Title.bin");
  assert Filespec.verified(new File(dir,"opaque"),"Title.mp4","video/mp4").equals("Title.bin");
  assert Filespec.verified(new File(dir,"sample.mkv"),"Title.mp4","video/mp4").equals("Title.mkv");
  for(String name:new String[]{"index.m3u8","index.mpd","list.mpd"}){
   File file=new File(dir,name+".zip");new StreamArchive(base+name,o).save(file);
   int count=0;
   try(ZipFile z=new ZipFile(file)){
    for(ZipEntry e:Collections.list(z.entries())){
     count++;
     assert Arrays.equals(z.getInputStream(e).readAllBytes(),Files.readAllBytes(new File(dir,e.getName()).toPath()));
    }
   }
   assert count>1;
   System.out.println(name+" exact archive entries "+count);
  }
  for(String name:new String[]{"protected.mpd","locked.m3u8","live.m3u8","malformed.mpd"}){
   try{new StreamArchive(base+name,o).save(new File(dir,"bad.zip"));throw new AssertionError(name);}
   catch(Playlist.Unsupported ok){System.out.println(name+" rejected: "+ok.getMessage());}
  }
  for(int code:new int[]{401,403,404,410})try{Transfer.validateAccess(code);throw new AssertionError();}catch(Playlist.Unsupported ok){}
 }
}
