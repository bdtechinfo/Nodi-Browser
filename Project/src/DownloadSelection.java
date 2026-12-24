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
  LinearLayout bar=b.box(true);bar.setPadding(b.dp(4),0,b.dp(4),0);parent.addView(bar);
  summary=b.label("",12,b.muted);summary.setPadding(b.dp(4),0,0,0);if(b.largeText()){
   parent.addView(summary,0);bar.setGravity(android.view.Gravity.END);
  }else b.cell(bar,summary);
  all=b.btn("Select all",()->{
   if(selected.containsAll(visible)){selected.clear();selecting=false;}
   else {selected.addAll(visible);selecting=true;}
   refresh();
  });
  all.setTag("selectAll");all.setTextColor(b.blue);all.setBackground(b.control(0,12));all.setMinHeight(b.dp(48));bar.addView(all);
  delete=b.glyph("trash","Delete selected",this::confirm);delete.setTag("deleteSelected");
  delete.setImageDrawable(b.icon("trash",20,0xffffbca9));bar.addView(delete);
  done=b.glyph("close","Cancel selection",()->{clear();refresh();});bar.addView(done);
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
   CheckBox check=new CheckBox(b);check.setButtonTintList(ColorStateList.valueOf(b.blue));
   check.setClickable(false);check.setFocusable(false);check.setChecked(selected.contains(task));
   row.addView(check);row.setSelected(check.isChecked());
   check.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
   row.setAccessibilityDelegate(new View.AccessibilityDelegate(){
    public void onInitializeAccessibilityNodeInfo(View view,android.view.accessibility.AccessibilityNodeInfo info){
     super.onInitializeAccessibilityNodeInfo(view,info);
     info.setClassName("android.widget.CheckBox");info.setCheckable(true);info.setChecked(check.isChecked());
    }
   });
   if(check.isChecked())row.setBackground(b.control(0xff374741,14));
  }else ListUi.end(b,row,"next",b.muted);
  row.setOnLongClickListener(v->{toggle(task);return true;});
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
