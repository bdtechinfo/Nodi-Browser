package io.nodi.browser;

import android.app.Dialog;
import android.content.res.ColorStateList;
import android.view.*;
import android.webkit.WebView;
import android.widget.*;
import java.util.Locale;
import org.json.JSONArray;

/** Controls for the active in-page player. Stop observing when the sheet closes. */
final class VideoPanel {
 final Browser b;
 final WebView owner;
 final Dialog dialog;
 final TextView time,mute,loop,speed;
 final SeekBar seek;
 final ImageButton play;
 final SettingsPanel.Knob muteKnob,loopKnob;
 double duration,rate=1;
 boolean dragging,hasVideo;
 final Runnable poll=this::refresh;
 private int generation;
 void stopPolling(){generation++;b.clock.removeCallbacks(poll);}
 void schedule(long delay){
  stopPolling();
  if(b.appVisible&&dialog.isShowing()&&owner==b.web)b.clock.postDelayed(poll,delay);
 }

 VideoPanel(Browser browser){
  b=browser;owner=b.web;
  LinearLayout body=b.box(false);int pad=b.dp(14);body.setPadding(pad,b.dp(10),pad,pad);
  ScrollView scroll=new ScrollView(b);scroll.addView(body);dialog=b.sheet(scroll);
  LinearLayout head=b.box(true);b.cell(head,b.label("Video controls",20,b.ink));
  head.addView(b.glyph("close","Close",dialog::dismiss));body.addView(head);
  LinearLayout transport=b.box(false);transport.setBackground(b.bg(b.panel,18));
  transport.setPadding(pad,b.dp(10),pad,pad);body.addView(transport);
  time=b.label("Play a video on this page first",14,b.muted);time.setGravity(Gravity.CENTER);transport.addView(time);
  seek=new SeekBar(b);seek.setMax(1000);seek.setEnabled(false);seek.setContentDescription("Video position");
  seek.setProgressTintList(ColorStateList.valueOf(b.blue));seek.setThumbTintList(ColorStateList.valueOf(b.blue));
  transport.addView(seek,-1,b.dp(48));
  seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   public void onProgressChanged(SeekBar bar,int value,boolean user){
    if(user)time.setText(stamp(duration*value/1000)+" / "+stamp(duration));
   }
   public void onStartTrackingTouch(SeekBar bar){dragging=true;}
   public void onStopTrackingTouch(SeekBar bar){dragging=false;b.videoControl(6,duration*bar.getProgress()/1000);schedule(80);}
  });
  LinearLayout controls=b.box(true);transport.addView(controls);
  Button back=b.btn("−10 s",()->{b.videoControl(1,1);refresh();});back.setContentDescription("Back 10 seconds");b.cell(controls,back);
  play=b.glyph("play","Play or pause",()->{b.videoControl(0,1);schedule(80);});play.setBackground(b.control(0xff394944,16));b.cell(controls,play);
  Button forward=b.btn("+10 s",()->{b.videoControl(2,1);refresh();});forward.setContentDescription("Forward 10 seconds");b.cell(controls,forward);
  LinearLayout group=ListUi.section(b,body,"PLAYBACK",SettingsPanel.LAVENDER);
  LinearLayout muteRow=ListUi.row(b,group,SettingsPanel.LAVENDER,"sound","Mute",null);
  mute=b.label("",12,b.muted);mute.setVisibility(View.GONE);muteRow.addView(mute);
  final SettingsPanel.Knob[] mk=new SettingsPanel.Knob[1];
  mk[0]=SettingsPanel.attachKnob(b,muteRow,"videoMute","Mute",null,false,on->{
   if(!hasVideo){mk[0].set(false);b.toast("Play a video first");return;}
   b.videoControl(3,1);refresh();
  });
  muteKnob=mk[0];
  LinearLayout loopRow=ListUi.row(b,group,SettingsPanel.LAVENDER,"loop","Loop",null);
  loop=b.label("",12,b.muted);loop.setVisibility(View.GONE);loopRow.addView(loop);
  final SettingsPanel.Knob[] lk=new SettingsPanel.Knob[1];
  lk[0]=SettingsPanel.attachKnob(b,loopRow,"videoLoop","Loop",null,false,on->{
   if(!hasVideo){lk[0].set(false);b.toast("Play a video first");return;}
   b.videoControl(4,1);refresh();
  });
  loopKnob=lk[0];
  speed=option(group,"speed","Playback speed",()->ListUi.pick(b,"Playback speed","speed",
   new String[]{"0.5×","1×","1.5×","2×"},rate>=0.5&&rate<=2&&rate*2==Math.floor(rate*2)?(int)(rate*2)-1:-1,i->{b.videoControl(5,(i+1)*0.5);refresh();}));
  option(group,"expand","Picture in picture",()->{dialog.dismiss();b.pip();});
  b.activeVideoPanel=this;
  dialog.setOnDismissListener(d->{stopPolling();b.unregisterDialog(dialog);if(b.activeVideoPanel==this)b.activeVideoPanel=null;});
  refresh();
 }
 TextView option(LinearLayout group,String icon,String name,Runnable action){
  LinearLayout row=ListUi.row(b,group,SettingsPanel.LAVENDER,icon,name,null);
  TextView value=b.label("",13,b.blue);row.addView(value);ListUi.end(b,row,"next",b.muted);
  row.setOnClickListener(v->action.run());return value;
 }
 static String stamp(double seconds){
  long n=(long)Math.max(0,seconds);
  return n>=3600?String.format(Locale.ROOT,"%d:%02d:%02d",n/3600,n/60%60,n%60):String.format(Locale.ROOT,"%02d:%02d",n/60,n%60);
 }
 void refresh(){
  stopPolling();
  int request=generation;
  if(!dialog.isShowing()||b.isDestroyed()||b.isFinishing())return;
  if(owner!=b.web){dialog.dismiss();return;}
  if(!b.appVisible)return;
  owner.evaluateJavascript("typeof window.__nodiState==='function' && window.__nodiState()",raw->{
   if(request!=generation||!dialog.isShowing()||b.isDestroyed()||b.isFinishing()||!b.appVisible||owner!=b.web)return;
   boolean activePlaying=!dragging&&render(raw);
   if(activePlaying)schedule(750);
  });
 }
 boolean render(String raw){
  try{
   if(raw==null||"null".equals(raw)||"false".equals(raw)||raw.length()>256)throw new IllegalArgumentException();
   JSONArray state=new JSONArray(raw);
   double elapsed=state.getDouble(0),length=state.getDouble(1);
   boolean paused=state.getBoolean(2),silent=state.getBoolean(3),repeat=state.getBoolean(4);
   rate=state.getDouble(5);duration=length;hasVideo=true;
   time.setText(stamp(elapsed)+(duration>0?" / "+stamp(duration):"  ·  Live"));
   seek.setEnabled(duration>0);seek.setProgress(duration>0?(int)(1000*elapsed/duration):0);
   play.setImageDrawable(b.icon(paused?"play":"pause",21,b.blue));play.setContentDescription(paused?"Play":"Pause");
   mute.setText(silent?"On":"Off");loop.setText(repeat?"On":"Off");
   muteKnob.set(silent);loopKnob.set(repeat);
   speed.setText((rate==1?"1":rate==2?"2":Double.toString(rate))+"×");
   return !paused;
  }catch(Exception unavailable){
   hasVideo=false;duration=0;seek.setEnabled(false);seek.setProgress(0);time.setText("Play a video on this page first");
   play.setImageDrawable(b.icon("play",21,b.blue));play.setContentDescription("Play or pause");
   mute.setText("");loop.setText("");muteKnob.set(false);loopKnob.set(false);speed.setText("");
   return false;
  }
 }
}
