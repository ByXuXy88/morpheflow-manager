package org.morpheflow.manager;

import android.content.Context;
import android.content.pm.*;
import org.json.*;
import javax.net.ssl.HttpsURLConnection;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Read-only publication evidence; never infers installed patches from versionName alone. */
final class PublishedBuild {
    static JSONObject sourceState(JSONObject built,JSONObject latest)throws Exception{String version=GitHubClient.stablePatchBundleVersion(latest),digest="";JSONArray assets=latest.getJSONArray("assets");for(int i=0;i<assets.length();i++)if(assets.getJSONObject(i).optString("name").endsWith(".mpp"))digest=assets.getJSONObject(i).optString("digest");boolean sameVersion=version.replaceFirst("^v","").equals(built.getString("version").replaceFirst("^v",""));String state=!sameVersion?"version":!digest.matches("sha256:[a-fA-F0-9]{64}")||!built.optString("sha256").matches("[a-fA-F0-9]{64}")?"unknown":digest.equalsIgnoreCase("sha256:"+built.optString("sha256"))?"same":"bytes";return new JSONObject().put("version",version).put("state",state);}
    static boolean privateSource(JSONObject source){
        return source.has("localBundle")||"local".equals(source.optString("type"));
    }

    static JSONObject localSourceState(JSONObject built,JSONObject verified)throws Exception {
        String version=verified.getString("version"),state="unknown";
        if(built.has("localBundle")){
            JSONObject previous=PrivatePatchBundle.descriptor(built);
            if(previous.getString("sha256").equalsIgnoreCase(built.optString("sha256"))
                &&previous.getString("version").equals(built.optString("version"))){
                if(!version.equals(previous.getString("version")))state="version";
                else state=verified.getString("sha256").equals(previous.getString("sha256"))
                    &&verified.getString("metadataSha256").equals(previous.getString("metadataSha256"))?"same":"bytes";
            }
        }
        return new JSONObject().put("version",version).put("state",state);
    }

    static JSONObject configuredSource(JSONObject profile,String repository)throws Exception {
        JSONArray sources=BridgeSelections.profileSources(profile);
        for(int i=0;i<sources.length();i++){
            JSONObject source=sources.getJSONObject(i);
            if(repository.equalsIgnoreCase(source.optString("repository")))return source;
        }
        return new JSONObject();
    }

    static JSONObject latest(String repo,String filename,JSONObject profile,String token)throws Exception{
        AutomationProfile.filename(filename);
        return latestFromReleases(repo,filename,profile,token,releases(repo,token));
    }
    static JSONArray releases(String repo,String token)throws Exception{
        JSONArray out=new JSONArray();
        for(int page=1;page<=5;page++){JSONArray batch=new JSONArray(GitHubClient.read(repo,"/releases?per_page=30&page="+page,token));for(int i=0;i<batch.length();i++)out.put(batch.getJSONObject(i));if(batch.length()<30)break;}
        return out;
    }
    static JSONObject latestFromReleases(String repo,String filename,JSONObject profile,String token,JSONArray releases)throws Exception{
        AutomationProfile.filename(filename);String prefix=filename.substring(0,filename.length()-5)+"-";JSONObject newest=null;
        for(int i=0;i<releases.length();i++){JSONObject r=releases.getJSONObject(i);if(!r.optBoolean("draft")&&!r.optBoolean("prerelease")&&r.optString("tag_name").startsWith(prefix)&&(newest==null||r.optString("published_at").compareTo(newest.optString("published_at"))>0))newest=r;}
        if(newest==null)throw new IllegalArgumentException("No se encontró una publicación verificable de esta app. Consulta su compilación en GitHub.");
        JSONArray assets=newest.getJSONArray("assets");JSONObject asset=null;for(int i=0;i<assets.length();i++)if(assets.getJSONObject(i).optString("name").equals("manifest.json")){if(asset!=null)throw new IllegalArgumentException("Publicación ambigua.");asset=assets.getJSONObject(i);}
        if(asset==null||asset.optLong("id")<1||asset.optLong("size")>131072)throw new IllegalArgumentException("La publicación no tiene un informe de verificación compatible.");
        JSONObject manifest=download(repo,asset.getLong("id"),token);validate(profile,newest,manifest);return manifest;
    }
    static void validate(JSONObject profile,JSONObject release,JSONObject m)throws Exception{
        if(m.optInt("schemaVersion")!=2||!AutomationProfile.installedPackage(profile).equals(m.optString("package"))||!release.getString("tag_name").equals(m.optString("tag"))||!profile.optString("expectedPatchedCertificate").matches("[a-fA-F0-9]{64}")||!profile.optString("expectedPatchedCertificate").equalsIgnoreCase(m.optString("certificateSha256"))||!m.optString("sha256").matches("[a-fA-F0-9]{64}")||m.optLong("versionCode",0)<1||m.optString("version").isEmpty())throw new IllegalArgumentException("El informe no corresponde al paquete, firma o publicación de esta app.");
        String assetName=profile.optString("assetName");if(assetName.isEmpty()&&profile.optString("package").equals("com.reddit.frontpage"))assetName="Reddit.apk";
        boolean found=false;JSONArray assets=release.getJSONArray("assets");for(int i=0;i<assets.length();i++){JSONObject a=assets.getJSONObject(i);if(assetName.equals(a.optString("name"))){String digest=a.optString("digest");if(!digest.isEmpty()&&!digest.equalsIgnoreCase("sha256:"+m.getString("sha256")))throw new IllegalArgumentException("La huella del APK y su informe no coinciden.");found=true;}}if(!found)throw new IllegalArgumentException("No se encontró el APK de esta app en la publicación.");
        JSONArray sources=m.optJSONArray("patchSources");if(sources==null||sources.length()==0||sources.length()>8)throw new IllegalArgumentException("El informe no identifica las fuentes de parches.");for(int i=0;i<sources.length();i++){JSONObject s=sources.getJSONObject(i);if(GitHubClient.repository(s.optString("repository"))==null||s.optString("version").isEmpty())throw new IllegalArgumentException("Fuente no válida en el informe.");}
    }
    static boolean signedAssetUrl(String text){try{URI u=new URI(text);String host=u.getHost();return "https".equals(u.getScheme())&&u.getUserInfo()==null&&u.getFragment()==null&&(u.getPort()==-1||u.getPort()==443)&&host!=null&&(host.equals("release-assets.githubusercontent.com")||host.endsWith(".blob.core.windows.net"));}catch(Exception e){return false;}}
    private static JSONObject download(String repo,long id,String token)throws Exception{
        if(GitHubClient.repository(repo)==null||id<1)throw new IllegalArgumentException();URL url=new URL("https://api.github.com/repos/"+repo+"/releases/assets/"+id+"?download=1");
        HttpsURLConnection c=(HttpsURLConnection)url.openConnection();setup(c);c.setRequestProperty("Accept","application/octet-stream");if(token!=null&&!token.isEmpty())c.setRequestProperty("Authorization","Bearer "+token);
        try{int status=c.getResponseCode();if(status==200)return read(c);if(status!=302)throw new GitHubClient.GitHubFailure(status,GitHubClient.message(status));String redirect=c.getHeaderField("Location");if(!signedAssetUrl(redirect))throw new IllegalArgumentException("La descarga del informe no tiene un destino de GitHub compatible.");
            // A signed asset URL is temporary. No Authorization is forwarded, stored or logged.
            HttpsURLConnection asset=(HttpsURLConnection)new URL(redirect).openConnection();setup(asset);try{if(asset.getResponseCode()!=200)throw new IOException("No se pudo descargar el informe.");return read(asset);}finally{asset.disconnect();}
        }finally{c.disconnect();}
    }
    private static void setup(HttpsURLConnection c){c.setInstanceFollowRedirects(false);c.setUseCaches(false);c.setConnectTimeout(8000);c.setReadTimeout(8000);c.setRequestProperty("User-Agent","MorpheFlow-Manager-Android");}
    private static JSONObject read(HttpsURLConnection c)throws Exception{if(c.getContentLengthLong()>131072)throw new IOException("Informe demasiado grande.");try(InputStream input=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;long started=System.nanoTime();while((n=input.read(b))!=-1){if(out.size()+n>131072||System.nanoTime()-started>16000000000L)throw new IOException("Informe incompleto.");out.write(b,0,n);}String text=StandardCharsets.UTF_8.newDecoder().onMalformedInput(java.nio.charset.CodingErrorAction.REPORT).decode(java.nio.ByteBuffer.wrap(out.toByteArray())).toString();BridgeSelections.boundedJson(text);JSONTokener parser=new JSONTokener(text);Object value=parser.nextValue();if(!(value instanceof JSONObject)||parser.nextClean()!=0)throw new IOException("Informe no válido.");return (JSONObject)value;}}
    static JSONObject installed(Context context,JSONObject profile,JSONObject manifest)throws Exception{
        InstalledAppState identity=InstalledAppState.inspect(context,profile);if(identity.state!=1)return new JSONObject().put("state",identity.state==-1?"signature":"missing").put("label",identity.label);
        String installedPackage=AutomationProfile.installedPackage(profile);
        PackageInfo info=context.getPackageManager().getPackageInfo(installedPackage,0);ApplicationInfo app=info.applicationInfo;if(app==null||app.sourceDir==null)throw new IOException("No se puede leer el APK instalado.");
        if(app.splitSourceDirs!=null&&app.splitSourceDirs.length>0)return new JSONObject().put("state","splits").put("label","Instalación dividida: no se confirma su igualdad con un APK único");
        java.security.MessageDigest hash=java.security.MessageDigest.getInstance("SHA-256");long size=0;try(InputStream input=new FileInputStream(app.sourceDir)){byte[] b=new byte[131072];int n;while((n=input.read(b))!=-1){if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();if((size+=n)>2147483648L)throw new IOException("APK demasiado grande para esta comprobación.");hash.update(b,0,n);}}
        StringBuilder actual=new StringBuilder();for(byte b:hash.digest())actual.append(String.format(Locale.ROOT,"%02x",b&255));boolean same=actual.toString().equalsIgnoreCase(manifest.getString("sha256"));
        // Check the installed identity again: an update during hashing must never produce green.
        PackageInfo after=context.getPackageManager().getPackageInfo(installedPackage,0);if(info.lastUpdateTime!=after.lastUpdateTime||!app.sourceDir.equals(after.applicationInfo.sourceDir))throw new IOException("La instalación cambió durante la comprobación. Vuelve a comprobarla.");
        return new JSONObject().put("state",same?"same":"different").put("label",same?"✓ El APK instalado coincide exactamente con la última publicación":"○ El APK instalado es otra compilación; consulta la publicación en Obtainium").put("installedVersion",info.versionName).put("lastUpdateTime",info.lastUpdateTime).put("sha256",actual.toString());
    }
}
