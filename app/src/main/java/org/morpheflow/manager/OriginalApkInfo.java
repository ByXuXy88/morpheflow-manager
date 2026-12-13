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
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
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
    private static final long MAX_BYTES = 512L * 1024 * 1024;
    private static final int MAX_ENTRIES = 100_000;
    private static final int MAX_APKS = 256;

    static JSONObject inspect(Context context, Uri uri, String expectedPackage) throws Exception {
        File copy = File.createTempFile("morpheflow-original-", ".apk", context.getCacheDir());
        try {
            try (InputStream input = context.getContentResolver().openInputStream(uri)) {
                if (input == null) throw new IllegalArgumentException("No se pudo abrir el archivo seleccionado.");
                copyLimited(input, copy, MAX_BYTES);
            }
            try (ZipFile zip = new ZipFile(copy)) {
                if (zip.getEntry("AndroidManifest.xml") != null) {
                    return inspectApk(context, copy).put("hasNativeLibraries", hasNative(copy));
                }
                return inspectBundle(context, zip, expectedPackage);
            } catch (ZipException error) {
                throw new IllegalArgumentException("El archivo está dañado o no es un APK, XAPK o APKM compatible.", error);
            }
        } finally {
            copy.delete();
        }
    }

    private static JSONObject inspectBundle(Context context, ZipFile zip, String expectedPackage) throws Exception {
        if (zip.size() > MAX_ENTRIES) throw new IllegalArgumentException("El archivo tiene demasiadas entradas.");
        List<ZipEntry> apks = new ArrayList<>();
        List<ZipEntry> bases = new ArrayList<>();
        Enumeration<? extends ZipEntry> entries = zip.entries();
        while (entries.hasMoreElements()) {
            ZipEntry entry = entries.nextElement();
            String path = entry.getName();
            String name = path.substring(path.lastIndexOf('/') + 1).toLowerCase(Locale.ROOT);
            if (entry.isDirectory() || !name.endsWith(".apk")) continue;
            apks.add(entry);
            if (name.equals("base.apk") || name.equals(expectedPackage.toLowerCase(Locale.ROOT) + ".apk")) {
                bases.add(entry);
            }
            if (apks.size() > MAX_APKS) throw new IllegalArgumentException("El archivo contiene demasiados APK.");
        }
        if (apks.isEmpty()) throw new IllegalArgumentException("El archivo no contiene APK legibles. Selecciona un APK, XAPK o APKM compatible.");
        if (bases.size() != 1 && apks.size() != 1) {
            throw new IllegalArgumentException("No se pudo identificar un único APK base dentro del archivo.");
        }
        ZipEntry base = apks.size() == 1 ? apks.get(0) : bases.get(0);
        File part = File.createTempFile("morpheflow-part-", ".apk", context.getCacheDir());
        try {
            long remaining = MAX_BYTES - copyEntry(zip, base, part, MAX_BYTES);
            JSONObject original = inspectApk(context, part);
            boolean nativeLibraries = hasNative(part);
            for (ZipEntry apk : apks) {
                if (apk == base) continue;
                remaining -= copyEntry(zip, apk, part, remaining);
                nativeLibraries |= hasNative(part);
            }
            return original.put("hasNativeLibraries", nativeLibraries);
        } finally {
            part.delete();
        }
    }

    private static long copyEntry(ZipFile zip, ZipEntry entry, File target, long limit) throws Exception {
        if (entry.getSize() > limit) throw new IllegalArgumentException("Los APK del archivo superan el límite de 512 MB.");
        try (InputStream input = zip.getInputStream(entry)) {
            return copyLimited(input, target, limit);
        }
    }

    private static long copyLimited(InputStream input, File target, long limit) throws Exception {
        try (FileOutputStream output = new FileOutputStream(target)) {
            byte[] buffer = new byte[65536];
            long size = 0;
            int count;
            while ((count = input.read(buffer)) != -1) {
                if (Thread.currentThread().isInterrupted()) throw new java.io.InterruptedIOException();
                size += count;
                if (size > limit) throw new IllegalArgumentException("El archivo supera el límite de 512 MB.");
                output.write(buffer, 0, count);
            }
            return size;
        }
    }

    private static JSONObject inspectApk(Context context, File apk) throws Exception {
        // Some Android versions collect archive certificates only when GET_SIGNATURES is also requested.
        PackageInfo info = context.getPackageManager().getPackageArchiveInfo(apk.getAbsolutePath(),
            flags() | PackageManager.GET_SIGNATURES);
        if (info == null) throw new IllegalArgumentException("No se pudo leer el APK base del archivo seleccionado.");
        if (info.applicationInfo != null) {
            info.applicationInfo.sourceDir = apk.getAbsolutePath();
            info.applicationInfo.publicSourceDir = apk.getAbsolutePath();
        }
        return metadata(info).put("name", label(context, info));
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
