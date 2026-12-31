package io.nodi.browser;
import android.app.Dialog;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.text.InputType;
import android.text.TextUtils;
import android.text.method.HideReturnsTransformationMethod;
import android.text.method.PasswordTransformationMethod;
import android.view.*;
import android.webkit.*;
import android.credentials.*;
import android.os.*;
import android.widget.*;
import androidx.webkit.WebSettingsCompat;
import androidx.webkit.WebViewFeature;
import org.json.*;
import java.io.*;
import java.lang.ref.WeakReference;
import java.net.*;
import java.text.DateFormat;
import java.util.*;
import java.util.concurrent.*;
import static io.nodi.browser.Transfers.prefs;

/** Firebase email & Google account authentication and owner-only cloud backup/restore. */
final class CloudAccount {
 static final String DB="https://nodi-browser-default-rtdb.asia-southeast1.firebasedatabase.app/backups/";
 static final String PRIVACY_URL="https://www.jaberit.com/p/privacy-policy-complete-user-guide-nodi.html";
 static final String AUTH="https://identitytoolkit.googleapis.com/v1/accounts:";
 static final String TOKEN="https://securetoken.googleapis.com/v1/token";
 static final String GOOGLE_CALLBACK="https://nodi-browser.firebaseapp.com/__/auth/handler";
 static final String GOOGLE_CALLBACK_ALT="https://nodi-browser.web.app/__/auth/handler";
 static final int MAX_BACKUP_CHARS=1900000;
 static final ExecutorService worker=Executors.newSingleThreadExecutor();

 static final String GOOGLE="com.google.android.libraries.identity.googleid.";
 static final String GOOGLE_TYPE=GOOGLE+"TYPE_GOOGLE_ID_TOKEN_CREDENTIAL";
 static final String GOOGLE_SIWG_TYPE=GOOGLE+"TYPE_GOOGLE_ID_TOKEN_SIWG_CREDENTIAL";
 static final String BUNDLE_ID_TOKEN=GOOGLE+"BUNDLE_KEY_ID_TOKEN";
 static final String BUNDLE_USER_ID=GOOGLE+"BUNDLE_KEY_ID";
 static final String BUNDLE_DISPLAY_NAME=GOOGLE+"BUNDLE_KEY_DISPLAY_NAME";

 interface AuthUiFeedback {
  void onBusy(boolean busy,String statusText);
  void onError(String message);
  void onSuccess();
 }

 static SharedPreferences store(Context c){return c.getSharedPreferences("cloud_account",0);}
 static boolean signedIn(Context c){
  SharedPreferences s=store(c);
  return !s.getString("uid","").isEmpty()&&!s.getString("refreshToken","").isEmpty();
 }
 static String email(Context c){return store(c).getString("email","");}
 static String provider(Context c){return store(c).getString("provider","password");}
 static String displayName(Context c){return store(c).getString("displayName","");}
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

 private static Drawable interactiveButtonBg(Browser b,int topCol,int botCol,int hoverTop,int hoverBot,int strokeCol,int radiusDp,int rippleCol){
  if(b.light&&android.graphics.Color.luminance(topCol)<.3f)return b.control(0xffe0efec,radiusDp);
  GradientDrawable idle=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{topCol,botCol});
  idle.setCornerRadius(b.dp(radiusDp));
  if(strokeCol!=0)idle.setStroke(Math.max(1,b.dp(1)),strokeCol);

  GradientDrawable active=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{hoverTop,hoverBot});
  active.setCornerRadius(b.dp(radiusDp));
  if(strokeCol!=0)active.setStroke(Math.max(1,b.dp(1)),(strokeCol&0x00ffffff)|0xbd000000);

  GradientDrawable focused=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{hoverTop,hoverBot});
  focused.setCornerRadius(b.dp(radiusDp));
  focused.setStroke(b.dp(2),0xff80f7d5);

  StateListDrawable states=new StateListDrawable();
  states.addState(new int[]{android.R.attr.state_focused},focused);
  states.addState(new int[]{android.R.attr.state_pressed},active);
  states.addState(new int[]{android.R.attr.state_hovered},active);
  states.addState(new int[]{},idle);

  GradientDrawable mask=b.bg(Color.WHITE,radiusDp);
  return new RippleDrawable(ColorStateList.valueOf(rippleCol),states,mask);
 }

 private static LinearLayout styledField(Browser b,String iconKey,EditText input,View trailing){
  LinearLayout wrap=b.box(true);
  GradientDrawable boxBg=b.bg(0xff1c242c,15);
  boxBg.setStroke(Math.max(1,b.dp(1)),0x2effffff);
  wrap.setBackground(boxBg);
  wrap.setPadding(b.dp(12),b.dp(2),b.dp(8),b.dp(2));
  wrap.setMinimumHeight(b.dp(48));

  ImageView lead=new ImageView(b);
  lead.setImageDrawable(b.icon(iconKey,17,0xff8fa3b0));
  wrap.addView(lead,b.dp(20),b.dp(20));

  input.setBackground(null);
  input.setPadding(b.dp(10),b.dp(10),b.dp(6),b.dp(10));
  input.setTextSize(14);
  input.setTextColor(b.ink);
  input.setHintTextColor(b.light?b.muted:0xff8c99a6);
  input.setOnFocusChangeListener((v,hasFocus)->{
   boxBg.setColor(b.light?b.tile:hasFocus?0xff16262f:0xff1c242c);
   boxBg.setStroke(Math.max(1,b.dp(hasFocus?1:1)),hasFocus?0xff6df2ce:0x2effffff);
   lead.setImageDrawable(b.icon(iconKey,17,hasFocus?b.blue:0xff8fa3b0));
  });
  wrap.addView(input,new LinearLayout.LayoutParams(0,-2,1));
  if(trailing!=null)wrap.addView(trailing);
  return wrap;
 }

 static void showAuth(Browser b,boolean initialRegister,Runnable onChanged){
  final boolean[] isRegister={initialRegister};
  final boolean[] busyState={false};

  LinearLayout root=b.box(false);
  root.setPadding(b.dp(18),b.dp(14),b.dp(18),b.dp(18));
  GradientDrawable sheetSurface=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
   b.light?new int[]{b.panel,b.base}:new int[]{0xff18222a,0xff131a21});
  sheetSurface.setCornerRadius(b.dp(26));
  sheetSurface.setStroke(Math.max(1,b.dp(1)),0x366df2ce);

  ScrollView scroll=new ScrollView(b);
  scroll.setVerticalScrollBarEnabled(false);
  scroll.addView(root);
  Dialog dialog=b.sheet(scroll);
  if(dialog.getWindow()!=null)dialog.getWindow().setBackgroundDrawable(sheetSurface);

  // 1) Top Brand Header + Close Button
  LinearLayout head=b.box(true);
  ImageView badge=new ImageView(b);
  Drawable brandLogo=b.getDrawable(b.getResources().getIdentifier("ic_brand_mark","drawable",b.getPackageName()));
  if(brandLogo!=null)badge.setImageDrawable(brandLogo);
  else badge.setImageDrawable(b.icon("shield",20,b.blue));
  GradientDrawable badgeBg=b.bg(b.light?0xff1b323c:0x246df2ce,13);
  badgeBg.setStroke(1,0x486df2ce);
  badge.setBackground(badgeBg);
  badge.setPadding(b.dp(7),b.dp(7),b.dp(7),b.dp(7));
  head.addView(badge,b.dp(36),b.dp(36));

  LinearLayout headTitles=b.box(false);
  headTitles.setPadding(b.dp(10),0,b.dp(6),0);
  TextView titleView=b.label(UiText.local(b,"Nodi Cloud Sync"),18,b.ink);
  titleView.setPadding(0,0,0,0);
  titleView.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
  TextView subView=b.label(UiText.local(b,"Encrypted backup for bookmarks, shortcuts & settings"),11,b.muted);
  subView.setPadding(0,b.dp(1),0,0);
  headTitles.addView(titleView);
  headTitles.addView(subView);
  head.addView(headTitles,new LinearLayout.LayoutParams(0,-2,1));
  head.addView(b.glyph("close",UiText.local(b,"Close"),dialog::dismiss));
  root.addView(head);

  // 2) Modern Segmented Mode Switcher: [ Sign in | Create account ]
  LinearLayout segment=b.box(true);
  GradientDrawable segBg=b.bg(0xff0e1419,15);
  segBg.setStroke(1,0x22ffffff);
  segment.setBackground(segBg);
  segment.setPadding(b.dp(3),b.dp(3),b.dp(3),b.dp(3));
  LinearLayout.LayoutParams segLp=new LinearLayout.LayoutParams(-1,-2);
  segLp.setMargins(0,b.dp(14),0,b.dp(14));
  root.addView(segment,segLp);

  Button signInTab=b.btn(UiText.local(b,"Sign in"),()->{});
  Button registerTab=b.btn(UiText.local(b,"Create account"),()->{});
  signInTab.setMinHeight(b.dp(38));
  registerTab.setMinHeight(b.dp(38));
  signInTab.setTypeface(Typeface.create("sans-serif-medium",0));
  registerTab.setTypeface(Typeface.create("sans-serif-medium",0));
  b.cell(segment,signInTab);
  b.cell(segment,registerTab);

  // 3) Crisp Google Sign-In Button with Official Multicolor Vector 'G' + Browser OAuth Fallback Option
  LinearLayout googleBtn=b.box(true);
  googleBtn.setGravity(Gravity.CENTER);
  googleBtn.setMinimumHeight(b.dp(48));
  googleBtn.setPadding(b.dp(14),b.dp(10),b.dp(14),b.dp(10));
  googleBtn.setFocusable(true);
  googleBtn.setClickable(true);
  googleBtn.setTag("googleSignInButton");
  googleBtn.setBackground(interactiveButtonBg(b,0xff22303c,0xff1a252f,0xff2b3e4d,0xff22323f,0x557ef5d4,15,0x33a1e3cf));
  b.press(googleBtn);

  ImageView gIcon=new ImageView(b);
  Drawable gDrawable=b.getDrawable(b.getResources().getIdentifier("ic_google","drawable",b.getPackageName()));
  if(gDrawable!=null)gIcon.setImageDrawable(gDrawable);
  GradientDrawable gBadge=b.bg(0xffffffff,8);
  gIcon.setBackground(gBadge);
  gIcon.setPadding(b.dp(3),b.dp(3),b.dp(3),b.dp(3));
  googleBtn.addView(gIcon,b.dp(24),b.dp(24));

  TextView googleLabel=b.label(UiText.local(b,"Continue with Google"),14,0xfff4f8fb);
  googleLabel.setPadding(b.dp(10),0,0,0);
  googleLabel.setTypeface(Typeface.create("sans-serif-medium",0));
  googleBtn.addView(googleLabel);
  root.addView(googleBtn,new LinearLayout.LayoutParams(-1,-2));

  // Subtle alternate browser sign-in link (shown if Play Services picker fails or tapped directly)
  TextView webFallbackBtn=b.label(UiText.local(b,"Trouble with Google picker? Sign in via browser"),11,0xff8fdcc7);
  webFallbackBtn.setGravity(Gravity.CENTER);
  webFallbackBtn.setPadding(b.dp(8),b.dp(6),b.dp(8),b.dp(2));
  webFallbackBtn.setBackground(b.control(0,10));
  webFallbackBtn.setVisibility(View.GONE);
  root.addView(webFallbackBtn,new LinearLayout.LayoutParams(-1,-2));

  // 4) Clean "OR WITH EMAIL" Divider
  LinearLayout dividerRow=b.box(true);
  LinearLayout.LayoutParams divLp=new LinearLayout.LayoutParams(-1,-2);
  divLp.setMargins(0,b.dp(12),0,b.dp(10));
  View lineL=new View(b);lineL.setBackgroundColor(0x24ffffff);
  View lineR=new View(b);lineR.setBackgroundColor(0x24ffffff);
  TextView orText=b.label(UiText.local(b,"OR WITH EMAIL"),10,0xff7f8e9c);
  orText.setLetterSpacing(0.11f);
  orText.setPadding(b.dp(10),0,b.dp(10),0);
  dividerRow.addView(lineL,new LinearLayout.LayoutParams(0,1,1));
  dividerRow.addView(orText);
  dividerRow.addView(lineR,new LinearLayout.LayoutParams(0,1,1));
  root.addView(dividerRow,divLp);

  // 5) Form Card with Email, Password (+ Show/Hide Eye) & Confirm Password
  LinearLayout formBody=b.box(false);
  root.addView(formBody,new LinearLayout.LayoutParams(-1,-2));

  EditText emailInput=b.input(UiText.local(b,"Email address"));
  emailInput.setTag("authEmail");
  emailInput.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
  LinearLayout emailWrap=styledField(b,"mail",emailInput,null);
  formBody.addView(emailWrap,new LinearLayout.LayoutParams(-1,-2));

  EditText passInput=b.input(UiText.local(b,"Password (min 6 characters)"));
  passInput.setTag("authPassword");
  passInput.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
  passInput.setTypeface(Typeface.DEFAULT);
  passInput.setTransformationMethod(PasswordTransformationMethod.getInstance());
  final boolean[] passShown={false};
  ImageButton eyeBtn=b.glyph("eye","Show or hide password",()->{});
  eyeBtn.setMinimumWidth(b.dp(36));eyeBtn.setMinimumHeight(b.dp(36));
  eyeBtn.setPadding(b.dp(7),b.dp(7),b.dp(7),b.dp(7));
  eyeBtn.setImageDrawable(b.icon("eye",16,0xff94a6b5));
  eyeBtn.setOnClickListener(v->{
   passShown[0]=!passShown[0];
   int sel=Math.max(0,passInput.getSelectionEnd());
   passInput.setTransformationMethod(passShown[0]?HideReturnsTransformationMethod.getInstance():PasswordTransformationMethod.getInstance());
   passInput.setSelection(Math.min(sel,passInput.getText().length()));
   eyeBtn.setImageDrawable(b.icon("eye",16,passShown[0]?b.blue:0xff94a6b5));
  });
  LinearLayout passWrap=styledField(b,"lock",passInput,eyeBtn);
  LinearLayout.LayoutParams passLp=new LinearLayout.LayoutParams(-1,-2);
  passLp.topMargin=b.dp(9);
  formBody.addView(passWrap,passLp);

  EditText confirmInput=b.input(UiText.local(b,"Confirm password"));
  confirmInput.setTag("authConfirm");
  confirmInput.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
  confirmInput.setTypeface(Typeface.DEFAULT);
  confirmInput.setTransformationMethod(PasswordTransformationMethod.getInstance());
  LinearLayout confirmWrap=styledField(b,"lock",confirmInput,null);
  LinearLayout.LayoutParams confLp=new LinearLayout.LayoutParams(-1,-2);
  confLp.topMargin=b.dp(9);
  formBody.addView(confirmWrap,confLp);

  // Forgot password compact action row (Sign-in mode) / Password hint (Create account mode)
  LinearLayout helperRow=b.box(true);
  helperRow.setPadding(b.dp(2),b.dp(4),b.dp(2),0);
  TextView helperHint=b.label(UiText.local(b," stays signed in until you sign out"),11,0xff8695a4);
  helperHint.setPadding(0,b.dp(4),0,b.dp(4));
  helperRow.addView(helperHint,new LinearLayout.LayoutParams(0,-2,1));

  TextView forgotBtn=b.label(UiText.local(b,"Forgot password?"),12,b.blue);
  forgotBtn.setTypeface(Typeface.create("sans-serif-medium",0));
  forgotBtn.setPadding(b.dp(8),b.dp(6),b.dp(4),b.dp(6));
  forgotBtn.setBackground(b.control(0,10));
  forgotBtn.setClickable(true);
  forgotBtn.setFocusable(true);
  helperRow.addView(forgotBtn);
  formBody.addView(helperRow);

  // 6) Inline Status / Error Banner (never silently fails or closes dialog on validation error!)
  LinearLayout statusBanner=b.box(true);
  GradientDrawable bannerBg=b.bg(0x266df2ce,12);
  bannerBg.setStroke(1,0x446df2ce);
  statusBanner.setBackground(bannerBg);
  statusBanner.setPadding(b.dp(11),b.dp(8),b.dp(11),b.dp(8));
  statusBanner.setVisibility(View.GONE);
  ProgressBar spinner=new ProgressBar(b);
  spinner.setIndeterminateTintList(ColorStateList.valueOf(b.blue));
  statusBanner.addView(spinner,b.dp(16),b.dp(16));
  TextView statusText=b.label("",12,b.ink);
  statusText.setPadding(b.dp(9),0,0,0);
  statusBanner.addView(statusText,new LinearLayout.LayoutParams(0,-2,1));
  LinearLayout.LayoutParams stLp=new LinearLayout.LayoutParams(-1,-2);
  stLp.topMargin=b.dp(10);
  root.addView(statusBanner,stLp);

  // 7) High-Contrast Luminous Mint Primary CTA Button
  Button submitBtn=b.btn(UiText.local(b,"Sign in"),()->{});
  submitBtn.setTag("authSubmitButton");
  submitBtn.setMinHeight(b.dp(48));
  submitBtn.setTextSize(14);
  submitBtn.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));
  submitBtn.setTextColor(0xff09241e);
  submitBtn.setBackground(interactiveButtonBg(b,0xffa4fae0,0xff5ad3b0,0xffbfffe9,0xff74e3c3,0x80ffffff,15,0x33000000));
  LinearLayout.LayoutParams subLp=new LinearLayout.LayoutParams(-1,-2);
  subLp.topMargin=b.dp(12);
  root.addView(submitBtn,subLp);

  // 8) Clean Subtle Footer with Privacy Policy link
  LinearLayout footer=b.box(false);
  footer.setGravity(Gravity.CENTER_HORIZONTAL);
  footer.setPadding(0,b.dp(12),0,0);
  TextView privNote=b.label(UiText.local(b,"Private browsing tabs are never backed up."),11,0xff8291a0);
  privNote.setGravity(Gravity.CENTER);
  privNote.setPadding(b.dp(4),0,b.dp(4),b.dp(2));
  footer.addView(privNote);

  TextView policyLink=b.label(UiText.local(b,"Privacy Policy & User Guide  ↗"),12,0xff9ad8c8);
  policyLink.setGravity(Gravity.CENTER);
  policyLink.setTypeface(Typeface.create("sans-serif-medium",0));
  policyLink.setPadding(b.dp(12),b.dp(6),b.dp(12),b.dp(6));
  policyLink.setBackground(b.control(0x14ffffff,11));
  policyLink.setOnClickListener(v->{dialog.dismiss();b.openInNewTab(PRIVACY_URL);});
  footer.addView(policyLink,-2,-2);
  root.addView(footer);

  AuthUiFeedback feedback=new AuthUiFeedback(){
   public void onBusy(boolean busy,String msg){
    busyState[0]=busy;
    submitBtn.setEnabled(!busy);
    googleBtn.setEnabled(!busy);
    signInTab.setEnabled(!busy);
    registerTab.setEnabled(!busy);
    submitBtn.setAlpha(busy?0.65f:1f);
    googleBtn.setAlpha(busy?0.65f:1f);
    if(msg!=null&&!msg.isEmpty()){
     bannerBg.setColor(0x226df2ce);
     bannerBg.setStroke(1,0x486df2ce);
     spinner.setVisibility(busy?View.VISIBLE:View.GONE);
     statusText.setTextColor(b.blue);
     statusText.setText(msg);
     statusBanner.setVisibility(View.VISIBLE);
    }else if(!busy){
     statusBanner.setVisibility(View.GONE);
    }
   }
   public void onError(String message){
    busyState[0]=false;
    submitBtn.setEnabled(true);
    googleBtn.setEnabled(true);
    signInTab.setEnabled(true);
    registerTab.setEnabled(true);
    submitBtn.setAlpha(1f);
    googleBtn.setAlpha(1f);
    bannerBg.setColor(0x2eff8a75);
    bannerBg.setStroke(1,0x66ffbca9);
    spinner.setVisibility(View.GONE);
    statusText.setTextColor(b.light?0xff9e3022:0xffffc9ba);
    statusText.setText(message);
    statusBanner.setVisibility(View.VISIBLE);
   }
   public void onSuccess(){
    busyState[0]=false;
    if(dialog.isShowing())dialog.dismiss();
   }
  };

  Runnable syncMode=()->{
   boolean reg=isRegister[0];
   Drawable activeSeg=interactiveButtonBg(b,0xff26433c,0xff1d342f,0xff2f5249,0xff24403a,0x666df2ce,12,0x2ca1e3cf);
   signInTab.setBackground(!reg?activeSeg:b.control(Color.TRANSPARENT,12));
   signInTab.setTextColor(!reg?b.blue:b.light?b.muted:0xff8f9eab);
   registerTab.setBackground(reg?activeSeg:b.control(Color.TRANSPARENT,12));
   registerTab.setTextColor(reg?b.blue:b.light?b.muted:0xff8f9eab);

   confirmWrap.setVisibility(reg?View.VISIBLE:View.GONE);
   forgotBtn.setVisibility(reg?View.GONE:View.VISIBLE);
   helperHint.setText(UiText.local(b,reg?"Use 6+ characters for your new account":"You stay signed in until you sign out"));
   googleLabel.setText(UiText.local(b,reg?"Sign up with Google":"Continue with Google"));
   submitBtn.setText(UiText.local(b,reg?"Create account":"Sign in"));
   statusBanner.setVisibility(View.GONE);
  };

  signInTab.setOnClickListener(v->{
   if(busyState[0]||!isRegister[0])return;
   isRegister[0]=false;
   syncMode.run();
   if(b.motion()){formBody.setAlpha(0.75f);formBody.setTranslationX(-b.dp(10));formBody.animate().alpha(1f).translationX(0f).setDuration(170).setInterpolator(Browser.SMOOTH_OUT).start();}
  });
  registerTab.setOnClickListener(v->{
   if(busyState[0]||isRegister[0])return;
   isRegister[0]=true;
   syncMode.run();
   if(b.motion()){formBody.setAlpha(0.75f);formBody.setTranslationX(b.dp(10));formBody.animate().alpha(1f).translationX(0f).setDuration(170).setInterpolator(Browser.SMOOTH_OUT).start();}
  });
  syncMode.run();

  forgotBtn.setOnClickListener(v->{
   if(busyState[0])return;
   String em=emailInput.getText().toString().trim();
   if(!em.contains("@")||!em.contains(".")){
    emailInput.requestFocus();
    feedback.onError("Enter your account email address above, then tap Forgot password.");
    return;
   }
   resetPassword(b,em,feedback);
  });

  submitBtn.setOnClickListener(v->{
   if(busyState[0])return;
   String em=emailInput.getText().toString().trim();
   String pw=passInput.getText().toString();
   if(!em.contains("@")||!em.contains(".")||em.contains(" ")){
    emailInput.requestFocus();
    feedback.onError("Enter a valid email address (for example, name@gmail.com).");
    return;
   }
   if(pw.length()<6){
    passInput.requestFocus();
    feedback.onError("Password must be at least 6 characters.");
    return;
   }
   if(isRegister[0]){
    String cf=confirmInput.getText().toString();
    if(!pw.equals(cf)){
     confirmInput.requestFocus();
     feedback.onError("Passwords do not match. Check both password fields.");
     return;
    }
   }
   authenticate(b,isRegister[0],em,pw,onChanged,feedback);
  });

  googleBtn.setOnClickListener(v->{
   if(busyState[0])return;
   startGoogleSignIn(b,onChanged,feedback,webFallbackBtn);
  });
  webFallbackBtn.setOnClickListener(v->{
   if(busyState[0])return;
   startWebGoogleSignIn(b,onChanged,feedback);
  });
 }

 static Bundle googleOptions(String clientId){
  Bundle data=new Bundle();
  data.putString(GOOGLE+"siwg.BUNDLE_KEY_SERVER_CLIENT_ID",clientId);
  data.putString(GOOGLE+"BUNDLE_KEY_GOOGLE_ID_TOKEN_SUBTYPE",GOOGLE_SIWG_TYPE);
  data.putBoolean(GOOGLE+"siwg.BUNDLE_KEY_AUTO_SELECT_ENABLED",false);
  return data;
 }

 static JSONObject googleRequest(String token)throws JSONException{
  return new JSONObject().put("requestUri","https://nodi-browser.firebaseapp.com/")
   .put("postBody","id_token="+Uri.encode(token)+"&providerId=google.com")
   .put("returnSecureToken",true);
 }

 /** Extracts Google ID token across all GoogleIdTokenCredential bundle formats. */
 static String extractGoogleIdToken(Credential credential){
  if(credential==null)return null;
  Bundle d=credential.getData();
  if(d==null)return null;
  String tok=d.getString(BUNDLE_ID_TOKEN);
  if(tok!=null&&!tok.isEmpty())return tok;
  tok=d.getString("idToken");
  if(tok!=null&&!tok.isEmpty())return tok;
  for(String k:d.keySet()){
   Object val=d.get(k);
   if(val instanceof String){
    String s=(String)val;
    if(s.startsWith("eyJ")&&s.indexOf('.')>0&&s.lastIndexOf('.')>s.indexOf('.'))return s;
   }
  }
  return null;
 }

 static void startGoogleSignIn(Browser b,Runnable onChanged){
  startGoogleSignIn(b,onChanged,null,null);
 }

 static void startGoogleSignIn(Browser b,Runnable onChanged,AuthUiFeedback feedback,View webFallbackToggle){
  if(b.googleRequest!=null)return;
  int resource=b.getResources().getIdentifier("google_web_client_id","string",b.getPackageName());
  String clientId=resource==0?"":b.getString(resource).trim();
  if(clientId.isEmpty()){
   startWebGoogleSignIn(b,onChanged,feedback);
   return;
  }
  if(Build.VERSION.SDK_INT<34){
   startWebGoogleSignIn(b,onChanged,feedback);
   return;
  }
  CredentialManager manager=b.getSystemService(CredentialManager.class);
  if(manager==null){
   startWebGoogleSignIn(b,onChanged,feedback);
   return;
  }

  if(feedback!=null)feedback.onBusy(true,"Opening Google account picker…");
  Bundle data=googleOptions(clientId);
  CredentialOption option=new CredentialOption.Builder(GOOGLE_TYPE,data,new Bundle(data)).build();
  GetCredentialRequest request=new GetCredentialRequest.Builder(new Bundle()).addCredentialOption(option).build();
  CancellationSignal signal=new CancellationSignal();
  b.googleRequest=signal;
  final long startedAt=SystemClock.elapsedRealtime();

  try{
   manager.getCredential(b,request,signal,b.getMainExecutor(),new OutcomeReceiver<GetCredentialResponse,GetCredentialException>(){
    public void onResult(GetCredentialResponse result){
     if(b.googleRequest!=signal||b.isDestroyed()||b.isFinishing())return;
     b.googleRequest=null;
     Credential credential=result==null?null:result.getCredential();
     String type=credential==null?"":credential.getType();
     boolean validType=GOOGLE_TYPE.equals(type)||GOOGLE_SIWG_TYPE.equals(type)||extractGoogleIdToken(credential)!=null;
     String token=validType?extractGoogleIdToken(credential):null;
     Bundle credData=credential==null?null:credential.getData();
     String fallbackEmail=credData==null?"":credData.getString(BUNDLE_USER_ID,"");
     String fallbackName=credData==null?"":credData.getString(BUNDLE_DISPLAY_NAME,"");
     if(token==null||token.isEmpty()){
      if(webFallbackToggle!=null)webFallbackToggle.setVisibility(View.VISIBLE);
      startWebGoogleSignIn(b,onChanged,feedback);
      return;
     }
     completeGoogleSignIn(b,token,fallbackEmail,fallbackName,onChanged,feedback);
    }
    public void onError(GetCredentialException error){
     if(b.googleRequest!=signal)return;
     b.googleRequest=null;
     if(b.isDestroyed()||b.isFinishing())return;
     if(webFallbackToggle!=null)webFallbackToggle.setVisibility(View.VISIBLE);
     String errType=error==null?"":String.valueOf(error.getType());
     long elapsed=SystemClock.elapsedRealtime()-startedAt;
     // Note: When Android OAuth SHA-1 is not registered in Google Cloud, Play Services SIWG picker
     // either throws NoCredential/Unknown OR dismisses after account selection with TYPE_USER_CANCELED!
     // Automatically fall back to secure browser OAuth if non-cancel or if user selected an account (>1.4s).
     if(!GetCredentialException.TYPE_USER_CANCELED.equals(errType)||elapsed>1350){
      startWebGoogleSignIn(b,onChanged,feedback);
     }else{
      if(feedback!=null)feedback.onError("Google picker closed. Tap Continue with Google again or tap 'Sign in via browser' below.");
      else b.toast("Google sign-in canceled");
     }
    }
   });
  }catch(RuntimeException error){
   b.googleRequest=null;
   if(webFallbackToggle!=null)webFallbackToggle.setVisibility(View.VISIBLE);
   startWebGoogleSignIn(b,onChanged,feedback);
  }
 }

 /** Universal SHA-1-independent Firebase Google OAuth flow (works on Android 10–16). */
 static void startWebGoogleSignIn(Browser b,Runnable onChanged,AuthUiFeedback feedback){
  if(feedback!=null)feedback.onBusy(true,"Connecting to Google Sign-In…");
  else b.toast("Connecting to Google Sign-In…");
  final Context app=b.getApplicationContext();
  final WeakReference<Browser> ref=new WeakReference<>(b);
  worker.execute(()->{
   try{
    JSONObject body=new JSONObject()
     .put("providerId","google.com")
     .put("continueUri",GOOGLE_CALLBACK);
    JSONObject res=postJson(AUTH+"createAuthUri?key="+Uri.encode(apiKey(app)),body.toString());
    String authUri=res.getString("authUri");
    String sessionId=res.getString("sessionId");
    store(app).edit().putString("googleSession",sessionId).apply();
    Browser ui=ref.get();
    if(ui==null)return;
    ui.runOnUiThread(()->{
     if(ui.isDestroyed()||ui.isFinishing())return;
     openGoogleWebSheet(ui,authUri,sessionId,onChanged,feedback);
    });
   }catch(Exception e){
    String msg=friendlyError(e.getMessage());
    Browser ui=ref.get();
    if(ui!=null)ui.runOnUiThread(()->{
     if(ui.isDestroyed())return;
     if(feedback!=null)feedback.onError(msg);
     else ui.toast(msg);
    });
   }
  });
 }

 static String cleanOAuthUserAgent(String ua){
  String base=(ua==null||ua.isEmpty())
   ?"Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
   :ua.replace("; wv","").replace(" wv)"," )").replace(" )",")").replaceFirst("Version/\\d+\\.\\d+\\s+","");
  if(!base.contains("Chrome/"))base+=" Chrome/131.0.0.0 Mobile Safari/537.36";
  return base;
 }

 static boolean isGoogleCallback(String url){
  if(url==null)return false;
  try{
   Uri u=Uri.parse(url);
   String host=u.getHost(),path=u.getPath();
   return "https".equalsIgnoreCase(u.getScheme())
    &&("nodi-browser.firebaseapp.com".equalsIgnoreCase(host)||"nodi-browser.web.app".equalsIgnoreCase(host))
    &&"/__/auth/handler".equals(path);
  }catch(Exception e){return false;}
 }

 static boolean hasOAuthPayload(String url){
  return url!=null&&(url.contains("id_token=")||url.contains("code=")||url.contains("access_token=")||url.contains("error="));
 }

 private static WebResourceResponse oauthBridgeHtml(){
  String html="<!doctype html><html><head><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'></head>"
   +"<body style='background:#131a21;color:#a1e3cf;font:500 15px sans-serif;display:flex;flex-direction:column;gap:8px;align-items:center;justify-content:center;height:100vh;margin:0'>"
   +"<div>Completing Google sign-in…</div>"
   +"<script>(function(){var h=window.location.href;if(window.NodiGoogleAuth&&window.NodiGoogleAuth.complete){window.NodiGoogleAuth.complete(h);}else{window.prompt('nodi:google-auth',h);}})();</script>"
   +"</body></html>";
  try{
   Map<String,String> headers=new HashMap<>();
   headers.put("Cache-Control","no-store");
   return new WebResourceResponse("text/html","UTF-8",200,"OK",headers,new ByteArrayInputStream(html.getBytes("UTF-8")));
  }catch(UnsupportedEncodingException e){throw new IllegalStateException(e);}
 }

 static void openGoogleWebSheet(Browser b,String authUri,String sessionId,Runnable onChanged,AuthUiFeedback feedback){
  Dialog sheet=new Dialog(b,b.panelTheme());
  LinearLayout root=b.box(false);
  root.setBackgroundColor(b.light?b.base:0xff131a21);

  LinearLayout head=b.box(true);
  head.setPadding(b.dp(6),b.dp(4),b.dp(12),b.dp(4));
  head.addView(b.glyph("close",UiText.local(b,"Cancel"),sheet::dismiss));
  TextView title=b.label(UiText.local(b,"Sign in with Google"),18,b.ink);
  title.setTypeface(Typeface.create("sans-serif-medium",0));
  b.cell(head,title);
  TextView secureTag=b.label("HTTPS",11,b.blue);
  secureTag.setBackground(b.bg(0x226df2ce,9));
  head.addView(secureTag);
  root.addView(head);

  ProgressBar bar=new ProgressBar(b,null,android.R.attr.progressBarStyleHorizontal);
  bar.setProgressTintList(ColorStateList.valueOf(b.blue));
  root.addView(bar,-1,b.dp(2));

  WebView authWeb=new WebView(b);
  authWeb.setBackgroundColor(b.light?b.base:0xff131a21);
  WebSettings s=authWeb.getSettings();
  s.setJavaScriptEnabled(true);
  s.setDomStorageEnabled(true);
  s.setAllowFileAccess(false);
  s.setAllowContentAccess(false);
  s.setSupportMultipleWindows(false);
  s.setUserAgentString(cleanOAuthUserAgent(s.getUserAgentString()));
  try{
   if(WebViewFeature.isFeatureSupported(WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST)){
    WebSettingsCompat.setRequestedWithHeaderOriginAllowList(s,Collections.emptySet());
   }
  }catch(Throwable ignored){}
  android.webkit.CookieManager.getInstance().setAcceptCookie(true);
  android.webkit.CookieManager.getInstance().setAcceptThirdPartyCookies(authWeb,true);

  final boolean[] completed={false};
  final Runnable[] consumeUrlRef=new Runnable[1];
  class JsBridge {
   @JavascriptInterface
   public void complete(final String callbackUrl){
    b.runOnUiThread(()->{
     if(completed[0]||!isGoogleCallback(callbackUrl))return;
     completed[0]=true;
     if(sheet.isShowing())sheet.dismiss();
     completeGoogleOAuthCallback(b,callbackUrl,sessionId,onChanged,feedback);
    });
   }
  }
  JsBridge bridge=new JsBridge();
  authWeb.addJavascriptInterface(bridge,"NodiGoogleAuth");

  authWeb.setWebViewClient(new WebViewClient(){
   public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest req){
    if(req!=null&&req.isForMainFrame()&&isGoogleCallback(req.getUrl().toString())){
     return oauthBridgeHtml();
    }
    return super.shouldInterceptRequest(v,req);
   }
   public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){
    String next=r.getUrl().toString();
    if(isGoogleCallback(next)&&hasOAuthPayload(next)){
     if(!completed[0]){
      completed[0]=true;
      if(sheet.isShowing())sheet.dismiss();
      completeGoogleOAuthCallback(b,next,sessionId,onChanged,feedback);
     }
     return true;
    }
    return !(next.startsWith("https://")||next.startsWith("http://"));
   }
   public void onPageFinished(WebView v,String url){
    if(!completed[0]&&isGoogleCallback(url)){
     v.evaluateJavascript("window.location.href",raw->{
      if(completed[0]||raw==null)return;
      String unquoted=raw.startsWith("\"")&&raw.endsWith("\"")&&raw.length()>=2
       ?raw.substring(1,raw.length()-1).replace("\\\"","\"").replace("\\\\","\\"):raw;
      if(isGoogleCallback(unquoted)&&hasOAuthPayload(unquoted)){
       completed[0]=true;
       if(sheet.isShowing())sheet.dismiss();
       completeGoogleOAuthCallback(b,unquoted,sessionId,onChanged,feedback);
      }
     });
    }
   }
  });

  authWeb.setWebChromeClient(new WebChromeClient(){
   public void onProgressChanged(WebView v,int p){
    bar.setVisibility(p>=100?View.INVISIBLE:View.VISIBLE);
    bar.setProgress(p);
   }
   public boolean onJsPrompt(WebView v,String url,String message,String defaultValue,JsPromptResult result){
    if(!"nodi:google-auth".equals(message))return false;
    result.cancel();
    if(!completed[0]&&isGoogleCallback(defaultValue)){
     completed[0]=true;
     if(sheet.isShowing())sheet.dismiss();
     completeGoogleOAuthCallback(b,defaultValue,sessionId,onChanged,feedback);
    }
    return true;
   }
  });

  root.addView(authWeb,new LinearLayout.LayoutParams(-1,0,1));
  Browser.applySystemBarInsets(root);
  sheet.setContentView(root);
  sheet.setOnKeyListener((d,keyCode,event)->{
   if(keyCode==KeyEvent.KEYCODE_BACK&&event.getAction()==KeyEvent.ACTION_UP&&authWeb.canGoBack()){
    authWeb.goBack();return true;
   }
   return false;
  });
  sheet.setOnDismissListener(d->{
   b.unregisterDialog(sheet);
   if(!completed[0]){
    if(feedback!=null)feedback.onError("Google sign-in was closed before finishing.");
   }
   try{
    authWeb.stopLoading();
    authWeb.onPause();
    root.removeView(authWeb);
    authWeb.destroy();
   }catch(Exception ignored){}
  });
  Window w=sheet.getWindow();
  if(w!=null){
   w.setStatusBarColor(b.light?b.base:0xff131a21);
   w.setNavigationBarColor(b.light?b.base:0xff131a21);
   w.setWindowAnimations(b.panelAnimStyle());
  }
  b.registerDialog(sheet);
  sheet.show();
  if(w!=null)w.setLayout(-1,-1);
  authWeb.loadUrl(authUri);
 }

 static void completeGoogleOAuthCallback(Browser b,String callbackUrl,String sessionId,Runnable onChanged,AuthUiFeedback feedback){
  if(callbackUrl!=null&&callbackUrl.contains("error=")){
   String msg="Google sign-in was denied or canceled.";
   if(feedback!=null)feedback.onError(msg);else b.toast(msg);
   return;
  }
  if(!hasOAuthPayload(callbackUrl)){
   String msg="Google did not return a sign-in token. Please try again.";
   if(feedback!=null)feedback.onError(msg);else b.toast(msg);
   return;
  }
  if(feedback!=null)feedback.onBusy(true,"Verifying Google account with Firebase…");
  else b.toast("Completing Google sign-in…");

  final Context app=b.getApplicationContext();
  final WeakReference<Browser> ref=new WeakReference<>(b);
  final WeakReference<Runnable> cbRef=onChanged==null?null:new WeakReference<>(onChanged);
  worker.execute(()->{
   try{
    JSONObject body=new JSONObject()
     .put("requestUri",callbackUrl)
     .put("sessionId",sessionId)
     .put("returnSecureToken",true)
     .put("returnIdpCredential",true);
    JSONObject res=postJson(AUTH+"signInWithIdp?key="+Uri.encode(apiKey(app)),body.toString());
    saveSession(app,res.getString("localId"),res.optString("email","Google account"),
     res.getString("idToken"),res.getString("refreshToken"),res.optLong("expiresIn",3600),
     "google.com",res.optString("displayName",""));
    store(app).edit().remove("googleSession").apply();
    Browser ui=ref.get();
    Runnable cb=cbRef==null?null:cbRef.get();
    if(ui!=null)ui.runOnUiThread(()->{
     if(ui.isDestroyed()||ui.isFinishing())return;
     if(feedback!=null)feedback.onSuccess();
     ui.toast("Signed in with Google");
     if(cb!=null)cb.run();
     showAccount(ui,cb);
    });
   }catch(Exception e){
    String msg=friendlyError(e.getMessage());
    Browser ui=ref.get();
    if(ui!=null)ui.runOnUiThread(()->{
     if(ui.isDestroyed())return;
     if(feedback!=null)feedback.onError(msg);
     else ui.toast(msg);
    });
   }
  });
 }

 static void completeGoogleSignIn(Browser b,String token,Runnable onChanged){
  completeGoogleSignIn(b,token,"","",onChanged,null);
 }

 static void completeGoogleSignIn(Browser b,String token,String fallbackEmail,String fallbackName,Runnable onChanged,AuthUiFeedback feedback){
  if(feedback!=null)feedback.onBusy(true,"Verifying Google token…");
  else b.toast("Completing Google sign-in…");
  final Context app=b.getApplicationContext();
  final WeakReference<Browser> ref=new WeakReference<>(b);
  final WeakReference<Runnable> cbRef=onChanged==null?null:new WeakReference<>(onChanged);
  worker.execute(()->{
   try{
    JSONObject body=googleRequest(token);
    JSONObject res=postJson(AUTH+"signInWithIdp?key="+Uri.encode(apiKey(app)),body.toString());
    String resolvedEmail=res.optString("email",fallbackEmail==null||fallbackEmail.isEmpty()?"Google account":fallbackEmail);
    String resolvedName=res.optString("displayName",fallbackName==null?"":fallbackName);
    saveSession(app,res.getString("localId"),resolvedEmail,
     res.getString("idToken"),res.getString("refreshToken"),res.optLong("expiresIn",3600),
     "google.com",resolvedName);

    Browser ui=ref.get();
    Runnable cb=cbRef==null?null:cbRef.get();
    if(ui!=null)ui.runOnUiThread(()->{
     if(ui.isDestroyed()||ui.isFinishing())return;
     if(feedback!=null)feedback.onSuccess();
     ui.toast("Signed in as "+resolvedEmail);
     if(cb!=null)cb.run();
     showAccount(ui,cb);
    });
   }catch(Exception e){
    String msg=friendlyError(e.getMessage());
    Browser ui=ref.get();
    if(ui!=null)ui.runOnUiThread(()->{
     if(ui.isDestroyed())return;
     if(feedback!=null)feedback.onError(msg);
     else ui.toast(msg);
    });
   }
  });
 }

 private static int countEntries(Browser b,String key){
  int n=0;
  for(String u:prefs.getString(key,"").split("\n"))if(b.safe(u)&&!MediaLinks.transientUrl(u))n++;
  return n;
 }

 static void showAccount(Browser b,Runnable onChanged){
  Dialog dialog=new Dialog(b,b.panelTheme());
  LinearLayout root=b.box(false);
  root.setBackgroundColor(b.base);
  LinearLayout head=b.box(true);
  head.setPadding(b.dp(6),b.dp(4),b.dp(12),b.dp(4));
  head.addView(b.glyph("back",UiText.local(b,"Back"),dialog::dismiss));
  TextView title=b.label(UiText.local(b,"Account & Cloud"),21,b.ink);
  title.setTypeface(Typeface.create("sans-serif-medium",0));
  b.cell(head,title);
  root.addView(head);

  ScrollView sc=new ScrollView(b);
  sc.setVerticalScrollBarEnabled(false);
  LinearLayout body=b.box(false);
  body.setPadding(b.dp(16),b.dp(4),b.dp(16),b.dp(28));
  sc.addView(body);
  root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));

  // Frosted Glass Profile Hero Card
  String em=email(b);
  String name=displayName(b);
  boolean isGoogle="google.com".equalsIgnoreCase(provider(b));

  LinearLayout hero=b.box(false);
  GradientDrawable heroGlass=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
   b.light?new int[]{0xffe1f4ee,0xffedf4f7}:new int[]{0xee1c3531,0xee152329});
  heroGlass.setCornerRadius(b.dp(20));
  heroGlass.setStroke(Math.max(1,b.dp(1)),0x486df2ce);
  hero.setBackground(heroGlass);
  hero.setPadding(b.dp(14),b.dp(14),b.dp(14),b.dp(14));
  body.addView(hero);

  LinearLayout topProfile=b.box(true);
  String initialSource=!name.trim().isEmpty()?name.trim():(!em.trim().isEmpty()?em.trim():"N");
  String avatarChar=initialSource.substring(0,initialSource.offsetByCodePoints(0,1)).toUpperCase(Locale.ROOT);
  TextView avatar=b.label(avatarChar,18,0xff0b241e);
  avatar.setPadding(0,0,0,0);
  avatar.setGravity(Gravity.CENTER);
  avatar.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));
  GradientDrawable avBg=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xffa1fae0,0xff59d4b1});
  avBg.setCornerRadius(b.dp(22));
  avatar.setBackground(avBg);
  topProfile.addView(avatar,b.dp(44),b.dp(44));

  LinearLayout identityCol=b.box(false);
  identityCol.setPadding(b.dp(12),0,b.dp(6),0);
  TextView badgeTag=b.label(isGoogle?"GOOGLE CLOUD ACCOUNT":"EMAIL CLOUD ACCOUNT",10,b.blue);
  badgeTag.setPadding(0,0,0,b.dp(1));
  badgeTag.setLetterSpacing(0.08f);
  badgeTag.setTypeface(Typeface.create("sans-serif-medium",0));
  identityCol.addView(badgeTag);

  TextView primaryId=b.label(!name.isEmpty()?name:em,15,b.ink);
  primaryId.setPadding(0,0,0,0);
  primaryId.setSingleLine();
  primaryId.setEllipsize(TextUtils.TruncateAt.END);
  primaryId.setTypeface(Typeface.create("sans-serif-medium",0));
  identityCol.addView(primaryId);

  if(!name.isEmpty()&&!em.isEmpty()){
   TextView subEm=b.label(em,12,b.muted);
   subEm.setPadding(0,b.dp(1),0,0);
   subEm.setSingleLine();
   subEm.setEllipsize(TextUtils.TruncateAt.END);
   identityCol.addView(subEm);
  }
  topProfile.addView(identityCol,new LinearLayout.LayoutParams(0,-2,1));
  hero.addView(topProfile);

  TextView statusView=b.label(lastBackupText(b),12,0xffb7d7cc);
  statusView.setPadding(0,b.dp(10),0,b.dp(2));
  hero.addView(statusView);

  int markCount=countEntries(b,"marks");
  int shortcutCount=RecentSites.saved().size();
  int histCount=countEntries(b,"history");
  int laterCount=countEntries(b,"later");
  TextView localSummary=b.label(
   markCount+" bookmarks  •  "+shortcutCount+" shortcuts  •  "+histCount+" history  •  "+laterCount+" watch later",
   11,b.muted);
  localSummary.setPadding(0,0,0,0);
  hero.addView(localSummary);

  // Cloud Sync Section
  LinearLayout sync=ListUi.section(b,body,UiText.local(b,"CLOUD BACKUP"),SettingsPanel.SKY);
  LinearLayout backupRow=ListUi.row(b,sync,b.blue,"refresh","Back up now","Upload bookmarks, shortcuts, history, notes & settings");
  ListUi.end(b,backupRow,"next",b.muted);
  backupRow.setOnClickListener(v->backupNow(b,()->{
   statusView.setText(lastBackupText(b));
   if(onChanged!=null)onChanged.run();
  }));

  LinearLayout restoreRow=ListUi.row(b,sync,SettingsPanel.SKY,"download","Restore from cloud","Merge saved cloud data into this device");
  ListUi.end(b,restoreRow,"next",b.muted);
  restoreRow.setOnClickListener(v->new Prompt.Builder(b)
   .setTitle("Restore from cloud?")
   .setMessage("Merge your cloud bookmarks, shortcuts, history, notes, and settings into this device?")
   .setNegativeButton("Cancel",null)
   .setPositiveButton("Restore",(d,i)->restoreNow(b,()->{
    statusView.setText(lastBackupText(b));
    if(onChanged!=null)onChanged.run();
   }))
   .show());

  LinearLayout deleteRow=ListUi.row(b,sync,SettingsPanel.AMBER,"trash","Delete cloud backup","Remove stored snapshot from Firebase servers");
  ListUi.end(b,deleteRow,"next",b.muted);
  deleteRow.setOnClickListener(v->new Prompt.Builder(b)
   .setTitle("Delete cloud backup?")
   .setMessage("This removes your saved cloud backup from Firebase. Data on this device stays untouched.")
   .setNegativeButton("Cancel",null)
   .setPositiveButton("Delete",(d,i)->deleteBackup(b,()->{
    statusView.setText(lastBackupText(b));
    if(onChanged!=null)onChanged.run();
   }))
   .show());

  // Security & Session Section
  LinearLayout session=ListUi.section(b,body,UiText.local(b,"ACCOUNT & SECURITY"),SettingsPanel.LAVENDER);
  if(!isGoogle&&em.contains("@")){
   LinearLayout passResetRow=ListUi.row(b,session,b.blue,"lock","Change password","Send a password reset link to "+em);
   ListUi.end(b,passResetRow,"next",b.muted);
   passResetRow.setOnClickListener(v->resetPassword(b,em,null));
  }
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

  LinearLayout deleteAccRow=ListUi.row(b,session,0xffff9e8a,"trash","Delete cloud account","Permanently delete cloud backup & account login");
  ListUi.end(b,deleteAccRow,"next",b.muted);
  deleteAccRow.setOnClickListener(v->new Prompt.Builder(b).centered()
   .setTitle("Delete cloud account?")
   .setMessage("This permanently deletes your cloud backup and Nodi cloud account. Local bookmarks and files on this phone will remain.")
   .setNegativeButton("Cancel",null)
   .setPositiveButton("Delete",(d,i)->deleteAccount(b,dialog,onChanged))
   .show());

  Browser.applySystemBarInsets(root);
  dialog.setContentView(root);
  Window w=dialog.getWindow();
  w.setStatusBarColor(b.base);
  w.setNavigationBarColor(b.base);
  w.setWindowAnimations(b.panelAnimStyle());
  b.registerDialog(dialog);
  dialog.show();
  w.setLayout(-1,-1);
 }

 static void deleteAccount(Browser b,Dialog parentDialog,Runnable onChanged){
  b.toast("Deleting cloud account…");
  worker.execute(()->{
   try{
    String token=validToken(b);
    String uid=store(b).getString("uid","");
    if(!uid.isEmpty()){
     try{request(DB+Uri.encode(uid)+".json?auth="+Uri.encode(token),"DELETE",null,null);}
     catch(Exception ignored){}
    }
    postJson(AUTH+"delete?key="+Uri.encode(apiKey(b)),new JSONObject().put("idToken",token).toString());
    store(b).edit().clear().apply();
    b.runOnUiThread(()->{
     if(b.isDestroyed()||b.isFinishing())return;
     if(parentDialog!=null&&parentDialog.isShowing())parentDialog.dismiss();
     b.toast("Cloud account deleted");
     if(onChanged!=null)onChanged.run();
    });
   }catch(Exception e){
    String msg=friendlyError(e.getMessage());
    b.runOnUiThread(()->{if(!b.isDestroyed())b.toast(msg);});
   }
  });
 }

 static void authenticate(Browser b,boolean register,String email,String password,Runnable onChanged,AuthUiFeedback feedback){
  String progress=register?"Creating your cloud account…":"Signing in…";
  if(feedback!=null)feedback.onBusy(true,progress);
  else b.toast(progress);
  final Context app=b.getApplicationContext();
  final WeakReference<Browser> ref=new WeakReference<>(b);
  worker.execute(()->{
   try{
    JSONObject body=new JSONObject()
     .put("email",email).put("password",password).put("returnSecureToken",true);
    JSONObject res=postJson(AUTH+(register?"signUp":"signInWithPassword")+"?key="+Uri.encode(apiKey(app)),body.toString());
    saveSession(app,res.getString("localId"),res.optString("email",email),
     res.getString("idToken"),res.getString("refreshToken"),res.optLong("expiresIn",3600),
     "password",res.optString("displayName",""));
    Browser ui=ref.get();
    if(ui!=null)ui.runOnUiThread(()->{
     if(ui.isDestroyed()||ui.isFinishing())return;
     if(feedback!=null)feedback.onSuccess();
     ui.toast(register?"Account created":"Signed in");
     if(onChanged!=null)onChanged.run();
     showAccount(ui,onChanged);
    });
   }catch(Exception e){
    String msg=friendlyError(e.getMessage());
    Browser ui=ref.get();
    if(ui!=null)ui.runOnUiThread(()->{
     if(ui.isDestroyed())return;
     if(feedback!=null)feedback.onError(msg);
     else ui.toast(msg);
    });
   }
  });
 }

 static void resetPassword(Browser b,String email,AuthUiFeedback feedback){
  if(feedback!=null)feedback.onBusy(true,"Sending password reset email…");
  else b.toast("Sending reset email…");
  final Context app=b.getApplicationContext();
  final WeakReference<Browser> ref=new WeakReference<>(b);
  worker.execute(()->{
   try{
    JSONObject body=new JSONObject().put("requestType","PASSWORD_RESET").put("email",email);
    postJson(AUTH+"sendOobCode?key="+Uri.encode(apiKey(app)),body.toString());
    Browser ui=ref.get();
    if(ui!=null)ui.runOnUiThread(()->{
     if(ui.isDestroyed())return;
     String ok="Password reset link sent to "+email+". Check Inbox or Spam.";
     if(feedback!=null)feedback.onBusy(false,ok);
     else ui.toast(ok);
    });
   }catch(Exception e){
    String msg=friendlyError(e.getMessage());
    Browser ui=ref.get();
    if(ui!=null)ui.runOnUiThread(()->{
     if(ui.isDestroyed())return;
     if(feedback!=null)feedback.onError(msg);
     else ui.toast(msg);
    });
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
      tab.getSettings().setSaveFormData(fillOn);
      tab.setImportantForAutofill(fillOn?View.IMPORTANT_FOR_AUTOFILL_YES:View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
      PageCache.configure(tab.getSettings(),fastBackOn);
      tab.getSettings().setTextZoom(prefs.getInt("zoom",100));
      tab.getSettings().setLoadsImagesAutomatically(prefs.getBoolean("images",true));
      if(tab.getWebViewClient() instanceof FilteredClient){
       FilteredClient client=(FilteredClient)tab.getWebViewClient();
       client.enabled=prefs.getBoolean("block",true);client.syncDocumentStart(tab);
      }
      if(b.safe(tab.getUrl()))tab.evaluateJavascript(b.modeScript(),null);
     }
     b.syncUnifiedBackdrop(b.web==null||b.url(b.web).isEmpty()||b.homeOverlay.contains(b.web));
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
  String[] boolKeys={"fastBack","images","reduce","autobar","saveHistory","block","blockAggressive","blockPopups","vpnOnly","fill","notify","backgroundDownloads","askDownloadExit","resumeInterrupted","downloadControls","reconnect","wifi","charging","updates"};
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
  for(String u:prefs.getString("marks","").split("\n"))if(b.safe(u))marks.add(u);
  int addedMarks=0;
  JSONArray cloudMarks=root.optJSONArray("marks");
  if(cloudMarks!=null){
   for(int i=0;i<cloudMarks.length();i++){
    JSONObject e=cloudMarks.optJSONObject(i);
    if(e==null)continue;
    String u=e.optString("url");
    if(u.length()<8192&&!MediaLinks.transientUrl(u)&&b.safe(u)&&!u.contains("\n")&&!u.contains("\r")){
     if(marks.size()>=5000&&!marks.contains(u))continue;
     boolean isNew=marks.add(u);
     if(isNew)addedMarks++;
     String name=isNew?"":LibraryInfo.name(u),folder=isNew?"":LibraryInfo.folder(u);
     if(isNew||name.isEmpty()||folder.isEmpty())
      LibraryInfo.store(edit,u,name.isEmpty()?e.optString("name"):name,folder.isEmpty()?e.optString("folder"):folder);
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
  int addedShortcuts=0;
  JSONArray cloudShortcuts=root.optJSONArray("homeShortcuts");
  if(cloudShortcuts!=null){
   Map<String,RecentSites.Site> mergedShortcuts=new LinkedHashMap<>();
   for(RecentSites.Site s:RecentSites.saved())mergedShortcuts.put(s.url,s);
   for(int i=0;i<cloudShortcuts.length()&&mergedShortcuts.size()<40;i++){
    JSONObject o=cloudShortcuts.optJSONObject(i);
    if(o==null)continue;
    URI parsed=RecentSites.parse(o.optString("url"));
    String norm=RecentSites.normalizeUrl(parsed);
    String n=o.optString("name").trim();
    if(!n.isEmpty()&&parsed!=null&&norm.length()<2048&&!MediaLinks.transientUrl(norm)&&!mergedShortcuts.containsKey(norm)){
     mergedShortcuts.put(norm,new RecentSites.Site(norm,n,o.optBoolean("pin")));
     addedShortcuts++;
    }
   }
   JSONArray outShortcuts=new JSONArray();
   for(RecentSites.Site s:mergedShortcuts.values())
    outShortcuts.put(new JSONObject().put("url",s.url).put("name",s.name).put("pin",s.pin));
   edit.putString(RecentSites.KEY,outShortcuts.toString());
  }

  JSONObject settings=root.optJSONObject("settings");
  if(settings!=null){
   String[] boolKeys={"fastBack","images","reduce","autobar","saveHistory","block","blockAggressive","blockPopups","vpnOnly","fill","notify","backgroundDownloads","askDownloadExit","resumeInterrupted","downloadControls","reconnect","wifi","charging","updates"};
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
  return "Restored "+addedMarks+" bookmarks, "+addedShortcuts+" shortcuts, "+addedHistory+" history items";
 }

 static void saveSession(Context c,String uid,String email,String idToken,String refreshToken,long expiresIn){
  saveSession(c,uid,email,idToken,refreshToken,expiresIn,store(c).getString("provider","password"),store(c).getString("displayName",""));
 }

 static void saveSession(Context c,String uid,String email,String idToken,String refreshToken,long expiresIn,String provider,String displayName){
  long exp=System.currentTimeMillis()+Math.max(60,expiresIn-60)*1000L;
  SharedPreferences.Editor ed=store(c).edit()
   .putString("uid",uid)
   .putString("email",email)
   .putString("idToken",idToken)
   .putString("refreshToken",refreshToken)
   .putLong("expiresAt",exp);
  if(provider!=null&&!provider.isEmpty())ed.putString("provider",provider);
  if(displayName!=null)ed.putString("displayName",displayName);
  ed.apply();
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
  if(code==null)return "Cloud request failed. Check your internet connection.";
  if(code.contains("EMAIL_EXISTS"))return "An account with this email already exists. Switch to Sign in.";
  if(code.contains("INVALID_LOGIN_CREDENTIALS")||code.contains("INVALID_PASSWORD")||code.contains("EMAIL_NOT_FOUND"))return "Incorrect email or password.";
  if(code.contains("WEAK_PASSWORD"))return "Password is too weak (use at least 6 characters).";
  if(code.contains("INVALID_EMAIL"))return "Enter a valid email address.";
  if(code.contains("USER_DISABLED"))return "This account has been disabled.";
  if(code.contains("TOO_MANY_ATTEMPTS"))return "Too many attempts. Please wait a moment and try again.";
  if(code.contains("OPERATION_NOT_ALLOWED"))return "This sign-in method is not enabled on the cloud server.";
  if(code.contains("INVALID_IDP_RESPONSE")||code.contains("INVALID_CREDENTIAL"))return "Google token expired or rejected. Please try Continue with Google again.";
  if(code.contains("CREDENTIAL_TOO_OLD_LOGIN_AGAIN")||code.contains("TOKEN_EXPIRED"))return "For security, please sign out and sign in again first.";
  if(code.contains("SIGN_IN_REQUIRED"))return "Session expired. Please sign in again.";
  return "Cloud request failed ("+code.replaceFirst(":.*","")+"). Check your connection.";
 }
}
