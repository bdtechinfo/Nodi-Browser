package io.nodi.browser;
import org.json.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34)
public class UpdateSelectionTest {
 static JSONObject release(String tag,boolean apk)throws Exception{
  JSONObject r=new JSONObject().put("tag_name",tag).put("draft",false).put("prerelease",false);
  JSONArray a=new JSONArray();
  if(apk){
   String n="Nodi-Browser-"+UpdateJob.apkVersion(tag)+".apk";
   JSONObject item=new JSONObject().put("name",n).put("size",123);
   item.put("browser_download_url","https://github.com/bdtechinfo/Nodi-Browser/releases/download/"+tag+"/"+n);
   item.put("digest","sha256:"+String.format("%064d",0));
   a.put(item);
  }
  return r.put("assets",a);
 }
 @Test public void independentTags()throws Exception{
  JSONObject apk=release("android-v0.38",true);
  JSONObject candidate=UpdateJob.select(new JSONArray().put(apk).put(release("windows-v0.44",true)).put(release("firefox-v0.55",true)),"0.37",null);
  assertEquals("0.38",UpdateJob.parse(candidate,"0.37").version);
  assertTrue(UpdateJob.parse(candidate,"0.37").url.contains("/android-v0.38/"));
 }
 @Test public void preferAndroidTagForEqualVersion()throws Exception{
  JSONObject android=release("android-v0.40",true);
  JSONObject legacy=release("v0.40",true);
  assertSame(android,UpdateJob.select(new JSONArray().put(legacy).put(android),"0.37",null));
  assertSame(android,UpdateJob.select(new JSONArray().put(android).put(legacy),"0.37",null));
 }
 @Test public void choosesApkAcrossPages() throws Exception {
  JSONArray first=new JSONArray().put(release("v0.35",false)).put(release("v0.34",true)).put(release("v0.30",true));
  JSONObject best=UpdateJob.select(first,"0.27",null);
  assertEquals("v0.34",best.getString("tag_name"));
  assertNotNull(UpdateJob.parse(best,"0.27"));
  JSONArray second=new JSONArray().put(release("v0.33",true)).put(release("v0.36",true).put("draft",true)).put(release("v0.37",true).put("prerelease",true));
  best=UpdateJob.select(second,"0.27",best);
  assertEquals("v0.34",best.getString("tag_name"));
  best=UpdateJob.select(new JSONArray().put(release("v0.38",true)),"0.27",best);
  assertEquals("v0.38",best.getString("tag_name"));
 }
 @Test public void noDowngradeOrOtherPlatform() throws Exception {
  JSONArray list=new JSONArray().put(release("v0.35",false)).put(release("v0.27",true)).put(release("v0.26",true)).put(release("vbad",true));
  assertNull(UpdateJob.select(list,"0.27",null));
 }
 @Test public void invalidNewestIsNotSilentlySkipped() throws Exception {
  JSONObject bad=release("v0.36",true);
  bad.getJSONArray("assets").getJSONObject(0).put("digest","bad");
  JSONObject best=UpdateJob.select(new JSONArray().put(release("v0.34",true)).put(bad),"0.27",null);
  assertEquals("v0.36",best.getString("tag_name"));
  try { UpdateJob.parse(best,"0.27"); fail("invalid digest accepted"); } catch(java.io.IOException expected) {}
 }
 @Test public void latestPageLoopAndFivePageCap() throws Exception {
  JSONArray p1=new JSONArray();
  for(int i=0;i<100;i++) p1.put(release("v0.10",false));
  JSONArray p2=new JSONArray().put(release("v0.39",true));
  UpdateJob.Release found=UpdateJob.latest("0.37",(url,cap)->url.endsWith("page=1")?p1.toString():p2.toString());
  assertNotNull(found);
  assertEquals("0.39",found.version);
  try {
   UpdateJob.latest("0.37",(url,cap)->p1.toString());
   fail("5-page cap not enforced");
  } catch(java.io.IOException expected) {}
 }
 @Test public void fetchStreamEnforcesSizeAndDigest() throws Exception {
  byte[] payload="nodi-test-apk-bytes".getBytes("UTF-8");
  java.security.MessageDigest md=java.security.MessageDigest.getInstance("SHA-256");
  StringBuilder hex=new StringBuilder("sha256:");
  for(byte b:md.digest(payload)) hex.append(String.format(java.util.Locale.ROOT,"%02x",b&255));
  UpdateJob.Release r=new UpdateJob.Release();
  r.version="0.39"; r.size=payload.length; r.sha=hex.toString();
  java.io.File out=java.io.File.createTempFile("nodi-fetch",".apk");
  try {
   UpdateJob.fetchStream(r,new java.io.ByteArrayInputStream(payload),out);
   assertEquals(payload.length,out.length());
   // truncated
   try {
    UpdateJob.fetchStream(r,new java.io.ByteArrayInputStream(java.util.Arrays.copyOf(payload,payload.length-1)),out);
    fail("truncated accepted");
   } catch(java.io.IOException expected) {}
   // tampered same length
   byte[] tampered=payload.clone(); tampered[0]^=1;
   try {
    UpdateJob.fetchStream(r,new java.io.ByteArrayInputStream(tampered),out);
    fail("tampered accepted");
   } catch(java.io.IOException expected) {}
   // oversized
   byte[] bigger=java.util.Arrays.copyOf(payload,payload.length+1);
   try {
    UpdateJob.fetchStream(r,new java.io.ByteArrayInputStream(bigger),out);
    fail("oversized accepted");
   } catch(java.io.IOException expected) {}
  } finally { out.delete(); }
 }
 @Test public void staleReadyApkPurgedAutomatically() throws Exception {
  android.content.Context ctx=org.robolectric.RuntimeEnvironment.getApplication();
  java.io.File apk=UpdateFile.apk(ctx);
  apk.getParentFile().mkdirs();
  java.nio.file.Files.write(apk.toPath(),"stale-0.27".getBytes("UTF-8"));
  UpdateJob.state(ctx).edit().putString("ready","0.27").apply();
  assertEquals("",UpdateJob.readyVersion(ctx));
  assertFalse(apk.exists());
  assertEquals("",UpdateJob.state(ctx).getString("ready",""));

  java.nio.file.Files.write(apk.toPath(),"newer-0.99".getBytes("UTF-8"));
  UpdateJob.state(ctx).edit().putString("ready","0.99").apply();
  assertEquals("0.99",UpdateJob.readyVersion(ctx));
  assertTrue(apk.exists());
  apk.delete();
  UpdateJob.state(ctx).edit().clear().apply();
 }
}
