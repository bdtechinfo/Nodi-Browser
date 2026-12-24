package io.nodi.browser;
import android.view.*;
import android.graphics.*;
import android.app.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import java.io.*;
import java.time.Duration;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class VisualTest {
 void render(View v,int width,int height,String name)throws Exception{
  int exact=View.MeasureSpec.EXACTLY;
  v.measure(View.MeasureSpec.makeMeasureSpec(width,exact),View.MeasureSpec.makeMeasureSpec(height,exact));
  v.layout(0,0,width,height);
  Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofSeconds(2));
  Bitmap bm=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
  v.draw(new Canvas(bm));
  try(OutputStream out=new FileOutputStream(System.getProperty("java.io.tmpdir")+"/nodi-"+name+".png")){
   bm.compress(Bitmap.CompressFormat.PNG,100,out);
  }
 }
 @Test @Config(qualifiers="w320dp-h640dp-mdpi") public void barsAndPlayer()throws Exception{
  Transfers.prefs=null;Transfers.tasks.clear();
  Browser b=Robolectric.buildActivity(Browser.class).setup().get();
  b.go("https://example.org/articles/video");
  render(b.top,320,60,"address");render(b.nav,300,54,"nav");
  VideoPanel panel=new VideoPanel(b);b.clock.removeCallbacks(panel.poll);
  panel.render("[83,240,false,true,false,1.5]");
  render(panel.dialog.getWindow().getDecorView(),304,520,"player");panel.dialog.dismiss();
  PrivateWindow p=Robolectric.buildActivity(PrivateWindow.class).setup().get();
  render(p.getWindow().getDecorView().findViewById(android.R.id.content),320,640,"private");
 }
 @Test public void startup()throws Exception{
  Transfers.prefs=null;Transfers.tasks.clear();
  Browser b=Robolectric.buildActivity(Browser.class).setup().get();
  android.widget.ImageView logo=new android.widget.ImageView(b);
  logo.setImageDrawable(b.getDrawable(b.getApplicationInfo().icon));render(logo,192,192,"launcher");
  WaveIntro wave=new WaveIntro(b);
  render(wave,390,844,"splash");
  render(b.root,390,844,"launch-home");
  File frames=new File(System.getProperty("java.io.tmpdir"),"intro");frames.mkdirs();
  for(int i=0;i<=80;i++){
   wave.frame(i/80f);
   Bitmap bm=Bitmap.createBitmap(390,844,Bitmap.Config.ARGB_8888);
   Canvas canvas=new Canvas(bm);b.root.draw(canvas);
   int save=canvas.saveLayerAlpha(0,0,390,844,Math.round(255*wave.getAlpha()));
   wave.draw(canvas);canvas.restoreToCount(save);
   try(OutputStream out=new FileOutputStream(new File(frames,"frame"+i+".png"))){
    bm.compress(Bitmap.CompressFormat.PNG,100,out);
   }
   bm.recycle();
  }
  Transfers.prefs.edit().putBoolean("reduce",true).putString("tabs","[\"https://example.org/\",\"https://example.net/\"]").apply();
  Browser next=Robolectric.buildActivity(Browser.class).setup().get();
  Dialog prompt=org.robolectric.shadows.ShadowDialog.getLatestDialog();
  render(prompt.getWindow().getDecorView(),374,184,"restore");
  prompt.dismiss();
 }
 @Test public void home()throws Exception{
  Transfers.prefs=null;Transfers.tasks.clear();
  Browser b=Robolectric.buildActivity(Browser.class).setup().get();
  render(b.root,390,800,"home");
  HlsPicker format=new HlsPicker(b,-1,i->{});render(format.dialog.getWindow().getDecorView(),374,365,"hls");format.dialog.dismiss();
  ToolsPanel tools=new ToolsPanel(b);render(tools.dialog.getWindow().getDecorView(),390,844,"tools");tools.dialog.dismiss();
  SettingsPanel settings=new SettingsPanel(b,false);render(settings.dialog.getWindow().getDecorView(),390,844,"settings");
  settings.select(1);render(settings.dialog.getWindow().getDecorView(),390,844,"transfers");settings.dialog.dismiss();
  b.showMedia(b.web,new java.util.ArrayList<>(java.util.Arrays.asList("https://127.0.0.1/720p.av1.mp4.m3u8","https://127.0.0.1/480p.av1.mp4.m3u8","https://127.0.0.1/clip.mp4")));
  Dialog sources=org.robolectric.shadows.ShadowDialog.getLatestDialog();View media=sources.getWindow().getDecorView();
  Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofMillis(500));
  String[] sample={"720p   ·   ≈ 84 MB    ·    06:24","480p   ·   ≈ 41 MB    ·    06:24","640×360   ·   5.2 MB    ·    00:35"};
  for(int j=0;j<3;j++)((android.widget.TextView)media.findViewWithTag("meta"+(j+1))).setText(sample[j]);
  render(media,390,405,"media");sources.dismiss();
  b.menu();Dialog menu=org.robolectric.shadows.ShadowDialog.getLatestDialog();
  render(menu.getWindow().getDecorView(),374,620,"menu");menu.dismiss();
  b.remember("marks","https://example.org/articles/sample");b.links("marks");
  Dialog bookmarks=org.robolectric.shadows.ShadowDialog.getLatestDialog();
  render(bookmarks.getWindow().getDecorView(),374,400,"bookmarks");bookmarks.dismiss();
  b.clear();Dialog clear=org.robolectric.shadows.ShadowDialog.getLatestDialog();
  render(clear.getWindow().getDecorView(),374,380,"clear");clear.dismiss();
  b.offer("https://example.org/test.m3u8",null,"video/mp2t",-1,"River in the evening");
  render(org.robolectric.shadows.ShadowDialog.getLatestDialog().getWindow().getDecorView(),374,390,"save");
 }
 @Test @Config(qualifiers="w320dp-h640dp-mdpi") public void compactDownloads()throws Exception{
  Transfers.prefs=null;Transfers.tasks.clear();
  Browser b=Robolectric.buildActivity(Browser.class).setup().get();
  render(b.root,320,640,"compact-home");
  b.go("https://example.org/river?token=test");
  b.select(b.newTab());b.go("https://example.net/photos");
  b.select(b.newTab());TabPanel tabs=new TabPanel(b);
  render(tabs.dialog.getWindow().getDecorView(),304,400,"tabs");tabs.dialog.dismiss();
  b.blocking();Dialog prompt=org.robolectric.shadows.ShadowDialog.getLatestDialog();
  render(prompt.getWindow().getDecorView(),304,400,"filter");prompt.dismiss();
  b.manualDownload();Dialog entry=org.robolectric.shadows.ShadowDialog.getLatestDialog();
  render(entry.getWindow().getDecorView(),304,320,"entry");entry.dismiss();
  Transfers.Task sampleFile=new Transfers.Task(b,"https://example.org/river.mp4","River in the evening at the old bridge with a very long title.mp4","video/mp4","");
  sampleFile.status="Paused";sampleFile.done=2097152;sampleFile.total=8388608;
  Transfers.tasks.add(sampleFile);
  Transfers.Task complete=new Transfers.Task(b,"https://example.org/coast.mp4","Coast at sunrise.mp4","video/mp4","");
  complete.uri="content://media/downloads/45";complete.status="Completed";complete.done=complete.total=12582912;
  Transfers.tasks.add(complete);b.downloads();
  render(b.library.getWindow().getDecorView(),304,525,"downloads");
  View downloads=b.library.getWindow().getDecorView();
  downloads.findViewWithTag("selectAll").performClick();
  render(downloads,304,525,"selection");
  downloads.findViewWithTag("deleteSelected").performClick();
  Dialog confirm=org.robolectric.shadows.ShadowDialog.getLatestDialog();
  render(confirm.getWindow().getDecorView(),304,460,"delete");confirm.dismiss();b.library.dismiss();
  b.actions(sampleFile);Dialog options=org.robolectric.shadows.ShadowDialog.getLatestDialog();
  render(options.getWindow().getDecorView(),304,365,"actions");options.dismiss();
 }
}
