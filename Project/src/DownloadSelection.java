package io.nodi.browser;

import android.content.res.ColorStateList;
import android.net.Uri;
import android.view.View;
import android.widget.*;
import java.util.*;
import static io.nodi.browser.Transfers.*;

/** Selection is tied to the current search and category, never to row positions. */
final class DownloadSelection {
 final Browser b;
 final ArrayList<Task> visible=new ArrayList<>();
 final LinkedHashSet<Task> selected=new LinkedHashSet<>();
 final TextView summary;
 final Button all;
 final ImageButton delete,done;
 Runnable redraw;
 boolean selecting;
 int revision;

 DownloadSelection(Browser owner,LinearLayout parent){
  b=owner;
  LinearLayout bar=b.box(true);bar.setGravity(android.view.Gravity.CENTER_VERTICAL);bar.setPadding(b.dp(4),b.dp(2),b.dp(4),b.dp(4));parent.addView(bar);
  summary=b.label("",12,b.muted);summary.setPadding(b.dp(4),0,b.dp(6),0);if(b.largeText()){
   parent.addView(summary,0);bar.setGravity(android.view.Gravity.END);
  }else b.cell(bar,summary);
  all=b.compactPillBtn("tick",b.blue,0x1e6df2ce,0x386df2ce,"Select all",()->{
   if(selected.containsAll(visible)){selected.clear();selecting=false;}
   else {selected.addAll(visible);selecting=true;}
   refresh();
  });
  all.setTag("selectAll");bar.addView(all,b.wrapPillParams(6));
  delete=b.glyph("trash","Delete selected",this::confirm);delete.setTag("deleteSelected");
  delete.setMinimumWidth(b.dp(34));delete.setMinimumHeight(b.dp(34));delete.setPadding(b.dp(7),b.dp(7),b.dp(7),b.dp(7));
  delete.setBackground(b.pillControl(0x28ff7b72,0x44ff7b72,11));
  delete.setImageDrawable(b.icon("trash",15,0xffff7b72));bar.addView(delete,b.dp(34),b.dp(34));
  done=b.glyph("close","Cancel selection",()->{clear();refresh();});
  done.setMinimumWidth(b.dp(34));done.setMinimumHeight(b.dp(34));done.setPadding(b.dp(7),b.dp(7),b.dp(7),b.dp(7));
  LinearLayout.LayoutParams dlp=new LinearLayout.LayoutParams(b.dp(34),b.dp(34));dlp.leftMargin=b.dp(4);
  bar.addView(done,dlp);
  update();
 }
 void clear(){selected.clear();selecting=false;revision++;}
 void refresh(){revision++;if(redraw!=null)redraw.run();}
 void toggle(Task task){
  if(!visible.contains(task))return;
  selecting=true;if(!selected.add(task))selected.remove(task);
  if(selected.isEmpty())selecting=false;
  refresh();
 }
 void update(){
  selected.retainAll(new HashSet<>(visible));
  if(selected.isEmpty())selecting=false;
  summary.setText(selecting?selected.size()+" selected":b.size(b.getFilesDir().getUsableSpace())+" available");
  all.setVisibility(visible.isEmpty()?View.GONE:View.VISIBLE);
  all.setText(selecting&&selected.containsAll(visible)?"Deselect all":"Select all");
  delete.setVisibility(selecting?View.VISIBLE:View.GONE);done.setVisibility(selecting?View.VISIBLE:View.GONE);
 }
 void bind(LinearLayout row,Task task){
  if(task.deleting||task.cancel){row.setAlpha(.55f);return;}
  if(selecting){
   boolean isChecked=selected.contains(task);
   View check=b.selectionBadge(isChecked);
   LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(b.dp(18),b.dp(18));
   cp.rightMargin=b.dp(9);
   row.addView(check,0,cp);
   row.setSelected(isChecked);
   row.setAccessibilityDelegate(new View.AccessibilityDelegate(){
    public void onInitializeAccessibilityNodeInfo(View view,android.view.accessibility.AccessibilityNodeInfo info){
     super.onInitializeAccessibilityNodeInfo(view,info);
     info.setClassName("android.widget.CheckBox");info.setCheckable(true);info.setChecked(isChecked);
    }
   });
   if(isChecked)row.setBackground(b.pillControl(0x226df2ce,0x406df2ce,13));
  }else ListUi.end(b,row,"next",b.muted);
  row.setOnLongClickListener(v->{v.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);toggle(task);return true;});
  row.setOnClickListener(v->{if(selecting)toggle(task);else b.actions(task);});
 }
 void confirm(){
  if(selected.isEmpty())return;
  ArrayList<Task> batch=new ArrayList<>(selected);
  Set<Task> saved=new HashSet<>();
  for(Task t:batch)if(!t.uri.isEmpty())saved.add(t);
  int incomplete=batch.size()-saved.size();
  CheckBox files=new CheckBox(b);files.setText("Also delete saved files ("+saved.size()+")");
  String message="Remove "+batch.size()+(batch.size()==1?" item":" items")+" from Downloads?";
  if(incomplete>0)message+=" Unfinished downloads will be cancelled and partial files discarded. Items being saved will be kept.";
  if(!saved.isEmpty())message+=" Saved files stay on your device unless you check the box.";
  Prompt.Builder prompt=new Prompt.Builder(b).setTitle("Delete selected downloads?").setMessage(message);
  if(!saved.isEmpty())prompt.setView(files);
  prompt.setNegativeButton("Cancel",null).setPositiveButton("Delete",(dialog,which)->{
   clear();
   ArrayList<Task> disk=new ArrayList<>();int kept=0;
   for(Task t:batch){
    if(!tasks.contains(t)||t.deleting)continue;
    if("Saving".equals(t.status)||t.running&&!t.uri.isEmpty()){kept++;continue;}
    if(t.running){t.cancel=true;t.pause=true;t.status="Cancelling";continue;}
    if(!t.uri.isEmpty()&&files.isChecked()&&saved.contains(t)){
     t.deleting=true;disk.add(t);
    }else if(!forget(t))kept++;
   }
   if(kept>0)b.toast(kept+" could not be removed");
   refresh();
   if(!disk.isEmpty())new Thread(()->deleteFiles(disk),"Nodi-delete").start();
  }).show();
 }
 static boolean forget(Task t){
  if(t.part.exists()&&!t.part.delete())return false;
  t.remove=true;tasks.remove(t);prefs.edit().remove("job"+t.id).apply();return true;
 }
 void deleteFiles(List<Task> batch){
  Set<Task> removed=new HashSet<>();
  for(Task t:batch)try{
   if(b.getContentResolver().delete(Uri.parse(t.uri),null,null)>0)removed.add(t);
  }catch(RuntimeException denied){/* Retain the row when storage refuses deletion. */}
  b.runOnUiThread(()->{
   int errors=0;
   for(Task t:batch){
    t.deleting=false;
    if(!removed.contains(t)||!forget(t))errors++;
   }
   if(!b.isDestroyed()){
    if(errors>0)b.toast(errors+" files could not be deleted");
    refresh();
   }
  });
 }
}
