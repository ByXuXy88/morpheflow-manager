package org.morpheflow.manager;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.net.Uri;
import android.os.Build;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.security.MessageDigest;
import java.util.zip.ZipFile;

/** Public package/signing metadata only. No private app data or signing keys are read. */
final class OriginalApkInfo {
    private static int flags(){return Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES;}
    static JSONObject installed(Context context,String pkg) throws Exception {
        try{
            PackageInfo info=context.getPackageManager().getPackageInfo(pkg,flags());
            JSONObject result=metadata(info).put("name",label(context,info));
            boolean nativeCode=false;
            try{
                nativeCode=hasNative(new File(info.applicationInfo.sourceDir));
                if(info.applicationInfo.splitSourceDirs!=null)for(String split:info.applicationInfo.splitSourceDirs)nativeCode|=hasNative(new File(split));
            }catch(Exception ignored){nativeCode=true;}
            return result.put("hasNativeLibraries",nativeCode);
        }catch(PackageManager.NameNotFoundException e){return null;}
    }
    static JSONObject inspect(Context context,Uri uri) throws Exception {
        File copy=File.createTempFile("morpheflow-original-",".apk",context.getCacheDir());
        try{
            long size=0;
            try(InputStream input=context.getContentResolver().openInputStream(uri);FileOutputStream output=new FileOutputStream(copy)){
                if(input==null)throw new IllegalArgumentException("No se pudo abrir el archivo seleccionado.");
                byte[] buffer=new byte[65536];int count;
                while((count=input.read(buffer))!=-1){size+=count;if(size>536870912L)throw new IllegalArgumentException("El APK supera el límite de 512 MB.");output.write(buffer,0,count);}
            }
            // Android 9 and some later versions collect archive certificates only when
            // GET_SIGNATURES is also requested. metadata still requires current SigningInfo on API 28+.
            PackageInfo info=context.getPackageManager().getPackageArchiveInfo(copy.getAbsolutePath(),flags()|PackageManager.GET_SIGNATURES);
            if(info==null)throw new IllegalArgumentException("Selecciona un APK original. Los contenedores XAPK o APKM necesitan el APK base de su interior.");
            if(info.applicationInfo!=null){info.applicationInfo.sourceDir=copy.getAbsolutePath();info.applicationInfo.publicSourceDir=copy.getAbsolutePath();}
            return metadata(info).put("name",label(context,info)).put("hasNativeLibraries",hasNative(copy));
        }finally{
            if(copy.getCanonicalPath().startsWith(context.getCacheDir().getCanonicalPath()+File.separator))copy.delete();
        }
    }
    private static JSONObject metadata(PackageInfo info) throws Exception {
        Signature[] signers=Build.VERSION.SDK_INT>=28?(info.signingInfo==null?null:info.signingInfo.getApkContentsSigners()):info.signatures;
        if(signers==null||signers.length!=1)throw new IllegalArgumentException("No se pudo identificar una firma única para esta app.");
        JSONObject result=new JSONObject().put("package",info.packageName).put("versionName",info.versionName==null?"":info.versionName)
            .put("versionCode",Build.VERSION.SDK_INT>=28?info.getLongVersionCode():(info.versionCode&0xffffffffL))
            .put("targetSdk",info.applicationInfo==null?26:info.applicationInfo.targetSdkVersion).put("certificateSha256",digest(signers[0]))
            .put("checkedAt",java.time.Instant.now().toString());
        JSONArray history=new JSONArray();
        if(Build.VERSION.SDK_INT>=28&&info.signingInfo!=null&&info.signingInfo.getSigningCertificateHistory()!=null)
            for(Signature signature:info.signingInfo.getSigningCertificateHistory())history.put(digest(signature));
        result.put("certificateHistory",history);return result;
    }
    private static String label(Context context,PackageInfo info){
        try{String name=context.getPackageManager().getApplicationLabel(info.applicationInfo).toString().trim();if(!name.isEmpty()&&name.length()<=120&&!name.matches("(?s).*\\p{Cntrl}.*"))return name;}catch(Exception ignored){}
        return info.packageName;
    }
    private static String digest(Signature signature) throws Exception {
        byte[] bytes=MessageDigest.getInstance("SHA-256").digest(signature.toByteArray());StringBuilder out=new StringBuilder();
        for(byte b:bytes)out.append(String.format(java.util.Locale.ROOT,"%02x",b&255));return out.toString();
    }
    private static boolean hasNative(File apk) throws Exception {
        try(ZipFile zip=new ZipFile(apk)){java.util.Enumeration<? extends java.util.zip.ZipEntry> entries=zip.entries();int count=0;
            while(entries.hasMoreElements()){if(++count>100000)throw new IllegalArgumentException("El APK tiene demasiadas entradas.");String name=entries.nextElement().getName();if(name.startsWith("lib/")&&name.endsWith(".so"))return true;}
        }return false;
    }
}
