package io.nodi.browser;
import org.junit.*;
import static org.junit.Assert.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowContentResolver;
import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.*;
import java.io.*;
import java.nio.file.Files;
import java.util.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34)
public class PublishTest {
 static class Storage extends ContentProvider {
  File target;
  String name,folder;
  boolean visible;volatile int deleted;
  Storage(File file){target=file;}
  public boolean onCreate(){return true;}
  public Uri insert(Uri uri,ContentValues data){
   name=data.getAsString("_display_name");folder=data.getAsString("relative_path");
   assertEquals(Integer.valueOf(1),data.getAsInteger("is_pending"));
   return Uri.withAppendedPath(uri,"44");
  }
  public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{
   return ParcelFileDescriptor.open(target,ParcelFileDescriptor.MODE_CREATE|ParcelFileDescriptor.MODE_READ_WRITE|ParcelFileDescriptor.MODE_TRUNCATE);
  }
  public int update(Uri uri,ContentValues data,String where,String[] args){
   visible=data.getAsInteger("is_pending")==0;return 1;
  }
  public Cursor query(Uri uri,String[] fields,String where,String[] args,String sort){
   MatrixCursor cursor=new MatrixCursor(fields);cursor.addRow(new Object[]{name});return cursor;
  }
  public int delete(Uri uri,String where,String[] args){deleted++;return 1;}
  public String getType(Uri uri){return "video/mp2t";}
 }
 @Test public void readyFileSurvivesRestartAndLowSpace()throws Exception{
  Context c=RuntimeEnvironment.getApplication();Transfers.prefs=null;Transfers.tasks.clear();Transfers.init(c);
  Transfers.Task task=new Transfers.Task(c,"https://example.org/file","copy.mp4","video/mp4","");
  Files.write(task.part.toPath(),new byte[1024]);task.total=1024;task.ready=true;task.save();
  try{Transfers.space(task.part,Long.MAX_VALUE);fail("Storage limit ignored");}
  catch(Playlist.Unsupported expected){assertTrue(expected.getMessage().contains("Low storage"));}
  Transfers.prefs=null;Transfers.tasks.clear();Transfers.init(c);
  Transfers.Task saved=Transfers.tasks.get(0);assertTrue(saved.ready);assertEquals(1024,saved.part.length());
  Files.write(saved.part.toPath(),new byte[512]);
  Transfers.prefs=null;Transfers.tasks.clear();Transfers.init(c);
  assertFalse(Transfers.tasks.get(0).ready);
 }
 @Test public void publishAndRestore()throws Exception{
  Context c=RuntimeEnvironment.getApplication();Transfers.prefs=null;Transfers.tasks.clear();Transfers.init(c);
  File out=new File(c.getCacheDir(),"saved.ts");
  Storage fake=new Storage(out);
  ShadowContentResolver.registerProviderInternal("media",fake);
  Shadows.shadowOf(c.getContentResolver()).registerOutputStream(Uri.withAppendedPath(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI,"44"),new FileOutputStream(out));
  String name=Filespec.submitted(String.join("",Collections.nCopies(93,"A")),"",false,true);
  Transfers.Task t=new Transfers.Task(c,"https://example.org/index.m3u8",name,"video/mp2t","");
  byte[] data=new byte[188*128];new Random(123).nextBytes(data);Files.write(t.part.toPath(),data);
  Transfers.publish(c,t);
  assertTrue(fake.visible);assertEquals("Download/Nodi/video",fake.folder);
  assertEquals(name,fake.name);assertArrayEquals(data,Files.readAllBytes(out.toPath()));
  t.total=t.done=data.length;t.status="Completed";t.save();
  Transfers.Task other=new Transfers.Task(c,"https://example.org/sample.mp4","sample.mp4","video/mp4","");
  Files.write(other.part.toPath(),data);other.status="Downloading";other.agent="NodiTest/17";other.save();
  Transfers.prefs=null;Transfers.tasks.clear();Transfers.init(c);
  assertEquals(2,Transfers.tasks.size());
  for(Transfers.Task job:Transfers.tasks){
   assertEquals(job.name.equals(name)?"Completed":"Paused",job.status);
   assertEquals(data.length,job.done);
   if(job.uri.isEmpty())assertEquals("NodiTest/17",job.agent);
  }
 }
}
