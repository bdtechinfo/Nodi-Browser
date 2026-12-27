package io.nodi.browser;
import android.app.Dialog;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.net.Uri;
import android.text.InputType;
import android.view.*;
import android.credentials.*;
import android.os.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.lang.ref.WeakReference;
import java.net.*;
import java.text.DateFormat;
import java.util.*;
import java.util.concurrent.*;
import static io.nodi.browser.Transfers.prefs;

/** Firebase email account and owner-only cloud backup/restore. */
final class CloudAccount {
 static final String DB="https://nodi-browser-default-rtdb.asia-southeast1.firebasedatabase.app/backups/";
 static final String PRIVACY_URL="https://www.jaberit.com/p/privacy-policy-complete-user-guide-nodi.html";
 static final String AUTH="https://identitytoolkit.googleapis.com/v1/accounts:";
 static final String TOKEN="https://securetoken.googleapis.com/v1/token";
 static final int MAX_BACKUP_CHARS=1900000;
 static final ExecutorService worker=Executors.newSingleThreadExecutor();


 static SharedPreferences store(Context c){return c.getSharedPreferences("cloud_account",0);}
 static boolean signedIn(Context c){
  SharedPreferences s=store(c);
  return !s.getString("uid","").isEmpty()&&!s.getString("refreshToken","").isEmpty();
 }
 static String email(Context c){return store(c).getString("email","");}
 static String lastBackupText(Context c){
  long t=store(c).getLong("lastBackup",0);
  return t==0?"No cloud backup yet":"Last backup · "+DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT).format(new Date(t));
 }
 static String apiKey(Context c){
  int id=c.getResources().getIdentifier("firebase_client_key","string",c.getPackageName());
  if(id==0)return "";
  String key=c.getString(id);
  return key==null?"":key.trim();
 }

 static void open(Browser b,Runnable onChanged){
  if(apiKey(b).isEmpty()){b.toast("Cloud account is not configured in this build");return;}
  if(signedIn(b))showAccount(b,onChanged);
  else showAuth(b,false,onChanged);
 }

 static void showAuth(Browser b,boolean register,Runnable onChanged){
  LinearLayout form=b.box(false);
  EditText emailInput=b.input("Email address");
  emailInput.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
  EditText passInput=b.input("Password (min 6 characters)");
  passInput.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
  b.line(form,emailInput);
  b.line(form,passInput);
  Button googleBtn=b.btn(UiText.local(b,register?"Sign up with Google":"Continue with Google"),()->{});
  googleBtn.setBackground(b.control(0xff394944,13));
  googleBtn.setTextColor(b.blue);
  if(Build.VERSION.SDK_INT>=34)b.line(form,googleBtn);
  TextView note=b.label("You stay signed in until you tap Sign out. Private browsing tabs are never backed up.",12,b.muted);
  b.line(form,note);
  Button policyBtn=b.btn(UiText.local(b,"Privacy Policy & User Guide"),()->{});
  policyBtn.setBackground(b.control(0xff252a30,11));
  policyBtn.setTextColor(b.muted);
  b.line(form,policyBtn);

  Prompt.Builder p=new Prompt.Builder(b)
   .setTitle(register?"Create account":"Sign in")
   .setMessage(register?"Create a Nodi cloud account to store and restore your bookmarks, history, notes, and settings."
    :"Sign in to sync your bookmarks, history, notes, and settings with Firebase.")
   .setView(form)
   .setNegativeButton(register?"Sign in instead":"Create account",(d,i)->showAuth(b,!register,onChanged))
   .setPositiveButton(register?"Create account":"Sign in",(d,i)->{
    String em=emailInput.getText().toString().trim();
    String pw=passInput.getText().toString();
    if(!em.contains("@")||!em.contains(".")){b.toast("Enter a valid email address");return;}
    if(pw.length()<6){b.toast("Password must be at least 6 characters");return;}
    authenticate(b,register,em,pw,onChanged);
   });
  if(!register){
   p.setNeutralButton("Reset password",(d,i)->{
    String em=emailInput.getText().toString().trim();
    if(!em.contains("@")||!em.contains(".")){b.toast("Enter your email first to reset password");return;}
    resetPassword(b,em);
   });
  }
  Prompt dialog=p.show();
  googleBtn.setOnClickListener(v->{dialog.dismiss();startGoogleSignIn(b,onChanged);});
  policyBtn.setOnClickListener(v->{dialog.dismiss();b.openInNewTab(PRIVACY_URL);});
 }

 static final String GOOGLE="com.google.android.libraries.identity.googleid.";
 static final String GOOGLE_TYPE=GOOGLE+"TYPE_GOOGLE_ID_TOKEN_CREDENTIAL";
 static Bundle googleOptions(String clientId){
  Bundle data=new Bundle();
  data.putString(GOOGLE+"siwg.BUNDLE_KEY_SERVER_CLIENT_ID",clientId);
  data.putString(GOOGLE+"BUNDLE_KEY_GOOGLE_ID_TOKEN_SUBTYPE",GOOGLE+"TYPE_GOOGLE_ID_TOKEN_SIWG_CREDENTIAL");
  data.putBoolean(GOOGLE+"siwg.BUNDLE_KEY_AUTO_SELECT_ENABLED",true);
  return data;
 }
 static JSONObject googleRequest(String token)throws JSONException{
  return new JSONObject().put("requestUri","https://nodi-browser.firebaseapp.com/")
   .put("postBody","id_token="+Uri.encode(token)+"&providerId=google.com")
   .put("returnSecureToken",true);
 }
 static void startGoogleSignIn(Browser b,Runnable onChanged){
  if(Build.VERSION.SDK_INT<34||b.googleRequest!=null)return;
  int resource=b.getResources().getIdentifier("google_web_client_id","string",b.getPackageName());
  CredentialManager manager=b.getSystemService(CredentialManager.class);
  if(resource==0||manager==null){b.toast("Google sign-in unavailable. Use email instead.");return;}
  Bundle data=googleOptions(b.getString(resource));
  CredentialOption option=new CredentialOption.Builder(GOOGLE_TYPE,data,new Bundle(data)).build();
  GetCredentialRequest request=new GetCredentialRequest.Builder(new Bundle()).addCredentialOption(option).build();
  CancellationSignal signal=new CancellationSignal();
  b.googleRequest=signal;
  try{
   manager.getCredential(b,request,signal,b.getMainExecutor(),new OutcomeReceiver<GetCredentialResponse,GetCredentialException>(){
    public void onResult(GetCredentialResponse result){
     if(b.googleRequest!=signal||b.isDestroyed()||b.isFinishing())return;
     b.googleRequest=null;
     Credential credential=result.getCredential();
     String token=GOOGLE_TYPE.equals(credential.getType())?credential.getData().getString("idToken"):null;
     if(token==null||token.isEmpty()){b.toast("Google sign-in unavailable. Use email instead.");return;}
     completeGoogleSignIn(b,token,onChanged);
    }
    public void onError(GetCredentialException error){
     if(b.googleRequest!=signal)return;
     b.googleRequest=null;
     if(!b.isDestroyed()&&!b.isFinishing()&&!GetCredentialException.TYPE_USER_CANCELED.equals(error.getType()))
      b.toast("Google sign-in unavailable. Use email instead.");
    }
   });
  }catch(RuntimeException error){
   b.googleRequest=null;
   b.toast("Google sign-in unavailable. Use email instead.");
  }
 }
 static void completeGoogleSignIn(Browser b,String token,Runnable onChanged){
  b.toast("Completing Google sign-in…");
  final Context app=b.getApplicationContext();
  final WeakReference<Browser> ref=new WeakReference<>(b);
  final WeakReference<Runnable> cbRef=onChanged==null?null:new WeakReference<>(onChanged);
  worker.execute(()->{
   try{
    JSONObject body=googleRequest(token);
    JSONObject res=postJson(AUTH+"signInWithIdp?key="+Uri.encode(apiKey(app)),body.toString());
    saveSession(app,res.getString("localId"),res.optString("email","Google account"),
     res.getString("idToken"),res.getString("refreshToken"),res.optLong("expiresIn",3600));

    Browser ui=ref.get();
    Runnable cb=cbRef==null?null:cbRef.get();
    if(ui!=null)ui.runOnUiThread(()->{
     if(ui.isDestroyed()||ui.isFinishing())return;
     ui.toast("Signed in with Google");
     if(cb!=null)cb.run();
     showAccount(ui,cb);
    });
   }catch(Exception e){
    String msg=friendlyError(e.getMessage());
    Browser ui=ref.get();
    if(ui!=null)ui.runOnUiThread(()->{if(!ui.isDestroyed())ui.toast(msg);});
   }
  });
 }

 static void showAccount(Browser b,Runnable onChanged){
  Dialog dialog=new Dialog(b,android.R.style.Theme_Material_NoActionBar);
  LinearLayout root=b.box(false);root.setBackgroundColor(b.base);
  LinearLayout head=b.box(true);head.setPadding(b.dp(6),b.dp(4),b.dp(12),b.dp(4));
  head.addView(b.glyph("back",UiText.local(b,"Back"),dialog::dismiss));
  TextView title=b.label(UiText.local(b,"Account & Cloud"),22,b.ink);
  title.setTypeface(Typeface.create("sans-serif-medium",0));
  b.cell(head,title);root.addView(head);

  ScrollView sc=new ScrollView(b);sc.setVerticalScrollBarEnabled(false);
  LinearLayout body=b.box(false);body.setPadding(b.dp(16),0,b.dp(16),b.dp(24));
  sc.addView(body);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));

  LinearLayout profile=ListUi.section(b,body,UiText.local(b,"ACCOUNT"),b.blue);
  LinearLayout infoRow=ListUi.row(b,profile,b.blue,"shield",email(b),lastBackupText(b));
  TextView statusView=(TextView)ListUi.text(infoRow).getChildAt(1);

  LinearLayout sync=ListUi.section(b,body,UiText.local(b,"CLOUD BACKUP"),SettingsPanel.SKY);
  LinearLayout backupRow=ListUi.row(b,sync,SettingsPanel.SKY,"refresh","Back up now","Store bookmarks, history, notes & settings");
  ListUi.end(b,backupRow,"next",b.muted);
  backupRow.setOnClickListener(v->backupNow(b,()->{
   statusView.setText(lastBackupText(b));
   if(onChanged!=null)onChanged.run();
  }));

  LinearLayout restoreRow=ListUi.row(b,sync,SettingsPanel.SKY,"download","Restore from cloud","Merge cloud bookmarks, history & settings");
  ListUi.end(b,restoreRow,"next",b.muted);
  restoreRow.setOnClickListener(v->new Prompt.Builder(b)
   .setTitle("Restore from cloud?")
   .setMessage("Merge your cloud bookmarks, history, notes, and settings into this device?")
   .setNegativeButton("Cancel",null)
   .setPositiveButton("Restore",(d,i)->restoreNow(b,onChanged))
   .show());

  LinearLayout deleteRow=ListUi.row(b,sync,SettingsPanel.AMBER,"trash","Delete cloud backup","Remove stored backup from Firebase");
  ListUi.end(b,deleteRow,"next",b.muted);
  deleteRow.setOnClickListener(v->new Prompt.Builder(b)
   .setTitle("Delete cloud backup?")
   .setMessage("This removes your saved cloud backup. Data on this device will not be deleted.")
   .setNegativeButton("Cancel",null)
   .setPositiveButton("Delete",(d,i)->deleteBackup(b,()->{
    statusView.setText(lastBackupText(b));
    if(onChanged!=null)onChanged.run();
   }))
   .show());

  LinearLayout session=ListUi.section(b,body,UiText.local(b,"SESSION"),SettingsPanel.LAVENDER);
  LinearLayout privacyRow=ListUi.row(b,session,SettingsPanel.SKY,"shield","Privacy policy & user guide","Read cloud backup & privacy disclosure");
  ListUi.end(b,privacyRow,"next",b.muted);
  privacyRow.setOnClickListener(v->{dialog.dismiss();b.openInNewTab(PRIVACY_URL);});
  LinearLayout signOutRow=ListUi.row(b,session,SettingsPanel.LAVENDER,"close","Sign out","Keep local browser data on this device");
  ListUi.end(b,signOutRow,"next",b.muted);
  signOutRow.setOnClickListener(v->{
   store(b).edit().clear().apply();
   b.toast("Signed out");
   dialog.dismiss();
   if(onChanged!=null)onChanged.run();
  });

  dialog.setContentView(root);
  Window w=dialog.getWindow();w.setStatusBarColor(b.base);w.setNavigationBarColor(b.base);
  w.setWindowAnimations(b.panelAnimStyle());
  b.registerDialog(dialog);
  dialog.show();w.setLayout(-1,-1);
 }

 static void authenticate(Browser b,boolean register,String email,String password,Runnable onChanged){
  b.toast(register?"Creating account…":"Signing in…");
  worker.execute(()->{
   try{
    JSONObject body=new JSONObject()
     .put("email",email).put("password",password).put("returnSecureToken",true);
    JSONObject res=postJson(AUTH+(register?"signUp":"signInWithPassword")+"?key="+Uri.encode(apiKey(b)),body.toString());
    saveSession(b,res.getString("localId"),res.optString("email",email),
     res.getString("idToken"),res.getString("refreshToken"),res.optLong("expiresIn",3600));
    b.runOnUiThread(()->{
     if(b.isDestroyed()||b.isFinishing())return;
     b.toast(register?"Account created":"Signed in");
     if(onChanged!=null)onChanged.run();
     showAccount(b,onChanged);
    });
   }catch(Exception e){
    String msg=friendlyError(e.getMessage());
    b.runOnUiThread(()->{if(!b.isDestroyed())b.toast(msg);});
   }
  });
 }

 static void resetPassword(Browser b,String email){
  b.toast("Sending reset email…");
  worker.execute(()->{
   try{
    JSONObject body=new JSONObject().put("requestType","PASSWORD_RESET").put("email",email);
    postJson(AUTH+"sendOobCode?key="+Uri.encode(apiKey(b)),body.toString());
    b.runOnUiThread(()->{if(!b.isDestroyed())b.toast("Password reset email sent");});
   }catch(Exception e){
    String msg=friendlyError(e.getMessage());
    b.runOnUiThread(()->{if(!b.isDestroyed())b.toast(msg);});
   }
  });
 }

 static void backupNow(Browser b,Runnable onDone){
  b.toast("Backing up to cloud…");
  worker.execute(()->{
   try{
    String token=validToken(b);
    String uid=store(b).getString("uid","");
    if(uid.isEmpty())throw new IOException("SIGN_IN_REQUIRED");
    String snapshot=buildSnapshot(b);
    String quoted=JSONObject.quote(snapshot);
    if(snapshot.length()>MAX_BACKUP_CHARS||quoted.getBytes("UTF-8").length>2000000)throw new IOException("Backup is too large");
    request(DB+Uri.encode(uid)+".json?auth="+Uri.encode(token),"PUT",quoted,"application/json");
    store(b).edit().putLong("lastBackup",System.currentTimeMillis()).apply();
    b.runOnUiThread(()->{
     if(b.isDestroyed()||b.isFinishing())return;
     b.toast("Cloud backup complete");
     if(onDone!=null)onDone.run();
    });
   }catch(Exception e){
    String msg=friendlyError(e.getMessage());
    b.runOnUiThread(()->{if(!b.isDestroyed()&&!b.isFinishing())b.toast(msg);});
   }
  });
 }

 static void restoreNow(Browser b,Runnable onDone){
  b.toast("Restoring from cloud…");
  worker.execute(()->{
   try{
    String token=validToken(b);
    String uid=store(b).getString("uid","");
    if(uid.isEmpty())throw new IOException("SIGN_IN_REQUIRED");
    String raw=request(DB+Uri.encode(uid)+".json?auth="+Uri.encode(token),"GET",null,null).trim();
    if(raw.isEmpty()||"null".equals(raw)){
     b.runOnUiThread(()->{if(!b.isDestroyed()&&!b.isFinishing())b.toast("No cloud backup found");});
     return;
    }
    String jsonText=new JSONArray("["+raw+"]").getString(0);
    String summary=applySnapshot(b,jsonText);
    b.runOnUiThread(()->{
     if(b.isDestroyed()||b.isFinishing())return;
     UpdateJob.schedule(b);
     b.toolbar(true);
     boolean fillOn=prefs.getBoolean("fill",true);
     boolean fastBackOn=prefs.getBoolean("fastBack",true);
     for(android.webkit.WebView tab:b.tabs){
      tab.setImportantForAutofill(fillOn?View.IMPORTANT_FOR_AUTOFILL_YES:View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
      PageCache.configure(tab.getSettings(),fastBackOn);
      tab.getSettings().setTextZoom(prefs.getInt("zoom",100));
      tab.getSettings().setLoadsImagesAutomatically(prefs.getBoolean("images",true));
      ((FilteredClient)tab.getWebViewClient()).enabled=prefs.getBoolean("block",true);
      if(b.safe(tab.getUrl()))tab.evaluateJavascript(b.modeScript(),null);
     }
     if(b.web!=null&&b.url(b.web).isEmpty())b.select(b.web);
     b.toast(summary);
     if(onDone!=null)onDone.run();
    });
   }catch(Exception e){
    String msg=friendlyError(e.getMessage());
    b.runOnUiThread(()->{if(!b.isDestroyed()&&!b.isFinishing())b.toast(msg);});
   }
  });
 }

 static void deleteBackup(Browser b,Runnable onDone){
  b.toast("Deleting cloud backup…");
  worker.execute(()->{
   try{
    String token=validToken(b);
    String uid=store(b).getString("uid","");
    if(uid.isEmpty())throw new IOException("SIGN_IN_REQUIRED");
    request(DB+Uri.encode(uid)+".json?auth="+Uri.encode(token),"DELETE",null,null);
    store(b).edit().remove("lastBackup").apply();
    b.runOnUiThread(()->{
     if(b.isDestroyed()||b.isFinishing())return;
     b.toast("Cloud backup deleted");
     if(onDone!=null)onDone.run();
    });
   }catch(Exception e){
    String msg=friendlyError(e.getMessage());
    b.runOnUiThread(()->{if(!b.isDestroyed()&&!b.isFinishing())b.toast(msg);});
   }
  });
 }

 static String buildSnapshot(Browser b)throws Exception{
  JSONObject root=new JSONObject();
  root.put("v",1);
  root.put("savedAt",System.currentTimeMillis());

  JSONArray marks=new JSONArray();
  for(String u:prefs.getString("marks","").split("\n"))if(b.safe(u)&&!MediaLinks.transientUrl(u)){
   marks.put(new JSONObject().put("url",u).put("name",LibraryInfo.name(u)).put("folder",LibraryInfo.folder(u)));
  }
  root.put("marks",marks);

  JSONArray history=new JSONArray();
  for(String u:prefs.getString("history","").split("\n"))if(b.safe(u)&&!MediaLinks.transientUrl(u)){
   history.put(new JSONObject().put("url",u).put("visit",prefs.getLong("visit:"+u,0)));
  }
  root.put("history",history);

  JSONArray closed=new JSONArray();
  for(String u:prefs.getString("closed","").split("\n"))if(b.safe(u)&&!MediaLinks.transientUrl(u))closed.put(u);
  root.put("closed",closed);

  JSONArray later=new JSONArray();
  for(String u:prefs.getString("later","").split("\n"))
   if(b.safe(u)&&!MediaLinks.transientUrl(u))later.put(u);
  root.put("later",later);
  root.put("note",prefs.getString("note",""));
  JSONArray shortcuts=new JSONArray();
  for(RecentSites.Site s:RecentSites.saved()){
   if(b.safe(s.url)&&!MediaLinks.transientUrl(s.url))
    shortcuts.put(new JSONObject().put("url",s.url).put("name",s.name).put("pin",s.pin));
  }
  root.put("homeShortcuts",shortcuts);

  JSONObject settings=new JSONObject();
  String[] boolKeys={"fastBack","images","reduce","autobar","saveHistory","block","blockAggressive","blockPopups","vpnOnly","fill","notify","reconnect","wifi","charging","updates"};
  for(String k:boolKeys)if(prefs.contains(k))settings.put(k,prefs.getBoolean(k,true));
  String[] intKeys={"engine","theme","zoom","player_mode","hls_choice","limit","speedKB"};
  for(String k:intKeys)if(prefs.contains(k))settings.put(k,prefs.getInt(k,0));
  if(prefs.contains("folder"))settings.put("folder",prefs.getString("folder","Nodi"));
  root.put("settings",settings);
  return root.toString();
 }

 static String applySnapshot(Browser b,String jsonText)throws Exception{
  JSONObject root=new JSONObject(jsonText);
  SharedPreferences.Editor edit=prefs.edit();

  LinkedHashSet<String> marks=new LinkedHashSet<>();
  for(String u:prefs.getString("marks","").split("\n"))if(b.safe(u)&&!MediaLinks.transientUrl(u))marks.add(u);
  int addedMarks=0;
  JSONArray cloudMarks=root.optJSONArray("marks");
  if(cloudMarks!=null){
   for(int i=0;i<cloudMarks.length()&&marks.size()<300;i++){
    JSONObject e=cloudMarks.optJSONObject(i);
    if(e==null)continue;
    String u=e.optString("url");
    if(u.length()<8192&&!MediaLinks.transientUrl(u)&&b.safe(u)&&!u.contains("\n")&&!u.contains("\r")){
     boolean isNew=marks.add(u);
     if(isNew)addedMarks++;
     String cName=e.optString("name"),cFolder=e.optString("folder");
     if(isNew||(LibraryInfo.name(u).isEmpty()&&LibraryInfo.folder(u).isEmpty()&&(!cName.isEmpty()||!cFolder.isEmpty())))
      LibraryInfo.store(edit,u,cName,cFolder);
    }
   }
  }
  edit.putString("marks",String.join("\n",marks));

  LinkedHashSet<String> history=new LinkedHashSet<>();
  for(String u:prefs.getString("history","").split("\n"))if(b.safe(u)&&!MediaLinks.transientUrl(u))history.add(u);
  int addedHistory=0;
  JSONArray cloudHistory=root.optJSONArray("history");
  if(cloudHistory!=null){
   for(int i=0;i<cloudHistory.length()&&history.size()<500;i++){
    JSONObject e=cloudHistory.optJSONObject(i);
    if(e==null)continue;
    String u=e.optString("url");
    if(u.length()<8192&&!MediaLinks.transientUrl(u)&&b.safe(u)&&!u.contains("\n")&&!u.contains("\r")){
     if(history.add(u))addedHistory++;
     long v=e.optLong("visit",0);
     if(v>prefs.getLong("visit:"+u,0))edit.putLong("visit:"+u,v);
    }
   }
  }
  edit.putString("history",String.join("\n",history));

  LinkedHashSet<String> closed=new LinkedHashSet<>();
  for(String u:prefs.getString("closed","").split("\n"))if(b.safe(u)&&!MediaLinks.transientUrl(u))closed.add(u);
  JSONArray cloudClosed=root.optJSONArray("closed");
  if(cloudClosed!=null){
   for(int i=0;i<cloudClosed.length()&&closed.size()<50;i++){
    String u=cloudClosed.optString(i);
    if(u.length()<8192&&!MediaLinks.transientUrl(u)&&b.safe(u)&&!u.contains("\n")&&!u.contains("\r"))closed.add(u);
   }
  }
  edit.putString("closed",String.join("\n",closed));

  JSONArray cloudLater=root.optJSONArray("later");
  if(cloudLater!=null){
   LinkedHashSet<String> later=new LinkedHashSet<>();
   for(String u:prefs.getString("later","").split("\n"))if(b.safe(u))later.add(u);
   for(int i=0;i<cloudLater.length()&&later.size()<300;i++){
    String url=cloudLater.optString(i);
    if(url.length()<8192&&b.safe(url)&&!MediaLinks.transientUrl(url))later.add(url);
   }
   edit.putString("later",String.join("\n",later));
  }
  String note=root.optString("note","");
  if(!note.isEmpty()&&prefs.getString("note","").isEmpty())edit.putString("note",note);
  JSONArray cloudShortcuts=root.optJSONArray("homeShortcuts");
  if(cloudShortcuts!=null){
   Map<String,RecentSites.Site> mergedShortcuts=new LinkedHashMap<>();
   for(RecentSites.Site s:RecentSites.saved())mergedShortcuts.put(s.url,s);
   for(int i=0;i<cloudShortcuts.length()&&mergedShortcuts.size()<40;i++){
    JSONObject o=cloudShortcuts.optJSONObject(i);
    if(o==null)continue;
    String u=o.optString("url"),n=o.optString("name").trim();
    if(!n.isEmpty()&&u.length()<2048&&RecentSites.parse(u)!=null&&!MediaLinks.transientUrl(u)&&!mergedShortcuts.containsKey(u))
     mergedShortcuts.put(u,new RecentSites.Site(u,n,o.optBoolean("pin")));
   }
   JSONArray outShortcuts=new JSONArray();
   for(RecentSites.Site s:mergedShortcuts.values())
    outShortcuts.put(new JSONObject().put("url",s.url).put("name",s.name).put("pin",s.pin));
   edit.putString(RecentSites.KEY,outShortcuts.toString());
  }

  JSONObject settings=root.optJSONObject("settings");
  if(settings!=null){
   String[] boolKeys={"fastBack","images","reduce","autobar","saveHistory","block","blockAggressive","blockPopups","vpnOnly","fill","notify","reconnect","wifi","charging","updates"};
   for(String k:boolKeys)if(settings.has(k))edit.putBoolean(k,settings.optBoolean(k));
   String[] intKeys={"engine","theme","zoom","player_mode","hls_choice","limit","speedKB"};
   int[][] allowed={{0,1,2},{0,1,2,3,4,5},{85,100,115,130},{0,1,2},{0,1,2},{1,2,3,4,5},{0,128,256,512,1024,2048,4096}};
   for(int i=0;i<intKeys.length;i++){
    int value=settings.optInt(intKeys[i],-1);
    for(int candidate:allowed[i])if(candidate==value)edit.putInt(intKeys[i],value);
   }
   if(settings.has("folder")){
    String f=settings.optString("folder","Nodi");
    if(Arrays.asList("Nodi","Nodi/Media","Nodi/Work").contains(f))edit.putString("folder",f);
   }
  }
  edit.apply();
  return "Restored "+addedMarks+" bookmarks, "+addedHistory+" history items";
 }

 static void saveSession(Context c,String uid,String email,String idToken,String refreshToken,long expiresIn){
  long exp=System.currentTimeMillis()+Math.max(60,expiresIn-60)*1000L;
  store(c).edit().putString("uid",uid).putString("email",email)
   .putString("idToken",idToken).putString("refreshToken",refreshToken).putLong("expiresAt",exp).apply();
 }

 static String validToken(Context c)throws Exception{
  SharedPreferences s=store(c);
  String token=s.getString("idToken","");
  long exp=s.getLong("expiresAt",0);
  if(!token.isEmpty()&&System.currentTimeMillis()<exp)return token;
  String refresh=s.getString("refreshToken","");
  if(refresh.isEmpty())throw new IOException("SIGN_IN_REQUIRED");
  String form="grant_type=refresh_token&refresh_token="+URLEncoder.encode(refresh,"UTF-8");
  JSONObject res=new JSONObject(request(TOKEN+"?key="+Uri.encode(apiKey(c)),"POST",form,"application/x-www-form-urlencoded"));
  String nextToken=res.getString("id_token");
  String nextRefresh=res.optString("refresh_token",refresh);
  long nextExp=res.optLong("expires_in",3600);
  saveSession(c,res.optString("user_id",s.getString("uid","")),s.getString("email",""),nextToken,nextRefresh,nextExp);
  return nextToken;
 }

 static JSONObject postJson(String url,String json)throws Exception{
  return new JSONObject(request(url,"POST",json,"application/json"));
 }

 static String request(String url,String method,String body,String contentType)throws Exception{
  HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
  c.setConnectTimeout(10000);c.setReadTimeout(20000);c.setRequestMethod(method);
  c.setRequestProperty("User-Agent","NodiBrowser-Android");
  if(contentType!=null)c.setRequestProperty("Content-Type",contentType);
  try{
   if(body!=null){
    c.setDoOutput(true);
    byte[] bytes=body.getBytes("UTF-8");
    c.setFixedLengthStreamingMode(bytes.length);
    try(OutputStream out=c.getOutputStream()){out.write(bytes);}
   }
   int code=c.getResponseCode();
   InputStream stream=code>=200&&code<300?c.getInputStream():c.getErrorStream();
   String text=stream==null?"":readAll(stream,2200000);
   if(code<200||code>=300){
    String err="HTTP_"+code;
    try{err=new JSONObject(text).getJSONObject("error").optString("message",err);}catch(Exception ignored){}
    throw new IOException(err);
   }
   return text;
  }finally{c.disconnect();}
 }

 static String readAll(InputStream in,int cap)throws IOException{
  try(InputStream s=in;ByteArrayOutputStream out=new ByteArrayOutputStream()){
   byte[] buf=new byte[8192];
   for(int n;(n=s.read(buf))!=-1;){
    if(out.size()+n>cap)throw new IOException("RESPONSE_TOO_LARGE");
    out.write(buf,0,n);
   }
   return out.toString("UTF-8");
  }
 }

 static String friendlyError(String code){
  if(code==null)return "Cloud request failed. Check your connection.";
  if(code.contains("EMAIL_EXISTS"))return "An account with this email already exists";
  if(code.contains("INVALID_LOGIN_CREDENTIALS")||code.contains("INVALID_PASSWORD")||code.contains("EMAIL_NOT_FOUND"))return "Invalid email or password";
  if(code.contains("WEAK_PASSWORD"))return "Password is too weak (use at least 6 characters)";
  if(code.contains("INVALID_EMAIL"))return "Invalid email address";
  if(code.contains("TOO_MANY_ATTEMPTS"))return "Too many attempts. Try again later.";
  if(code.contains("SIGN_IN_REQUIRED"))return "Please sign in again";
  return "Cloud request failed. Check your connection.";
 }
}
