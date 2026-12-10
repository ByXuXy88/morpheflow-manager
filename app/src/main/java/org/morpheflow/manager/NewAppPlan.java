package org.morpheflow.manager;

import org.json.JSONArray;
import org.json.JSONObject;
import java.net.URI;
import java.util.Locale;

/** Converts an explicitly chosen Morphe selection and public APK evidence into a bounded profile. */
final class NewAppPlan {
    static String sourceRepository(JSONObject choice) throws Exception {
        JSONArray sources=choice.getJSONArray("sources");
        if(sources.length()!=1)throw new IllegalArgumentException("Esta app combina varias fuentes. Hace falta preparar esa combinación antes de automatizarla.");
        return repositoryForSource(sources.getJSONObject(0));
    }
    private static String repositoryForSource(JSONObject source) throws Exception {
        String raw=source.optString("source");
        // Morphe exports Source.API as this sentinel, including in its settings backups.
        if(raw.equals("api"))return "MorpheApp/morphe-patches";
        String direct=GitHubClient.repository(raw);if(direct!=null)return direct;
        String https=IntegrationLinks.https(raw);if(https==null)throw new IllegalArgumentException("Esta fuente todavía no es compatible con el alta guiada.");
        URI uri=new URI(https);String path=uri.getPath(),host=uri.getHost().toLowerCase(Locale.ROOT);
        if(host.equals("api.github.com")&&path.startsWith("/repos/"))path=path.substring(7);
        else if(host.equals("github.com"))path=path.substring(1);
        else throw new IllegalArgumentException("El alta guiada actual necesita una fuente de parches de GitHub.");
        String[] parts=path.split("/");
        for(String part:parts)if(part.equals(".")||part.equals(".."))throw new IllegalArgumentException("La dirección de la fuente no es válida.");
        if(parts.length>2&&!parts[2].equals("releases"))throw new IllegalArgumentException("Esta fuente necesita un adaptador distinto antes de automatizarse.");
        String repo=parts.length>=2?GitHubClient.repository(parts[0]+"/"+parts[1]):null;
        if(repo==null)throw new IllegalArgumentException("No se pudo identificar el repositorio de parches.");
        return repo;
    }
    static JSONArray sourcePlans(JSONObject choice) throws Exception {
        JSONArray incoming=choice.getJSONArray("sources"),result=new JSONArray();
        if(incoming.length()<1||incoming.length()>8)throw new IllegalArgumentException("Elige entre una y ocho fuentes de parches.");
        java.util.HashSet<String> repositories=new java.util.HashSet<>();
        for(int sourceIndex=0;sourceIndex<incoming.length();sourceIndex++){
            JSONObject source=incoming.getJSONObject(sourceIndex);String repository=repositoryForSource(source);
            if(!repositories.add(repository.toLowerCase(Locale.ROOT)))throw new IllegalArgumentException("La misma fuente aparece más de una vez. Revisa la exportación de Morphe.");

        JSONArray patches=source.getJSONArray("patches");
        if(patches.length()<1||patches.length()>500)throw new IllegalArgumentException("No hay una selección de parches válida.");
        java.util.HashSet<String> names=new java.util.HashSet<>();
        for(int i=0;i<patches.length();i++)if(!(patches.get(i) instanceof String)||patches.getString(i).trim().isEmpty()||!names.add(patches.getString(i).toLowerCase(Locale.ROOT)))throw new IllegalArgumentException("La selección de parches contiene nombres vacíos o repetidos.");
        JSONObject overrides=new JSONObject(),options=source.optJSONObject("options");
        if(options!=null){java.util.Iterator<String> patchKeys=options.keys();while(patchKeys.hasNext()){
            String patch=patchKeys.next();JSONObject values=options.getJSONObject(patch),decoded=new JSONObject();java.util.Iterator<String> keys=values.keys();
            while(keys.hasNext()){String key=keys.next();Object value=values.get(key);
                if(value instanceof String){String encoded=(String)value;try{JSONArray one=new JSONArray("["+encoded+"]");if(one.length()!=1)throw new IllegalArgumentException();value=one.get(0);}catch(Exception e){throw new IllegalArgumentException("Hay una opción de Morphe con un formato no reconocido. Vuelve a exportar las selecciones y opciones.");}}
                decoded.put(key,value);
            }overrides.put(patch,decoded);
        }}
            JSONObject plan=new JSONObject().put("repository",repository).put("name",source.optString("name",repository)).put("selectedPatches",new JSONArray(patches.toString())).put("additionalCompatibilityPatches",new JSONArray()).put("optionOverrides",overrides);
            if(source.has("localBundle"))plan.put("localBundle",PrivatePatchBundle.descriptor(source));
            result.put(plan);
        }return result;
    }
    static String personalCertificate(JSONArray profiles) throws Exception {
        String certificate=null;
        for(int i=0;i<profiles.length();i++){
            JSONObject profile=profiles.getJSONObject(i).getJSONObject("profile");String value=profile.optString("expectedPatchedCertificate").toLowerCase(Locale.ROOT);
            if(!value.matches("[0-9a-f]{64}"))continue;
            if(certificate!=null&&!certificate.equals(value))throw new IllegalArgumentException("El repositorio tiene varias firmas de instalación. Hay que revisar cuál corresponde a tu clave de MorpheFlow.");
            certificate=value;
        }
        if(certificate==null)throw new IllegalArgumentException("Primero hay que configurar la firma de instalación de MorpheFlow en este repositorio.");
        return certificate;
    }
    static String id(String pkg){
        if(pkg==null||!pkg.matches("[A-Za-z][A-Za-z0-9_]*(?:\\.[A-Za-z0-9_]+)+")||pkg.length()>180)throw new IllegalArgumentException("El identificador de la app no es válido para un perfil.");
        StringBuilder key=new StringBuilder("app-");
        try{byte[] hash=java.security.MessageDigest.getInstance("SHA-256").digest(pkg.getBytes(java.nio.charset.StandardCharsets.UTF_8));for(int i=0;i<8;i++)key.append(String.format(Locale.ROOT,"%02x",hash[i]&255));}
        catch(Exception e){throw new IllegalStateException("No se pudo identificar el perfil.");}
        String id=key.toString();
        AutomationProfile.filename(id+".json");return id;
    }
    static JSONObject build(JSONObject choice,JSONObject original,JSONObject installed,String certificate) throws Exception {
        return build(choice,original,installed,certificate,"");
    }
    static JSONObject build(JSONObject choice,JSONObject original,JSONObject installed,String certificate,String connectedRepo) throws Exception {
        JSONArray sourcePlans=sourcePlans(choice);
        String pkg=choice.getString("package"),id=id(pkg),repo=sourcePlans.getJSONObject(0).getString("repository");
        if(!pkg.equals(original.optString("package")))throw new IllegalArgumentException("Ese APK pertenece a otra app. Selecciona el original de la app elegida.");
        if(!certificate.matches("(?i)[0-9a-f]{64}"))throw new IllegalArgumentException("Falta verificar tu firma de instalación de MorpheFlow.");
        String originalCertificate=original.optString("certificateSha256").toLowerCase(Locale.ROOT);
        if(!originalCertificate.matches("[0-9a-f]{64}"))throw new IllegalArgumentException("No se ha podido leer la firma del original.");
        if(originalCertificate.equalsIgnoreCase(certificate))throw new IllegalArgumentException("El archivo ya tiene tu firma de Morphe. Selecciona un APK original sin parchear.");
        if(installed!=null&&!pkg.equals(installed.optString("package")))throw new IllegalArgumentException("La evidencia instalada no corresponde a esta app.");
        if(installed!=null&&!certificate.equalsIgnoreCase(installed.optString("certificateSha256")))throw new IllegalArgumentException("La instalación actual utiliza otra firma. Primero prepara su instalación con tu firma de Morphe para poder actualizarla sin cambiar de identidad.");
        JSONArray patches=new JSONArray();java.util.LinkedHashSet<String> names=new java.util.LinkedHashSet<>();
        for(int i=0;i<sourcePlans.length();i++){JSONArray selected=sourcePlans.getJSONObject(i).getJSONArray("selectedPatches");for(int n=0;n<selected.length();n++)names.add(selected.getString(n));}
        for(String name:names)patches.put(name);
        JSONObject overrides=sourcePlans.length()==1?sourcePlans.getJSONObject(0).getJSONObject("optionOverrides"):new JSONObject();
        String name=choice.optString("name",pkg).trim();
        if(name.equals(pkg))name=original.optString("name",pkg).trim();
        if(name.isEmpty()||name.length()>120||name.matches("(?s).*\\p{Cntrl}.*"))name=pkg;
        JSONObject floor=installed==null?original:installed;
        String version=floor.optString("versionName");
        if(version.length()>200||!version.matches("\\d+(?:\\.\\d+)*(?:-release\\.\\d+|\\.build\\d+)?"))throw new IllegalArgumentException("La versión de referencia no es estable o todavía no tiene un formato compatible con este flujo.");
        Object rawCode=floor.opt("versionCode");
        if(!(rawCode instanceof Number)||((Number)rawCode).doubleValue()<1||((Number)rawCode).doubleValue()>9007199254740991d||((Number)rawCode).doubleValue()!=Math.rint(((Number)rawCode).doubleValue()))throw new IllegalArgumentException("No se pudo verificar una versión de referencia válida.");
        String asset=java.text.Normalizer.normalize(name,java.text.Normalizer.Form.NFD).replaceAll("\\p{M}+","").replaceAll("[^A-Za-z0-9._-]+","-").replaceAll("^-+|-+$","");
        if(asset.isEmpty()||!Character.isLetterOrDigit(asset.charAt(0)))asset="App";if(asset.length()>60)asset=asset.substring(0,60);
        JSONObject profile=new JSONObject().put("name",name).put("package",pkg).put("assetName",asset+"-"+id.substring(id.length()-6)+".apk").put("patchRepository",repo)
            .put("enabled",!PrivatePatchBundle.has(sourcePlans)).put("stableOnly",true).put("selectedPatches",new JSONArray(patches.toString())).put("additionalCompatibilityPatches",new JSONArray())
            .put("optionOverrides",overrides).put("expectedOriginalCertificate",originalCertificate).put("expectedPatchedCertificate",certificate.toLowerCase(Locale.ROOT))
            .put("minimumVersion",floor.optString("versionName")).put("minimumVersionCode",floor.getLong("versionCode"))
            .put("minimumTargetSdk",Math.max(26,floor.optInt("targetSdk",26)))
            .put("requiresNativeLibraries",original.optBoolean("hasNativeLibraries",true)||(installed!=null&&installed.optBoolean("hasNativeLibraries",true)))
            .put(installed==null?"originalVersionEvidence":"installedVersionEvidence",new JSONObject(floor.toString())).put("selectionSource","Morphe export; user confirmed");
        if(sourcePlans.length()>1||PrivatePatchBundle.has(sourcePlans))profile.put("patchSources",sourcePlans);
        if(choice.has("presetId"))profile.put("selectionSource","Private repository preset; user confirmed");
        if(choice.has("originalSource"))profile.put("originalSource",choice.get("originalSource"));
        JSONArray rotation=original.optJSONArray("certificateHistory");
        if(rotation!=null){JSONArray allowed=new JSONArray();for(int i=0;i<rotation.length();i++){String value=rotation.getString(i).toLowerCase(Locale.ROOT);
            if(!value.matches("[0-9a-f]{64}")||value.equalsIgnoreCase(certificate))throw new IllegalArgumentException("El historial de firma del original no es válido.");
            if(!value.equals(originalCertificate))allowed.put(value);
        }if(allowed.length()>0)profile.put("originalRotationCertificates",allowed);}
        String problem=AutomationProfile.activationProblem(profile,id+".json",connectedRepo);if(problem!=null)throw new IllegalArgumentException(problem);
        return new JSONObject().put("file",id+".json").put("profile",profile);
    }
    static String obtainium(String repository,JSONObject profile) throws Exception {
        String repo=GitHubClient.repository(repository);if(repo==null)throw new IllegalArgumentException("Repositorio no válido.");
        JSONObject settings=new JSONObject().put("includePrereleases",false).put("fallbackToOlderReleases",true)
            .put("filterReleaseTitlesByRegEx","^"+regex(profile.getString("name"))+" ")
            .put("apkFilterRegEx","^"+regex(profile.getString("assetName"))+"$")
            .put("versionDetection",false).put("versionStringSource","releaseDate").put("releaseDateAsVersion",true).put("sortMethodChoice","date")
            .put("exemptFromBackgroundUpdates",false).put("updateHealthFilteredReleases","off").put("installerMode","shizuku").put("refreshBeforeDownload",true)
            .put("allowedSigningCertHashes",profile.getString("expectedPatchedCertificate"));
        JSONObject app=new JSONObject().put("id",profile.getString("package")).put("url","https://github.com/"+repo).put("author",repo.split("/")[0])
            .put("name",profile.getString("name")).put("preferredApkIndex",0).put("additionalSettings",settings.toString());
        String link=IntegrationLinks.normalizeFeed("obtainium://app/"+android.net.Uri.encode(app.toString()));
        if(link==null)throw new IllegalArgumentException("No se pudo preparar la conexión con Obtainium.");return link;
    }
    private static String regex(String text){StringBuilder value=new StringBuilder();for(char c:text.toCharArray()){if("\\.^$|?*+()[]{}".indexOf(c)>=0)value.append('\\');value.append(c);}return value.toString();}
}
