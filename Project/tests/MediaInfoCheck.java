package io.nodi.browser;
import java.nio.file.*;
import java.util.Arrays;
public class MediaInfoCheck{
 public static void main(String[] args)throws Exception{
  byte[] data=Files.readAllBytes(Paths.get(args[0]));
  MediaInfo info=new MediaInfo();
  info.mp4(Arrays.copyOf(data,Math.min(data.length,32768)));
  if(info.seconds==0||info.resolution.isEmpty())info.mp4(Arrays.copyOfRange(data,Math.max(0,data.length-65536),data.length));
  System.out.println("MP4 "+data.length+" bytes | "+info.resolution+" | "+info.duration());
  if(!args[1].equals(info.resolution)||!args[2].equals(info.duration()))throw new AssertionError();
 }
}
