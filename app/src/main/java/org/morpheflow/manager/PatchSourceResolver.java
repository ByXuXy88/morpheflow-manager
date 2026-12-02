package org.morpheflow.manager;

import android.content.Context;
import org.json.*;
import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import javax.net.ssl.HttpsURLConnection;

/** Resolves Morphe's public GitHub-hosted manifests, without account credentials. */
final class PatchSourceResolver {
    static boolean isManifest(String raw){try{if(BridgeSelections.sensitive(raw,0))return false;URI uri=new URI(raw);String[] path=uri.getPath().split("/");return "https".equals(uri.getScheme())&&"raw.githubusercontent.com".equals(uri.getHost())&&uri.getUserInfo()==null&&uri.getQuery()==null&&uri.getFragment()==null&&(uri.getPort()==-1||uri.getPort()==443)&&path.length>=5&&"patches-bundle.json".equals(path[path.length-1])&&GitHubClient.repository(path[1]+"/"+path[2])!=null&&!uri.getPath().contains("/../")&&!uri.getPath().contains("/./");}catch(Exception e){return false;}}
    static String repository(JSONObject manifest) throws Exception {
        String version=manifest.optString("version");if(!version.matches("v?\\d+(?:\\.\\d+)*"))throw new IllegalArgumentException("El manifiesto no identifica una versión estable.");
        String raw=IntegrationLinks.https(manifest.optString("download_url"));if(raw==null)throw new IllegalArgumentException("El manifiesto no tiene una descarga verificada.");URI uri=new URI(raw);String[] parts=uri.getPath().split("/");
        if(!"github.com".equalsIgnoreCase(uri.getHost())||uri.getQuery()!=null||uri.getFragment()!=null||parts.length!=7||!parts[3].equals("releases")||!parts[4].equals("download")||!parts[6].endsWith(".mpp"))throw new IllegalArgumentException("La fuente no publica un paquete Morphe de una versión de GitHub.");
        for(String part:parts)if(part.equals("..")||part.equals("."))throw new IllegalArgumentException("Ruta de parches no válida.");String repo=GitHubClient.repository(parts[1]+"/"+parts[2]);if(repo==null)throw new IllegalArgumentException("Repositorio de parches no válido.");return repo;
    }
    static String resolve(Context context,String raw,boolean force) throws Exception {
        if(!isManifest(raw))return raw;
        android.content.SharedPreferences cache=context.getSharedPreferences("morphe_source_cache",0);String key=key(raw),known=cache.getString(key+".repo","");long verified=cache.getLong(key+".at",0);
        long age=System.currentTimeMillis()-verified;if(!force&&!known.isEmpty()&&age>=0&&age<3600000L)return known;
        android.net.ConnectivityManager cm=context.getSystemService(android.net.ConnectivityManager.class);android.net.NetworkCapabilities network=cm.getNetworkCapabilities(cm.getActiveNetwork());if(network==null||!network.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)){if(!force&&!known.isEmpty())return known;throw new IOException("Sin conexión para verificar la fuente.");}
        HttpsURLConnection connection=(HttpsURLConnection)new URI(raw).toURL().openConnection();connection.setInstanceFollowRedirects(false);connection.setConnectTimeout(8000);connection.setReadTimeout(8000);connection.setRequestProperty("Accept","application/json");connection.setRequestProperty("User-Agent","MorpheFlow-Source-Reader");
        try{
            if(connection.getResponseCode()!=200)throw new IOException();long deadline=android.os.SystemClock.elapsedRealtime()+16000;
            try(InputStream input=connection.getInputStream();ByteArrayOutputStream output=new ByteArrayOutputStream()){
                byte[] bytes=new byte[4096];int read;while((read=input.read(bytes))!=-1){if(output.size()+read>131072||android.os.SystemClock.elapsedRealtime()>deadline)throw new IOException();output.write(bytes,0,read);}
                String text=output.toString(StandardCharsets.UTF_8.name());BridgeSelections.boundedJson(text);JSONTokener json=new JSONTokener(text);Object value=json.nextValue();if(!(value instanceof JSONObject)||json.nextClean()!=0)throw new IllegalArgumentException("Manifiesto no compatible.");String repo=repository((JSONObject)value);
                cache.edit().putString(key+".repo",repo).putLong(key+".at",System.currentTimeMillis()).apply();return repo;
            }
        }catch(IOException unavailable){if(!force&&!known.isEmpty())return known;throw unavailable;}finally{connection.disconnect();}
    }
    static JSONObject resolveChoice(Context context,JSONObject original) throws Exception {
        JSONObject copy=new JSONObject(original.toString());JSONArray sources=copy.getJSONArray("sources");
        for(int i=0;i<sources.length();i++){JSONObject source=sources.getJSONObject(i);String raw=source.optString("source"),manifest=source.optString("manifest");
            if(!manifest.isEmpty()){if(!isManifest(manifest)||!resolve(context,manifest,true).equalsIgnoreCase(raw))throw new IllegalArgumentException("La fuente ha cambiado. Vuelve a comprobar la copia de Morphe y revisa la selección.");}
            else if(isManifest(raw))source.put("source",resolve(context,raw,true)).put("manifest",raw);
        }return copy;
    }
    private static String key(String raw) throws Exception {byte[] digest=java.security.MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));StringBuilder out=new StringBuilder();for(byte b:digest)out.append(String.format(java.util.Locale.ROOT,"%02x",b&255));return out.toString();}
}
