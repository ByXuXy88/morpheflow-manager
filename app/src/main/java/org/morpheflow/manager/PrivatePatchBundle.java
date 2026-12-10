package org.morpheflow.manager;

import org.json.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/** A bundle and its metadata are pinned to files in the connected private repository. */
final class PrivatePatchBundle {
    private static final String DIRECTORY=".morpheflow/patch-sources/";
    private static final int MAX_BUNDLE=20*1024*1024,MAX_METADATA=1024*1024;
    interface Reader {byte[] read(String path,int max)throws Exception;}

    static JSONObject descriptor(JSONObject source)throws Exception {
        JSONObject value=source.getJSONObject("localBundle"),clean=new JSONObject();
        if(value.length()!=5)throw invalid();
        clean.put("path",path(value,"path","mpp")).put("metadataPath",path(value,"metadataPath","json"));
        for(String key:Arrays.asList("sha256","metadataSha256")){
            Object raw=value.get(key);
            if(!(raw instanceof String)||!((String)raw).matches("(?i)[0-9a-f]{64}"))throw invalid();
            clean.put(key,((String)raw).toLowerCase(Locale.ROOT));
        }
        Object version=value.get("version");
        if(!(version instanceof String)||!((String)version).matches("[A-Za-z0-9][A-Za-z0-9._-]{0,99}"))throw invalid();
        return clean.put("version",version);
    }

    private static String path(JSONObject descriptor,String key,String extension)throws Exception {
        Object raw=descriptor.get(key);
        if(!(raw instanceof String))throw invalid();
        String path=(String)raw;
        if(!path.startsWith(DIRECTORY)||path.length()>240||path.contains("..")||!path.endsWith("."+extension))throw invalid();
        for(String part:path.substring(DIRECTORY.length()).split("/",-1)){
            if(!part.matches("[A-Za-z0-9](?:[A-Za-z0-9._-]*[A-Za-z0-9_-])?")
                ||part.matches("(?i)(?:con|prn|aux|nul|com[0-9]|lpt[0-9])(?:\\..*)?"))throw invalid();
        }
        return path;
    }

    private static IllegalArgumentException invalid(){return new IllegalArgumentException("La referencia al paquete privado de parches no es válida.");}

    static boolean has(JSONArray sources){
        if(sources==null)return false;
        for(int i=0;i<sources.length();i++){JSONObject source=sources.optJSONObject(i);if(source!=null&&source.has("localBundle"))return true;}
        return false;
    }

    static void bind(String repo,JSONObject source)throws Exception {
        descriptor(source);
        String origin=source.getString("repository");
        if(repo==null||!repo.equals(GitHubClient.repository(repo))||!repo.equalsIgnoreCase(origin))
            throw new IllegalArgumentException("El paquete de parches debe pertenecer al repositorio privado conectado.");
    }

    static JSONObject verify(String repo,String token,JSONObject source)throws Exception {
        bind(repo,source);
        if(!GitHubClient.isPrivate(repo,token))throw new GitHubClient.GitHubFailure("La fuente de parches necesita el acceso al repositorio privado conectado.");
        return verify(repo,source,(path,max)->GitHubClient.rawContent(repo,path,token,max));
    }

    static JSONObject verify(String repo,JSONObject source,Reader reader)throws Exception {
        bind(repo,source);
        JSONObject value=descriptor(source);
        byte[] metadata=reader.read(value.getString("metadataPath"),MAX_METADATA);
        check(metadata,MAX_METADATA,value.getString("metadataSha256"));
        String json=StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(metadata)).toString();
        BridgeSelections.boundedJson(json);
        JSONTokener parser=new JSONTokener(json);
        Object document=parser.nextValue();
        if(!(document instanceof JSONArray)||((JSONArray)document).length()!=1||parser.nextClean()!=0)throw invalid();
        JSONObject item=((JSONArray)document).getJSONObject(0),meta=item.getJSONObject("meta"),patches=item.getJSONObject("patches");
        String path=value.getString("path");
        if(!path.substring(path.lastIndexOf('/')+1).equals(meta.optString("source"))
            ||!value.getString("sha256").equals(meta.optString("sha256")))throw invalid();
        JSONArray selected=source.getJSONArray("selectedPatches");
        for(int i=0;i<selected.length();i++){
            JSONObject patch=patches.optJSONObject(selected.getString(i));
            if(patch==null||!(patch.opt("enabled") instanceof Boolean))
                throw new IllegalArgumentException("Hay parches elegidos que no figuran en los metadatos de la fuente privada.");
        }
        byte[] bundle=reader.read(path,MAX_BUNDLE);
        check(bundle,MAX_BUNDLE,value.getString("sha256"));
        if(bundle.length<4||bundle[0]!=0x50||bundle[1]!=0x4b||bundle[2]!=3||bundle[3]!=4)throw invalid();
        return value;
    }

    private static void check(byte[] bytes,int max,String expected)throws Exception {
        if(bytes.length==0||bytes.length>max)throw new IllegalArgumentException("El archivo de la fuente privada supera los límites admitidos.");
        byte[] hash=MessageDigest.getInstance("SHA-256").digest(bytes);
        StringBuilder actual=new StringBuilder();
        for(byte b:hash)actual.append(String.format(Locale.ROOT,"%02x",b&255));
        if(!expected.contentEquals(actual))throw new IllegalArgumentException("La huella de la fuente privada cambió. Revisa el paquete y su selección en GitHub.");
    }
}
