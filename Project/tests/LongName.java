package io.nodi.browser;
import java.util.*;
public class LongName {
 public static void main(String[] a){
  for(String ext:new String[]{"ts","zip","mp4","webm"}){
   String mime=Filespec.types.get(ext);
   for(String unit:new String[]{"A","ট","🌙"}){
    for(int n=1;n<=300;n++){
     String title=String.join("",Collections.nCopies(n,unit));
     String s=Filespec.name("https://site.test/source.m3u8",null,mime,title);
     if(!s.equals(Filespec.submitted(s,s,ext.equals("zip"),ext.equals("ts")))||!s.equals(Filespec.clean(s))||!s.endsWith("."+ext)||s.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>240)
      throw new AssertionError("Input "+n+" units, displayed "+s.length()+", after tap "+Filespec.clean(s).length()+" ("+ext+")");
    }
   }
  }
  System.out.println("3600 filename length and extension checks OK");
 }
}
