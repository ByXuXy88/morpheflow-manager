package org.morpheflow.manager;

import android.app.job.*;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import org.json.*;
import java.io.*;
import java.nio.*;
import java.nio.charset.*;
import java.util.*;

/** Read-only SAF bridge. Public source manifests use no credentials; raw backups are not persisted. */
final class MorpheBridge {
    static final int JOB=60201;
    private static final Object SCAN_LOCK=new Object();
    private static final java.util.concurrent.atomic.AtomicBoolean queued=new java.util.concurrent.atomic.AtomicBoolean();
    static final String PREFS="morphe_bridge",PREFIX="morphe_settings_backup-";
    private static final java.util.concurrent.ExecutorService foreground=java.util.concurrent.Executors.newSingleThreadExecutor();
    static SharedPreferences prefs(Context context){return context.getSharedPreferences(PREFS,0);}
    static boolean connected(Context context){return !prefs(context).getString("folder","").isEmpty();}
    static boolean backupName(String name){return name!=null&&name.matches("morphe_settings_backup-\\d{4}-\\d{2}-\\d{2}-\\d{6}\\.json");}
    static synchronized void connect(Context context,Uri folder) throws Exception {
        if(!DocumentsContract.isTreeUri(folder)||!"content".equals(folder.getScheme()))throw new IllegalArgumentException("Elige una carpeta mediante el selector de Android.");
        context.getContentResolver().takePersistableUriPermission(folder,Intent.FLAG_GRANT_READ_URI_PERMISSION);
        SharedPreferences p=prefs(context);String old=p.getString("folder","");
        p.edit().putString("folder",folder.toString()).remove("last_file").remove("choices").remove("issues").putString("state","waiting").commit();
        if(!old.isEmpty()&&!old.equals(folder.toString()))try{context.getContentResolver().releasePersistableUriPermission(Uri.parse(old),Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}
        schedule(context);
    }
    static void disconnect(Context context){synchronized(MorpheBridge.class){SharedPreferences p=prefs(context);String old=p.getString("folder","");p.edit().remove("folder").remove("choices").remove("issues").remove("last_file").putString("state","off").commit();context.getSystemService(JobScheduler.class).cancel(JOB);if(!old.isEmpty())try{context.getContentResolver().releasePersistableUriPermission(Uri.parse(old),Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}}}
    static void schedule(Context context){if(!connected(context))return;JobScheduler scheduler=context.getSystemService(JobScheduler.class);if(scheduler.getPendingJob(JOB)==null||scheduler.getPendingJob(JOB).getNetworkType()!=JobInfo.NETWORK_TYPE_ANY)scheduler.schedule(new JobInfo.Builder(JOB,new ComponentName(context,MorpheBridgeJob.class)).setPeriodic(15*60*1000L).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).build());}
    static void refreshInBackground(Context context){Context app=context.getApplicationContext();if(connected(app)){schedule(app);if(queued.compareAndSet(false,true))foreground.execute(()->{try{scan(app);MorpheFollow.sync(app);}finally{queued.set(false);}});}}
    static void ignore(Context context,String pkg,boolean ignore){synchronized(MorpheBridge.class){Set<String> set=new HashSet<>(prefs(context).getStringSet("ignored",Collections.emptySet()));if(ignore)set.add(pkg);else set.remove(pkg);prefs(context).edit().putStringSet("ignored",set).commit();}}
    static JSONArray choices(Context context){try{return new JSONArray(prefs(context).getString("choices","[]"));}catch(Exception e){return new JSONArray();}}
    static JSONArray issues(Context context){try{return new JSONArray(prefs(context).getString("issues","[]"));}catch(Exception e){return new JSONArray();}}
    static final class FileEntry {final String id,name;final long size,modified;FileEntry(String i,String n,long s,long m){id=i;name=n;size=s;modified=m;}}
    static void scan(Context context){scan(context,prefs(context));}
    static void scan(Context context,SharedPreferences state){synchronized(SCAN_LOCK){scanLocked(context,state);}}
    private static void scanLocked(Context context,SharedPreferences state){
        String selected=state.getString("folder","");if(selected.isEmpty())return;String result="ready",stage="listing",errorClass="",errorLocation="";
        try{
            Uri tree=Uri.parse(selected),children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,DocumentsContract.getTreeDocumentId(tree));List<FileEntry> files=new ArrayList<>();
            String[] columns={DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_SIZE,DocumentsContract.Document.COLUMN_LAST_MODIFIED};
            try(Cursor c=context.getContentResolver().query(children,columns,null,null,null)){
                if(c==null)throw new IOException();int inspected=0;
                while(c.moveToNext()){if(++inspected>256)throw new IllegalArgumentException();String name=c.getString(1);if(backupName(name))files.add(new FileEntry(c.getString(0),name,c.isNull(2)?-1:c.getLong(2),c.isNull(3)?0:c.getLong(3)));}
            }
            files.sort((a,b)->b.name.compareTo(a.name));
            if(files.isEmpty())result="waiting";
            else{
                FileEntry latest=files.get(0);String previous=state.getString("last_file","");
                if(!previous.isEmpty()&&latest.name.compareTo(previous)<0)result="older";
                else{
                    stage="reading";if(latest.size>1048576)throw new IllegalArgumentException();Uri document=DocumentsContract.buildDocumentUriUsingTree(tree,latest.id);byte[] bytes;
                    try(InputStream input=context.getContentResolver().openInputStream(document);ByteArrayOutputStream output=new ByteArrayOutputStream()){
                        if(input==null)throw new IOException();byte[] buffer=new byte[8192];int count;while((count=input.read(buffer))!=-1){if(output.size()+count>1048576)throw new IllegalArgumentException();output.write(buffer,0,count);}bytes=output.toByteArray();
                    }
                    try(Cursor current=context.getContentResolver().query(document,new String[]{DocumentsContract.Document.COLUMN_SIZE,DocumentsContract.Document.COLUMN_LAST_MODIFIED},null,null,null)){
                        if(current==null||!current.moveToFirst())throw new IOException();long size=current.isNull(0)?-1:current.getLong(0),modified=current.isNull(1)?0:current.getLong(1);
                        if((latest.size>=0&&bytes.length!=latest.size)||(size>=0&&size!=bytes.length)||(latest.modified!=0&&modified!=latest.modified))throw new IOException();
                    }
                    stage="parsing";String text=StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();Map<String,String> resolved=new HashMap<>();JSONObject snapshot=BridgeSelections.snapshot(text,source->{if(resolved.containsKey(source)){String value=resolved.get(source);if(value.isEmpty())throw new IOException();return value;}try{String value=PatchSourceResolver.resolve(context,source,false);resolved.put(source,value);return value;}catch(Exception failure){resolved.put(source,"");throw failure;}});JSONArray clean=snapshot.getJSONArray("choices"),issues=snapshot.getJSONArray("issues");
                    synchronized(MorpheBridge.class){if(!selected.equals(state.getString("folder","")))return;
                    state.edit().putString("choices",clean.toString()).putString("issues",issues.toString()).putString("last_file",latest.name).putLong("last_success",System.currentTimeMillis()).commit();}result=issues.length()>0?"review":clean.length()==0?"empty":"ready";
                }
            }
        }catch(SecurityException e){result="permission";}catch(Exception e){result="incomplete";errorClass=e.getClass().getSimpleName();for(StackTraceElement frame:e.getStackTrace())if(frame.getClassName().startsWith("org.morpheflow.manager")){errorLocation=frame.getClassName()+":"+frame.getLineNumber();break;}}
        synchronized(MorpheBridge.class){if(selected.equals(state.getString("folder","")))state.edit().putString("state",result).putString("last_stage",stage).putString("last_error_class",errorClass).putString("last_error_location",errorLocation).putLong("last_check",System.currentTimeMillis()).commit();}
    }
    static int color(Context context){boolean dark=(context.getResources().getConfiguration().uiMode&48)==32;String state=prefs(context).getString("state","off");if(state.equals("ready")||state.equals("review")||state.equals("empty"))return dark?0xFFAFE2B1:0xFF216B2C;if(state.equals("permission"))return dark?0xFFFFB4AB:0xFFB3261E;if(state.equals("incomplete")||state.equals("older"))return dark?0xFFFFD180:0xFF805500;return new FlowStyle(context).muted;}
    static String label(Context context){
        switch(prefs(context).getString("state","off")){
            case "review":return "✓ Copia leída · "+choices(context).length()+" apps preparadas para revisar · "+issues(context).length()+" necesitan una revisión manual";
            case "ready":return "✓ Copia de Morphe leída · "+choices(context).length()+" apps con selecciones";
            case "empty":return "✓ Carpeta conectada · la copia todavía no contiene parches elegidos";
            case "waiting":return "○ Esperando la primera copia de Morphe";
            case "permission":return "✕ No se puede abrir la carpeta. Vuelve a elegirla";
            case "older":return "○ Solo hay una copia anterior. Se conserva la última selección válida";
            case "incomplete":return "○ No se pudo leer una copia completa y compatible. Se conserva la última selección válida";
            default:return "Conecta Morphe una sola vez para detectar tus selecciones";
        }
    }
}
