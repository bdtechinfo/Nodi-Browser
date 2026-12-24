package io.nodi.browser;
import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import java.io.*;

/** Only the verified APK can be shared with the system installer. */
public final class UpdateFile extends ContentProvider {
 static final Uri URI=Uri.parse("content://io.nodi.browser.update/release.apk");
 static final String MIME="application/vnd.android.package-archive";
 static File apk(Context c){return new File(c.getCacheDir(),"verified-release.apk");}
 public boolean onCreate(){return true;}
 public String getType(Uri u){return URI.equals(u)?MIME:null;}
 public ParcelFileDescriptor openFile(Uri u,String mode)throws FileNotFoundException{
  if(!URI.equals(u)||!"r".equals(mode))throw new FileNotFoundException();
  return ParcelFileDescriptor.open(apk(getContext()),ParcelFileDescriptor.MODE_READ_ONLY);
 }
 public Cursor query(Uri u,String[] columns,String a,String[] b,String order){
  if(!URI.equals(u))return null;
  if(columns==null)columns=new String[]{"_display_name","_size"};
  MatrixCursor cursor=new MatrixCursor(columns);
  MatrixCursor.RowBuilder row=cursor.newRow();
  for(String key:columns)row.add("_display_name".equals(key)?"Nodi.apk":"_size".equals(key)?apk(getContext()).length():null);
  return cursor;
 }
 public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
 public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
 public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
}
