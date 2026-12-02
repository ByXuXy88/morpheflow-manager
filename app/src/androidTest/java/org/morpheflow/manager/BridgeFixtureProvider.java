package org.morpheflow.manager;

import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.*;
import android.provider.DocumentsContract;
import org.json.*;
import java.io.*;
import java.util.*;

/** Test APK only: synthetic documents in RAM, restricted to the target/test UID. */
public final class BridgeFixtureProvider extends ContentProvider {
    static final String AUTH="org.morpheflow.manager.test.bridge";
    private JSONArray files=new JSONArray(),opened=new JSONArray();private boolean denied;
    private void caller(){int uid=Binder.getCallingUid();if(uid==android.os.Process.myUid())return;try{if(uid==getContext().getPackageManager().getApplicationInfo("org.morpheflow.manager",0).uid)return;}catch(Exception ignored){}throw new SecurityException("Fixture is private to the test target");}
    @Override public boolean onCreate(){return true;}
    @Override public synchronized Bundle call(String method,String arg,Bundle extras){caller();Bundle out=new Bundle();try{if(method.equals("set")){files=new JSONArray(extras.getString("files","[]"));denied=extras.getBoolean("deny",false);opened=new JSONArray();}else if(method.equals("opened"))out.putString("names",opened.toString());else throw new IllegalArgumentException();return out;}catch(JSONException e){throw new IllegalArgumentException("Invalid fixture");}}
    private JSONObject file(String id){for(int i=0;i<files.length();i++){JSONObject f=files.optJSONObject(i);if(f!=null&&f.optString("id").equals(id))return f;}throw new IllegalArgumentException("Missing fixture");}
    @Override public synchronized Cursor query(Uri uri,String[] projection,String selection,String[] args,String sort){caller();if(denied)throw new SecurityException("Fixture permission revoked");MatrixCursor result=new MatrixCursor(projection);boolean children=uri.getPath().endsWith("/children");
        if(children)for(int i=0;i<files.length();i++)row(result,projection,files.optJSONObject(i));else row(result,projection,file(DocumentsContract.getDocumentId(uri)));return result;}
    private void row(MatrixCursor cursor,String[] columns,JSONObject f){Object[] row=new Object[columns.length];for(int i=0;i<columns.length;i++){switch(columns[i]){case DocumentsContract.Document.COLUMN_DOCUMENT_ID:row[i]=f.optString("id");break;case DocumentsContract.Document.COLUMN_DISPLAY_NAME:row[i]=f.optString("name");break;case DocumentsContract.Document.COLUMN_SIZE:row[i]=f.has("size")?f.optLong("size"):f.optString("text").getBytes(java.nio.charset.StandardCharsets.UTF_8).length;break;case DocumentsContract.Document.COLUMN_LAST_MODIFIED:row[i]=f.optLong("modified",1);break;default:row[i]=null;}}cursor.addRow(row);}
    @Override public synchronized ParcelFileDescriptor openFile(Uri uri,String mode) throws FileNotFoundException {caller();if(denied)throw new SecurityException("Fixture permission revoked");if(!mode.equals("r"))throw new SecurityException("Read-only fixture");JSONObject f=file(DocumentsContract.getDocumentId(uri));opened.put(f.optString("name"));byte[] bytes=f.optString("text").getBytes(java.nio.charset.StandardCharsets.UTF_8);
        try{ParcelFileDescriptor[] pipe=ParcelFileDescriptor.createPipe();new Thread(()->{try(OutputStream out=new ParcelFileDescriptor.AutoCloseOutputStream(pipe[1])){out.write(bytes);}catch(IOException ignored){}}).start();return pipe[0];}catch(IOException e){throw new FileNotFoundException("Fixture pipe failed");}}
    @Override public String getType(Uri uri){caller();return "application/json";}
    @Override public Uri insert(Uri uri,ContentValues values){throw new UnsupportedOperationException();}
    @Override public int update(Uri uri,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
    @Override public int delete(Uri uri,String s,String[] a){throw new UnsupportedOperationException();}
}
