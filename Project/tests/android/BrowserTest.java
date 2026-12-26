package io.nodi.browser;
import org.junit.*;
import static org.junit.Assert.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;
import android.app.*;
import android.content.Intent;
import android.view.*;
import android.widget.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="w390dp-h844dp")
public class BrowserTest {
 @Before public void newProcess(){Transfers.prefs=null;Transfers.tasks.clear();}
 @Test public void firefoxHandoff(){
  Browser b=Robolectric.buildActivity(Browser.class).setup().get();
  String url="https://example.org/clip.mp4?x=1&y=2";
  android.net.Uri link=android.net.Uri.parse("nodidm://download/v1").buildUpon().appendQueryParameter("url",url).build();
  Intent request=new Intent(Intent.ACTION_VIEW,link);
  assertEquals(url,FirefoxDownload.source(request));
  assertNull(FirefoxDownload.source(new Intent(Intent.ACTION_VIEW,link.buildUpon().appendQueryParameter("url",url).build())));
  Transfers.prefs.edit().putBoolean("externalDownloads",true).apply();
  Robolectric.buildActivity(FirefoxDownload.class,request).setup();
  assertEquals(1,Transfers.tasks.size());
  assertTrue(Transfers.tasks.get(0).external);
  assertEquals("clip.mp4",Transfers.tasks.get(0).name);
  assertEquals("",b.url(b.web));
  Robolectric.buildActivity(FirefoxDownload.class,request).setup();
  assertEquals(1,Transfers.tasks.size());
  assertNull(FirefoxDownload.source(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("nodidm://download/v1?url=https://127.0.0.1/a.mp4"))));
 }
 @Test public void sensitiveUrlsStayOutOfAutomaticHistory(){
  Browser b=Robolectric.buildActivity(Browser.class).setup().get();
  String secret="https://example.org/?x=1&access%5Ftoken=private";
  assertTrue(MediaLinks.transientUrl(secret));
  assertTrue(MediaLinks.transientUrl("https://example.org/#id_token=private"));
  assertFalse(MediaLinks.transientUrl("https://example.org/?q=music"));
  b.remember("history",secret);
  assertFalse(Transfers.prefs.contains("visit:"+secret));
  assertFalse(Transfers.prefs.getString("history","").contains("private"));
  b.go(secret);b.session.save();
  assertFalse(Transfers.prefs.getString("tabs","").contains("private"));
 }
 @Test public void progressKeepsControlIdentity(){
  Browser b=Robolectric.buildActivity(Browser.class).setup().get();
  Transfers.Task t=new Transfers.Task(b,"https://example.org/a.mp4","A.mp4","video/mp4","");
  t.status="Downloading";t.total=100;t.done=5;Transfers.tasks.add(t);
  b.downloads();View root=b.library.getWindow().getDecorView();
  ProgressBar meter=root.findViewWithTag("progress");
  assertEquals(5,meter.getProgress());
  View title=find(root,"A.mp4");t.done=48;
  Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(1100));
  assertSame(title,find(root,"A.mp4"));assertSame(meter,root.findViewWithTag("progress"));
  assertEquals(48,meter.getProgress());b.library.dismiss();
 }
 @Test public void motionSettingReachesPageAndHome(){
  Browser b=Robolectric.buildActivity(Browser.class).setup().get();
  SettingsPanel panel=new SettingsPanel(b,false);
  if(!Transfers.prefs.getBoolean("reduce",false))panel.body.findViewWithTag("reduce").performClick();
  assertFalse(b.motion());assertTrue(b.modeScript().contains(",true)"));
  Horizon wave=child(b.root,Horizon.class);assertNotNull(wave);
  assertEquals(1f,wave.phase,0f);panel.dialog.dismiss();
 }
 View find(View v,String name){
  if(v instanceof TextView&&name.contentEquals(((TextView)v).getText()))return v;
  if(v instanceof ViewGroup)for(int j=0;j<((ViewGroup)v).getChildCount();j++){
   View match=find(((ViewGroup)v).getChildAt(j),name);if(match!=null)return match;
  }
  return null;
 }
 View dialog(String name){return find(ShadowDialog.getLatestDialog().getWindow().getDecorView(),name);}
 @Test @Config(qualifiers="w320dp-h640dp-mdpi") public void toolsAndPreferences(){
  Browser b=Robolectric.buildActivity(Browser.class).setup().get();
  b.go("https://example.org/");b.tools();
  for(String name:new String[]{"Search engine","Page text size","Bookmark backup","System VPN settings"})assertNull(dialog(name));
  for(String name:new String[]{"Reader view","Playback speed","Watch later","Save page offline","Reopen last closed tab"})assertNotNull(dialog(name));
  ((View)dialog("Hide address bar").getParent().getParent()).performClick();
  assertEquals(View.GONE,b.top.getVisibility());
  b.tools();((View)dialog("Show address bar").getParent().getParent()).performClick();
  assertEquals(View.VISIBLE,b.top.getVisibility());
  b.settings();
  for(String name:new String[]{"Search engine","Page text size","Bookmark backup","System VPN settings"})assertNotNull(dialog(name));
  ((View)dialog("Search engine").getParent().getParent()).performClick();
  View root=ShadowDialog.getLatestDialog().getWindow().getDecorView();
  assertTrue(root.findViewWithTag("option0").isSelected());
  root.findViewWithTag("option1").performClick();
  assertEquals(1,Transfers.prefs.getInt("engine",-1));
 }
 @Test @Config(qualifiers="w320dp-h640dp-mdpi") public void downloadFiltersAndTabs(){
  Browser b=Robolectric.buildActivity(Browser.class).setup().get();
  b.tabList();View tab=ShadowDialog.getLatestDialog().getWindow().getDecorView();
  assertTrue(tab.findViewWithTag("option2").isSelected());
  tab.findViewWithTag("option0").performClick();assertEquals(2,b.tabs.size());
  Transfers.Task t=new Transfers.Task(b,"https://example.org/a.mp4","Sample.mp4","video/mp4","");
  t.status="Paused";Transfers.tasks.add(t);
  b.downloads();View root=b.library.getWindow().getDecorView();
  assertNotNull(find(root,"Sample.mp4"));find(root,"All ▾").performClick();
  View options=ShadowDialog.getLatestDialog().getWindow().getDecorView();
  assertTrue(options.findViewWithTag("option0").isSelected());
  options.findViewWithTag("option4").performClick();
  assertNotNull(find(root,"No downloads found"));find(root,"Audio ▾").performClick();
  ShadowDialog.getLatestDialog().getWindow().getDecorView().findViewWithTag("option3").performClick();
  View title=find(root,"Sample.mp4");assertNotNull(title);
  ((View)title.getParent().getParent()).performClick();assertNotNull(dialog("Resume"));assertNotNull(dialog("Delete"));
 }
 Transfers.Task fixture(Browser b,String name){
  Transfers.Task t=new Transfers.Task(b,"https://example.org/"+name,name,"video/mp4","");
  t.status="Paused";Transfers.tasks.add(t);t.save();return t;
 }
 @Test public void selectFilteredAndCancel()throws Exception{
  Browser b=Robolectric.buildActivity(Browser.class).setup().get();
  Transfers.Task one=fixture(b,"match1.mp4"),two=fixture(b,"match2.mp4"),other=fixture(b,"other.mp4");
  java.nio.file.Files.write(one.part.toPath(),new byte[]{7});
  b.downloads();View root=b.library.getWindow().getDecorView();
  ((View)find(root,one.name).getParent().getParent()).performLongClick();
  assertNotNull(find(root,"1 selected"));
  child(root,EditText.class).setText("match");assertNull(find(root,"1 selected"));
  find(root,"Select all").performClick();assertNotNull(find(root,"2 selected"));
  root.findViewWithTag("deleteSelected").performClick();dialog("Cancel").performClick();
  assertEquals(3,Transfers.tasks.size());assertTrue(one.part.exists());
  root.findViewWithTag("deleteSelected").performClick();dialog("Delete").performClick();
  assertEquals(1,Transfers.tasks.size());assertSame(other,Transfers.tasks.get(0));
  assertFalse(one.part.exists());assertFalse(Transfers.prefs.contains("job"+two.id));
 }
 @Test public void bulkKeepsFilesAndStopsRunning(){
  Browser b=Robolectric.buildActivity(Browser.class).setup().get();
  Transfers.Task saved=fixture(b,"saved.mp4"),active=fixture(b,"running.mp4"),writing=fixture(b,"writing.mp4");
  PublishTest.Storage store=new PublishTest.Storage(null);
  org.robolectric.shadows.ShadowContentResolver.registerProviderInternal("media",store);
  saved.uri="content://media/downloads/33";saved.status="Completed";saved.save();
  active.running=true;writing.running=true;writing.status="Saving";
  b.downloads();View root=b.library.getWindow().getDecorView();
  find(root,"Select all").performClick();find(root,"Deselect all").performClick();
  assertNull(find(root,"3 selected"));find(root,"Select all").performClick();
  root.findViewWithTag("deleteSelected").performClick();
  assertFalse(child(ShadowDialog.getLatestDialog().getWindow().getDecorView(),CheckBox.class).isChecked());
  dialog("Delete").performClick();
  assertEquals(0,store.deleted);assertFalse(Transfers.tasks.contains(saved));assertTrue(active.cancel&&active.pause);
  assertTrue(Transfers.tasks.contains(writing));assertFalse(writing.cancel);
 }
 @Test public void bulkFileRemoval()throws Exception{
  Browser b=Robolectric.buildActivity(Browser.class).setup().get();
  Transfers.Task saved=fixture(b,"sample.mp4");
  saved.uri="content://media/downloads/44";saved.status="Completed";saved.save();
  PublishTest.Storage storage=new PublishTest.Storage(null);
  org.robolectric.shadows.ShadowContentResolver.registerProviderInternal("media",storage);
  b.downloads();View root=b.library.getWindow().getDecorView();
  find(root,"Select all").performClick();root.findViewWithTag("deleteSelected").performClick();
  child(ShadowDialog.getLatestDialog().getWindow().getDecorView(),CheckBox.class).performClick();
  dialog("Delete").performClick();
  for(int i=0;i<100&&saved.deleting;i++){
   Thread.sleep(10);Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
  }
  assertEquals(1,storage.deleted);assertFalse(Transfers.tasks.contains(saved));
 }
 @Test public void fileNameRequired(){
  Browser b=Robolectric.buildActivity(Browser.class).setup().get();
  b.offer("https://example.org/video.mp4",null,"video/mp4",1234,"Test");
  EditText input=child(ShadowDialog.getLatestDialog().getWindow().getDecorView(),EditText.class);
  input.setText("  ");dialog("Download").performClick();
  assertNotNull(input.getError());assertTrue(Transfers.tasks.isEmpty());
 }
 @Test public void cloudRestoreAndUpdateVersions()throws Exception{
  Browser b=Robolectric.buildActivity(Browser.class).setup().get();
  Transfers.prefs.edit().putString("later","https://example.org/video").putInt("theme",2).apply();
  String snapshot=CloudAccount.buildSnapshot(b);
  Transfers.prefs.edit().remove("later").putInt("theme",0).apply();
  CloudAccount.applySnapshot(b,snapshot);
  assertEquals("https://example.org/video",Transfers.prefs.getString("later",""));
  assertEquals(2,Transfers.prefs.getInt("theme",0));
  CloudAccount.applySnapshot(b,"{settings:{theme:99,limit:0,zoom:0}}");
  assertEquals(2,Transfers.prefs.getInt("theme",0));
  assertTrue(UpdateJob.newer("0.28","0.27"));
  assertFalse(UpdateJob.newer("0.28","0.28"));
  assertFalse(UpdateJob.newer("0.9","0.28"));
 }
 @Test public void tabSwitchAndClose(){
  Browser b=Robolectric.buildActivity(Browser.class).setup().get();
  b.go("https://example.org/a?token=x");android.webkit.WebView first=b.web;
  b.select(b.newTab());b.go("https://example.org/b");
  TabPanel tabs=new TabPanel(b);
  assertNotNull(find(tabs.group,"https://example.org/a…"));
  tabs.group.findViewWithTag("option2").performClick();assertSame(first,b.web);
  tabs=new TabPanel(b);tabs.group.findViewWithTag("closeTab1").performClick();
  assertSame(first,b.web);assertEquals(1,b.tabs.size());
  assertEquals("https://example.org/b",Transfers.prefs.getString("closed",""));
  tabs.group.findViewWithTag("closeTab0").performClick();
  assertEquals(1,b.tabs.size());assertEquals("",b.url(b.web));
  assertFalse(Transfers.prefs.contains("closed"));
  tabs.dialog.dismiss();b.reopen();assertEquals("https://example.org/a?token=x",b.url(b.web));
  assertNull(b.temporaryClosed);
 }
 @Test public void homeAndMenuActions(){
  Browser b=Robolectric.buildActivity(Browser.class).setup().get();
  for(String title:new String[]{"Downloads","Bookmarks","History","Watch later","Private","Ad block","Tools","Settings"})
   assertTrue(((View)find(b.root,title).getParent()).isClickable());
  b.menu();
  for(String title:new String[]{"Bookmarks","History","Downloads","Settings","Add bookmark","Refresh","Share","Find in page","Private","QR code","Translate","Tools"})
   assertTrue(((View)dialog(title).getParent()).isClickable());
 }
 @Test public void launchAndQueue(){
  Browser b=Robolectric.buildActivity(Browser.class).setup().get();
  assertNotNull(find(b.root,"Downloads"));assertNotNull(find(b.root,"Private"));
  b.menu();assertNotNull(dialog("QR code"));ShadowDialog.getLatestDialog().dismiss();
  b.settings();assertNotNull(dialog("Settings"));ShadowDialog.getLatestDialog().dismiss();
  String title=String.join("",java.util.Collections.nCopies(93,"A"));
  b.offer("https://example.org/sample.m3u8",null,"video/mp2t",-1,title);
  assertTrue(dialog("Download").performClick());
  assertEquals(1,Transfers.tasks.size());assertTrue(Transfers.tasks.get(0).name.endsWith(".ts"));
  assertTrue(Transfers.tasks.get(0).name.length()<=95);
  assertTrue(b.library==null||!b.library.isShowing());
  b.downloads();
  assertTrue(b.library.isShowing());
 }

 @Test public void browserBarsAndVideo(){
  Browser b=Robolectric.buildActivity(Browser.class).setup().get();
  assertEquals("1",b.bars.count.getText().toString());
  b.go("https://example.org/watch");assertFalse(b.bar.hasFocus());b.bar.requestFocus();b.bar.setText("new search");
  b.web.getWebViewClient().onPageFinished(b.web,"https://example.org/watch");
  assertEquals("new search",b.bar.getText().toString());
  b.bar.clearFocus();
  b.select(b.newTab());assertEquals("2",b.bars.count.getText().toString());
  b.onBackPressed();assertEquals("1",b.bars.count.getText().toString());
  VideoPanel panel=new VideoPanel(b);
  panel.render("[42,120,false,true,false,1.5]");
  assertEquals("00:42 / 02:00",panel.time.getText().toString());
  assertEquals(350,panel.seek.getProgress());assertEquals("Pause",panel.play.getContentDescription());
  assertEquals("On",panel.mute.getText().toString());assertEquals("Off",panel.loop.getText().toString());
  panel.render("[10,0,true,false,true,1]");assertFalse(panel.seek.isEnabled());
  assertEquals("Play",panel.play.getContentDescription());panel.dialog.dismiss();
 }
 @Test public void privateWindow(){
  PrivateWindow p=Robolectric.buildActivity(PrivateWindow.class).setup().get();
  View root=p.getWindow().getDecorView();
  assertNotNull(find(root,"Close (1)"));
  find(root,"New").performClick();assertNotNull(find(root,"Close (2)"));
  find(root,"Close (2)").performClick();assertNotNull(find(root,"Close (1)"));
  find(root,"Exit").performClick();assertTrue(p.isFinishing());
 }
 @Test public void extras(){
  Browser b=Robolectric.buildActivity(Browser.class).setup().get();
  b.extras.notes();assertNotNull(dialog("Dictate"));dialog("Save").performClick();
  b.blocking();assertTrue(ShadowDialog.getLatestDialog().isShowing());
  ((Prompt)ShadowDialog.getLatestDialog()).getButton(Prompt.BUTTON_POSITIVE).performClick();
  Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
  assertFalse(((FilteredClient)b.web.getWebViewClient()).enabled);
  b.select(b.newTab());assertFalse(((FilteredClient)b.web.getWebViewClient()).enabled);
  b.go("http://example.org");
  assertEquals("https://example.org",b.web.getUrl());
 }
 @Test public void confirmArchive(){
  Browser b=Robolectric.buildActivity(Browser.class).setup().get();
  b.offer("https://example.org/index.mpd",null,"video/unknown",-1,"Sample");
  dialog("Download").performClick();
  assertEquals("Sample.zip",Transfers.tasks.get(0).name);
  assertEquals("application/zip",Transfers.tasks.get(0).type);
 }

 @Test @Config(qualifiers="w320dp-h640dp-mdpi") public void switchesAndSources(){
  Browser b=Robolectric.buildActivity(Browser.class).setup().get();
  SettingsPanel p=new SettingsPanel(b,false);
  p.tabs[1].performClick();p.body.findViewWithTag("wifi").performClick();
  assertTrue(Transfers.prefs.getBoolean("wifi",false));p.dialog.dismiss();
  SettingsPanel q=new SettingsPanel(b,true);ViewGroup row=q.body.findViewWithTag("wifi");
  assertTrue(((SettingsPanel.Knob)row.getChildAt(2)).on);row.performClick();
  assertFalse(Transfers.prefs.getBoolean("wifi",false));q.dialog.dismiss();
  String page="https://p.test",src="https://s.test/demo.mp4?auth=1";
  MediaLinks m=new MediaLinks();m.add(page,"https://s.test/chunk.ts");m.add(page,src);
  assertEquals(1,m.current(page).size());assertTrue(m.current("https://other").isEmpty());
  b.showMedia(b.web,new java.util.ArrayList<>(m.current(page)));
  ShadowDialog.getLatestDialog().getWindow().getDecorView().findViewWithTag("media1").performClick();
  dialog("Download").performClick();assertEquals(src,Transfers.tasks.get(0).url);
 }
 <T extends View> T child(View v,Class<T> c){
  if(c.isInstance(v))return c.cast(v);
  if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++){
   T result=child(((ViewGroup)v).getChildAt(i),c);if(result!=null)return result;
  }
  return null;
 }
 @Test public void bookmarkRoundTrip(){
  Browser b=Robolectric.buildActivity(Browser.class).setup().get();
  String url="https://example.org/sample?x=1";
  b.go(url);b.menu();assertTrue(((View)dialog("Add bookmark").getParent()).performClick());
  assertEquals(url,Transfers.prefs.getString("marks",""));
  b.remember("marks","https://example.net/");b.remember("marks",url);
  Browser fresh=Robolectric.buildActivity(Browser.class).setup().get();
  fresh.links("marks");View root=ShadowDialog.getLatestDialog().getWindow().getDecorView();
  ListView list=child(root,ListView.class);assertEquals(2,list.getCount());
  child(root,EditText.class).setText("sample");assertEquals(1,list.getCount());
  assertEquals(url,list.getItemAtPosition(0));
  list.performItemClick(null,0,0);assertEquals(url,fresh.url(fresh.web));
  Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();fresh.links("marks");list=child(ShadowDialog.getLatestDialog().getWindow().getDecorView(),ListView.class);
  list.getOnItemLongClickListener().onItemLongClick(list,null,0,0);
  assertTrue(ShadowDialog.getLatestDialog().getWindow().getDecorView().findViewWithTag("option3").performClick());
  Prompt edit=(Prompt)ShadowDialog.getLatestDialog();
  EditText field=child(edit.getWindow().getDecorView(),EditText.class);
  field.setText("javascript:void(0)");edit.getButton(-1).performClick();assertNotNull(field.getError());
  ((EditText)edit.getWindow().getDecorView().findViewWithTag("title")).setText("বাংলা");
  ((EditText)edit.getWindow().getDecorView().findViewWithTag("folder")).setText("News");
  field.setText("https://example.org/changed");edit.getButton(-1).performClick();
  assertEquals("বাংলা",LibraryInfo.name("https://example.org/changed"));
  assertEquals("News",LibraryInfo.folder("https://example.org/changed"));
  assertEquals("https://example.org/changed",list.getItemAtPosition(0));
  list.getOnItemLongClickListener().onItemLongClick(list,null,0,0);
  assertTrue(ShadowDialog.getLatestDialog().getWindow().getDecorView().findViewWithTag("option2").performClick());
  assertEquals("News",LibraryInfo.folder("https://example.org/changed"));
  ((Prompt)ShadowDialog.getLatestDialog()).getButton(-2).performClick();
  assertEquals("News",LibraryInfo.folder("https://example.org/changed"));
  View row=list.getAdapter().getView(0,null,list);
  assertTrue(child(row,ImageButton.class).performClick());
  ShadowDialog.getLatestDialog().getWindow().getDecorView().findViewWithTag("option2").performClick();
  ((Prompt)ShadowDialog.getLatestDialog()).getButton(-1).performClick();
  assertEquals("",LibraryInfo.folder("https://example.org/changed"));
  assertEquals("https://example.net/",Transfers.prefs.getString("marks",""));
 }
 @Test public void historyAndClear(){
  Browser b=Robolectric.buildActivity(Browser.class).setup().get();
  String a="https://example.org/a",z="https://example.org/z";b.remember("marks",a);
  for(String u:new String[]{a,z,a,"about:blank"})b.web.getWebViewClient().onPageFinished(b.web,u);
  assertEquals(a+"\n"+z,Transfers.prefs.getString("history",""));
  assertFalse(LibraryInfo.date(a).isEmpty());
  b.clear();dialog("Clear").performClick();
  Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
  assertEquals("",LibraryInfo.date(a));assertFalse(Transfers.prefs.contains("history"));assertEquals(a,Transfers.prefs.getString("marks",""));
 }
 @Test public void autofillPolicy(){
  Browser b=Robolectric.buildActivity(Browser.class).setup().get();
  assertEquals(View.IMPORTANT_FOR_AUTOFILL_YES,b.web.getImportantForAutofill());
  SettingsPanel settings=new SettingsPanel(b,false);View fill=settings.body.findViewWithTag("fill");
  fill.performClick();assertEquals(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS,b.web.getImportantForAutofill());
  assertEquals(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS,b.newTab().getImportantForAutofill());
  fill.performClick();assertEquals(View.IMPORTANT_FOR_AUTOFILL_YES,b.web.getImportantForAutofill());settings.dialog.dismiss();
  PrivateWindow p=Robolectric.buildActivity(PrivateWindow.class).setup().get();
  View root=p.getWindow().getDecorView();
  assertEquals(View.IMPORTANT_FOR_AUTOFILL_NO,child(root,EditText.class).getImportantForAutofill());
  assertEquals(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS,child(root,android.webkit.WebView.class).getImportantForAutofill());
 }
 @Test public void backWithHiddenControlsAndTabSwitch(){
  Browser b=Robolectric.buildActivity(Browser.class).setup().get();
  b.go("https://example.org/first");
  android.webkit.WebView page=b.web;
  org.robolectric.shadows.ShadowWebView driver=Shadows.shadowOf(page);
  driver.pushEntryToHistory("https://example.org/first");
  b.go("https://example.org/second");
  driver.pushEntryToHistory("https://example.org/second");
  b.select(b.newTab());b.select(page);
  assertSame(page,b.web);assertTrue(page.canGoBack());
  Transfers.prefs.edit().putBoolean("reduce",true).apply();
  b.toolbar(false);assertEquals(View.GONE,b.nav.getVisibility());
  b.onBackPressed();assertEquals(1,driver.getGoBackInvocations());
  assertEquals(View.VISIBLE,b.nav.getVisibility());
  assertEquals(android.webkit.WebSettings.LOAD_DEFAULT,page.getSettings().getCacheMode());
 }
 void seedSession(String tabs,long age){
  Transfers.prefs=org.robolectric.RuntimeEnvironment.getApplication().getSharedPreferences("nodi",0);
  Transfers.prefs.edit().clear().putBoolean("reduce",true).putString("tabs",tabs)
   .putLong("tabsSavedAt",System.currentTimeMillis()-age).apply();
 }
 @Test public void sessionWindows(){
  seedSession("[]",0);assertEquals(3,TabSession.choice());
  long now=1700000000000L;
  for(int i=0;i<5;i++){
   long expiry=now+TabSession.HOURS[i]*3600000L;
   assertTrue(TabSession.eligible(i,now,expiry-1));assertFalse(TabSession.eligible(i,now,expiry));
  }
  assertTrue(TabSession.eligible(5,now,now+365L*86400000));
  assertFalse(TabSession.eligible(6,now,now));
  TabSession.set(6);assertFalse(Transfers.prefs.contains("tabs"));
  TabSession.set(2);assertEquals(2,TabSession.choice());
 }
 @Test public void restoreOnlyOnConsent(){
  seedSession("[\"\",\"https://example.org/one\",\"https://example.net/two\"]",100);
  Transfers.prefs.edit().putInt("active",2).apply();
  Browser b=Robolectric.buildActivity(Browser.class).setup().get();
  assertEquals("",b.url(b.web));assertEquals(1,b.tabs.size());
  assertNotNull(dialog("Restore previous session?"));assertNotNull(dialog("You have 2 tabs from your last session."));
  b.session.save();assertTrue(Transfers.prefs.getString("tabs","").contains("one"));
  dialog("Restore tabs").performClick();
  assertEquals(2,b.tabs.size());assertEquals("https://example.net/two",b.url(b.web));
  assertNull(b.tabs.get(0).getUrl());
 }
 @Test public void freshKeepsBookmarks(){
  seedSession("[\"https://example.org/\"]",500);
  Transfers.prefs.edit().putString("marks","saved").remove("tabsSavedAt").apply();
  Browser b=Robolectric.buildActivity(Browser.class).setup().get();
  dialog("Start fresh").performClick();
  assertEquals("",b.url(b.web));assertFalse(Transfers.prefs.contains("tabs"));assertEquals("saved",Transfers.prefs.getString("marks",""));
 }
 @Test public void expiredAndEmptySessions(){
  for(String data:new String[]{"[\"https://example.org/\"]","[\"\",\"about:blank\"]","invalid"}){
   seedSession(data,data.contains("https")?4L*86400000:0);
   Browser b=Robolectric.buildActivity(Browser.class).setup().get();
   assertEquals("",b.url(b.web));assertFalse(Transfers.prefs.contains("tabs"));
  }
 }
 @Test public void resumeDoesNotAsk(){
  seedSession("[]",0);
  org.robolectric.android.controller.ActivityController<Browser> c=Robolectric.buildActivity(Browser.class).setup();
  Browser b=c.get();b.go("https://example.org/active");c.pause().stop().restart().start().resume();
  assertEquals("https://example.org/active",b.url(b.web));
  assertTrue(ShadowDialog.getLatestDialog()==null||!ShadowDialog.getLatestDialog().isShowing());
 }
 @Test public void externalLinkAfterPrompt(){
  seedSession("[\"https://example.org/old\"]",1000);
  android.content.Intent open=new android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse("https://example.net/new"));
  Browser b=Robolectric.buildActivity(Browser.class,open).setup().get();
  assertEquals("",b.url(b.web));dialog("Restore tabs").performClick();
  assertEquals(2,b.tabs.size());assertEquals("https://example.net/new",b.url(b.web));
 }
 @Test public void restorePicker(){
  seedSession("[]",0);
  Browser b=Robolectric.buildActivity(Browser.class).setup().get();
  b.settings();((View)dialog("Tab restore window").getParent().getParent()).performClick();
  for(String label:TabSession.OPTIONS)assertNotNull(dialog(label));
  View root=ShadowDialog.getLatestDialog().getWindow().getDecorView();
  assertTrue(root.findViewWithTag("option3").isSelected());
  root.findViewWithTag("option6").performClick();assertEquals(6,TabSession.choice());
  b.go("https://example.net/");b.session.save();assertFalse(Transfers.prefs.contains("tabs"));
 }
 @Test public void restoreNavigation(){
  Browser b=Robolectric.buildActivity(Browser.class).setup().get();
  b.go("https://example.org/a");
  Shadows.shadowOf(b.web).pushEntryToHistory("https://example.org/a");
  b.go("https://example.org/b");
  Shadows.shadowOf(b.web).pushEntryToHistory("https://example.org/b");
  android.os.Bundle saved=new android.os.Bundle();b.onSaveInstanceState(saved);
  assertTrue(saved.containsKey("navigation"));
  Transfers.prefs.edit().putString("tabs","[\"https://example.org/b\"]").apply();
  Browser restored=Robolectric.buildActivity(Browser.class).create(saved).start().resume().get();
  assertTrue(restored.web.canGoBack());
  Transfers.prefs.edit().putBoolean("restore",false).apply();
  android.os.Bundle empty=new android.os.Bundle();b.onSaveInstanceState(empty);
  assertFalse(empty.containsKey("navigation"));
 }
 @Test public void mediaDetails()throws Exception{
  java.net.URL url=new java.net.URL("https://example.org/list.m3u8");
  String sample="#EXTM3U\n#EXTINF:5.5,\na.ts\n#EXTINF:4.5,\nb.ts\n#EXT-X-ENDLIST";
  MediaInfo h=new MediaInfo();h.hls(url,sample,800000,0);
  assertEquals("00:10",h.duration());assertEquals(1000000,h.bytes);assertTrue(h.approximate);
  MediaInfo ranges=new MediaInfo();
  ranges.hls(url,sample.replace("a.ts","#EXT-X-BYTERANGE:123@0\na.ts").replace("b.ts","#EXT-X-BYTERANGE:777@123\nb.ts"),0,0);
  assertEquals(900,ranges.bytes);assertFalse(ranges.approximate);
  MediaInfo live=new MediaInfo();live.hls(url,sample.replace("#EXT-X-ENDLIST",""),800000,0);
  assertEquals("Live",live.duration());assertEquals(-1,live.bytes);
  MediaInfo dash=new MediaInfo();dash.dash("<MPD mediaPresentationDuration='PT1H2M3S'><Representation width='1280' height='720' bandwidth='8000'/></MPD>");
  assertEquals("1280×720",dash.resolution);assertEquals("1:02:03",dash.duration());assertEquals(3723000,dash.bytes);assertTrue(dash.approximate);
  assertEquals("720p",MediaInfo.hint("720p.av1.mp4.m3u8"));
  assertEquals("850×480",MediaInfo.hint("850x480.mp4.m3u8"));
  assertEquals("",MediaInfo.hint("init-v1-a1.mp4"));
  MediaInfo direct=new MediaInfo();
  byte[] data=new byte[40];java.nio.ByteBuffer.wrap(data).putInt(4,0x6d766864).putInt(20,1000).putInt(24,135000);
  direct.mp4(data);assertEquals("02:15",direct.duration());
  assertEquals("Unknown duration",new MediaInfo().duration());
 }
 @Test public void expiredLinkRecovery()throws Exception{
  Browser b=Robolectric.buildActivity(Browser.class).setup().get();
  Transfers.Task old=new Transfers.Task(b,"https://example.org/old.mp4","demo.mp4","video/mp4","https://example.org/watch");
  old.status="Stopped • Missing or expired link (HTTP 410)";
  Transfers.tasks.add(old);assertTrue(b.needsLink(old));
  assertTrue(MediaLinks.initSegment("https://example.org/init-v1-a1.mp4?token=1"));
  assertFalse(MediaLinks.initSegment("https://example.org/movie.mp4"));
  for(int status:new int[]{401,403,404,410,429,451}){
   try{Transfer.validateAccess(status);fail();}catch(Playlist.Unsupported ex){assertTrue(ex.getMessage().contains("HTTP "+status));}
  }
  b.recover(old);Prompt d=(Prompt)ShadowDialog.getLatestDialog();
  assertEquals("Open source page",d.getButton(-1).getText().toString());
  d.getButton(-1).performClick();Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
  assertEquals(old.page,b.url(b.web));
  Transfers.Task newer=new Transfers.Task(b,"https://example.org/new.mp4",old.name,old.type,old.page);
  b.enqueue(newer);Prompt replace=(Prompt)ShadowDialog.getLatestDialog();
  assertEquals("Use new link",replace.getButton(-1).getText().toString());
  replace.getButton(-1).performClick();Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
  assertFalse(Transfers.tasks.contains(old));assertTrue(Transfers.tasks.contains(newer));
 }
 @Test public void hlsPickerFormats(){
  Browser b=Robolectric.buildActivity(Browser.class).setup().get();
  Transfers.prefs.edit().putInt("hls_choice",0).apply();
  for(int i:new int[]{2,1}){
   b.offer("https://example.org/video.m3u8",null,"video/unknown",100,"River");
   Dialog picker=ShadowDialog.getLatestDialog();
   assertTrue(picker.getWindow().getDecorView().findViewWithTag("hls"+i).performClick());
   assertFalse(picker.isShowing());
   Dialog save=ShadowDialog.getLatestDialog();
   assertNotNull(dialog(i==2?"TS":"ZIP"));
   assertTrue(child(save.getWindow().getDecorView(),EditText.class).getText().toString().endsWith(i==2?".ts":".zip"));
   dialog("Cancel").performClick();
  }
  assertTrue(Transfers.tasks.isEmpty());
  SettingsPanel panel=new SettingsPanel(b,true);
  ((View)dialog("Ask every time").getParent()).performClick();
  ShadowDialog.getLatestDialog().getWindow().getDecorView().findViewWithTag("hls1").performClick();
  assertEquals(1,Transfers.prefs.getInt("hls_choice",0));panel.dialog.dismiss();
  b.offer("https://example.org/video.m3u8",null,"video/unknown",100,"River");assertNotNull(dialog("ZIP"));
 }
 @Test @Config(qualifiers="bn-rBD-w320dp-h640dp-mdpi") public void hlsBengali(){
  Browser b=Robolectric.buildActivity(Browser.class).setup().get();
  HlsPicker picker=new HlsPicker(b,1,i->{});
  assertNotNull(dialog("একটি ভিডিও ফাইল"));assertTrue(picker.list.findViewWithTag("hls1").isSelected());
  assertNotNull(picker.list.findViewWithTag("hls0"));picker.dialog.dismiss();
 }
 View byDesc(View v,String desc){
  if(desc.equals(String.valueOf(v.getContentDescription())))return v;
  if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++){
   View hit=byDesc(((ViewGroup)v).getChildAt(i),desc);if(hit!=null)return hit;
  }
  return null;
 }
 @Test public void homeForwardAndClearSelection(){
  Browser b=Robolectric.buildActivity(Browser.class).setup().get();
  b.go("https://example.org/test");
  b.bar.requestFocus();b.bar.selectAll();
  View clear=byDesc(b.top,"Clear address");
  assertEquals(View.VISIBLE,clear.getVisibility());
  b.bar.setSelection(0);assertEquals(View.GONE,clear.getVisibility());
  b.bar.selectAll();clear.performClick();assertEquals("",b.bar.getText().toString());
  b.root.requestFocus();b.onBackPressed();
  assertTrue(b.homeOverlay.contains(b.web));assertFalse(b.isFinishing());
  byDesc(b.nav,"Forward").performClick();
  assertEquals(b.frame,b.web.getParent());assertFalse(b.homeOverlay.contains(b.web));
  b.onBackPressed();b.onBackPressed();assertFalse(b.isFinishing());
  assertTrue(ShadowDialog.getLatestDialog() instanceof Prompt);
  Prompt exit=(Prompt)ShadowDialog.getLatestDialog();
  assertTrue(exit.isShowing());
  exit.getButton(android.content.DialogInterface.BUTTON_NEGATIVE).performClick();
  assertFalse(b.isFinishing());
 }
 @Test public void menusCloseAndPanelsTransitionCleanly(){
  Browser b=Robolectric.buildActivity(Browser.class).setup().get();
  // 1) Tools -> Settings replaces active full panel without stacking
  ToolsPanel tools=new ToolsPanel(b);
  assertTrue(tools.dialog.isShowing());
  SettingsPanel settings=new SettingsPanel(b,false);
  assertFalse(tools.dialog.isShowing());
  assertTrue(settings.dialog.isShowing());
  TabPanel tabs=new TabPanel(b);
  assertFalse(settings.dialog.isShowing());
  assertTrue(tabs.dialog.isShowing());
  assertNotNull(byDesc(tabs.dialog.getWindow().getDecorView(),"Back"));
  byDesc(tabs.dialog.getWindow().getDecorView(),"Back").performClick();
  assertFalse(tabs.dialog.isShowing());

  // 2) Downloads, Bookmarks, and Notes all have explicit working Close buttons
  b.downloads();
  assertTrue(b.library.isShowing());
  View closeDl=byDesc(b.library.getWindow().getDecorView(),"Close");
  assertNotNull(closeDl);
  closeDl.performClick();
  assertFalse(b.library.isShowing());

  b.remember("marks","https://example.org/item");
  b.links("marks");
  Dialog bm=ShadowDialog.getLatestDialog();
  assertTrue(bm.isShowing());
  assertNotNull(byDesc(bm.getWindow().getDecorView(),"Close"));
  byDesc(bm.getWindow().getDecorView(),"Close").performClick();
  assertFalse(bm.isShowing());

  b.extras.notes();
  Dialog notes=ShadowDialog.getLatestDialog();
  assertTrue(notes.isShowing());
  assertNotNull(byDesc(notes.getWindow().getDecorView(),"Close"));
  byDesc(notes.getWindow().getDecorView(),"Close").performClick();
  assertFalse(notes.isShowing());

  assertEquals("client",CloudAccount.googleOptions("client").getString(CloudAccount.GOOGLE+"siwg.BUNDLE_KEY_SERVER_CLIENT_ID"));
  try{
   org.json.JSONObject request=CloudAccount.googleRequest("a+b&c");
   assertEquals("id_token=a%2Bb%26c&providerId=google.com",request.getString("postBody"));
   assertFalse(request.has("sessionId"));
  }catch(org.json.JSONException e){throw new AssertionError(e);}
 }
}
