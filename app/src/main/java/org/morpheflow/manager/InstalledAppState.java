package org.morpheflow.manager;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;
import java.security.MessageDigest;
import org.json.JSONObject;

/** Installation evidence only; it does not claim a running service or the latest published APK. */
final class InstalledAppState {
    final int state;
    final String label;
    private InstalledAppState(int state,String label){this.state=state;this.label=label;}
    static InstalledAppState inspect(Context context,JSONObject profile){
        try {
            PackageManager manager=context.getPackageManager();
            PackageInfo info=manager.getPackageInfo(AutomationProfile.installedPackage(profile),Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES);
            Signature[] signatures=Build.VERSION.SDK_INT>=28?(info.signingInfo==null?null:info.signingInfo.getApkContentsSigners()):info.signatures;
            String version=info.versionName==null?"":info.versionName;
            if(signatures==null||signatures.length!=1)return new InstalledAppState(0,"○ Instalada · firma sin verificar");
            String expected=profile.optString("expectedPatchedCertificate");
            if(!expected.matches("(?i)[0-9a-f]{64}"))return new InstalledAppState(0,"○ Instalada · falta verificar la firma del perfil");
            String actual=hex(MessageDigest.getInstance("SHA-256").digest(signatures[0].toByteArray()));
            if(!actual.equalsIgnoreCase(expected))return new InstalledAppState(-1,"✕ Firma instalada diferente · revisa antes de actualizar");
            return new InstalledAppState(1,"✓ Instalada "+version+" · firma compatible");
        } catch(PackageManager.NameNotFoundException e){return new InstalledAppState(0,"○ No se detecta una instalación de esta app");}
        catch(Exception e){return new InstalledAppState(0,"○ Instalación sin verificar");}
    }
    private static String hex(byte[] data){StringBuilder value=new StringBuilder();for(byte b:data)value.append(String.format(java.util.Locale.ROOT,"%02x",b&255));return value.toString();}
}
