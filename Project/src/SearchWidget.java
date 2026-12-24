package io.nodi.browser;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.widget.RemoteViews;

public class SearchWidget extends AppWidgetProvider {
 public void onUpdate(Context c,AppWidgetManager m,int[] ids){
  String pkg=c.getPackageName();
  RemoteViews view=new RemoteViews(pkg,c.getResources().getIdentifier("widget","layout",pkg));
  for(String key:new String[]{"search","download"}){
   int id=c.getResources().getIdentifier(key,"id",pkg);
   Intent i=new Intent(c,Browser.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
   i.putExtra(key.equals("search")?"quickSearch":"files",true);
   view.setOnClickPendingIntent(id,PendingIntent.getActivity(c,id,i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT));
  }
  for(int id:ids)m.updateAppWidget(id,view);
 }
}
