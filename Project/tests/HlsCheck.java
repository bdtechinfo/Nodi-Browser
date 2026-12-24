package io.nodi.browser;
import java.io.*;
class HlsCheck implements Transfer.Observer {
 String tag="";
 long bytes;
 boolean stop=true;
 public void check() throws IOException{if(stop&&bytes>0)throw new InterruptedIOException();}
 public void update(long d,long n,String t){tag=t;bytes=d;}
 public static void main(String[] args)throws Exception{
  HlsCheck c=new HlsCheck();
  File f=new File(args[1]);
  String url=args[0]+"/master.m3u8?test=1";
  assert Filespec.name(url,null,"video/mp2t",null).equals("master.ts");
  try{Transfer.fetch(args[0]+"/locked.m3u8",f,"",c);throw new AssertionError();}catch(Playlist.Unsupported ok){}
  try{Transfer.fetch(url,f,"",c);throw new AssertionError();}catch(InterruptedIOException ok){}
  c.stop=false;
  Transfer.fetch(url,f,c.tag,c);
  assert f.length()>0;
  String shown=Filespec.name(url,null,"video/mp2t",String.join("",java.util.Collections.nCopies(93,"A")));
  String confirmed=Filespec.submitted(shown,shown,false,true);
  assert shown.equals(confirmed);
  File longName=new File(f.getParentFile(),confirmed);
  Transfer.fetch(url,longName,"",c);
  assert java.util.Arrays.equals(java.nio.file.Files.readAllBytes(f.toPath()),java.nio.file.Files.readAllBytes(longName.toPath()));
  System.out.println("93-character title: displayed = confirmed, TS saved byte-for-byte");
  System.out.println("HLS interrupt, retry and encryption rejection OK");
 }
}
