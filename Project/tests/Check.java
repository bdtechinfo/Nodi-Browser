package io.nodi.browser;
import java.io.*;
import java.nio.file.*;
public class Check implements Transfer.Observer{
 String tag="";
 public void check(){}
 public void update(long d,long n,String t){tag=t;}
 public static void main(String[] args)throws Exception{
  assert Filespec.name("https://a/get","attachment; filename=f.pdf; filename*=UTF-8''%E0%A6%95%20A+B.pdf","application/pdf",null).equals("ক A+B.pdf");
  assert Filespec.name("https://a/v.mp4",null,"video/mp4","100% Example | Domain.com").equals("100 Example Domain.com.mp4");
  assert Filespec.name("https://a/file%20one.pdf?q=1",null,"application/pdf",null).equals("file one.pdf");
  Check c=new Check();
  File f=File.createTempFile("part","bin");f.deleteOnExit();
  try{Transfer.fetch(args[0]+"/drop",f,"",c);throw new AssertionError();}catch(IOException expected){}
  assert f.length()==2097152;
  try{Transfer.fetch(args[0]+"/restart",f,c.tag,c);throw new AssertionError();}catch(Transfer.Restart expected){}
  assert f.length()==2097152;
  Transfer.fetch(args[0]+"/drop",f,c.tag,c);
  byte[] b=Files.readAllBytes(f.toPath());assert b.length==8388608;
  for(int i=0;i<b.length;i++)assert b[i]==(byte)i;
  System.out.println("Names, interruption, restart protection, recovery OK");
 }
}
