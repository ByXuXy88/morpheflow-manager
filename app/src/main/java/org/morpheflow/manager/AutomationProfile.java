package org.morpheflow.manager;

import org.json.JSONObject;
import org.json.JSONArray;
import java.util.ArrayList;
import java.util.List;

final class AutomationProfile {
    static final String MOZILLA_ARCHIVE="mozilla-archive";
    static final String MOZILLA_FIREFOX_CERTIFICATE="a78b62a5165b4494b2fead9e76a280d22d937fee6251aece599446b2ea319b04";
    static void filename(String name) {
        if(name==null || !name.matches("[a-z][a-z0-9-]*\\.json"))throw new IllegalArgumentException("Nombre de perfil no válido.");
    }
    /** The source package keys the profile; only the output identifies an installed build. */
    static String installedPackage(JSONObject profile) {
        Object value=profile.opt(profile.has("outputPackage")?"outputPackage":"package");
        if(!(value instanceof String)||!packageId((String)value))
            throw new IllegalArgumentException("El identificador de instalación no es válido.");
        return (String)value;
    }
    private static boolean packageId(String pkg){return pkg.matches("[A-Za-z0-9_]+(?:\\.[A-Za-z0-9_]+)+");}
    static boolean usesMozillaArchive(JSONObject profile){return MOZILLA_ARCHIVE.equals(profile.opt("originalSource"));}
    static boolean validOriginalSource(JSONObject profile) {
        return !profile.has("originalSource")||(usesMozillaArchive(profile)
            &&"org.mozilla.firefox".equals(profile.opt("package")));
    }
    static String privatePublicationNotice(JSONObject profile){
        if("org.mozilla.firefox".equals(profile.optString("package"))&&PrivatePatchBundle.has(profile.optJSONArray("patchSources")))
            return "La primera publicación requiere verificar esta combinación de Firefox y Windscribe.";
        return "";
    }
    static boolean enabled(JSONObject profile) {return !Boolean.FALSE.equals(profile.opt("enabled"));}
    static String activationProblem(JSONObject profile) {return activationProblem(profile,"");}
    static String activationProblem(JSONObject profile,String filename) {return activationProblem(profile,filename,"");}
    static String activationProblem(JSONObject profile,String filename,String connectedRepo) {
        if(!validOriginalSource(profile))return "El proveedor del APK original no es válido para esta app.";
        if(Boolean.FALSE.equals(profile.opt("selectionVerified")))return "La selección de parches todavía no está verificada.";
        JSONArray patches=profile.optJSONArray("selectedPatches");
        if(patches==null || patches.length()==0)return "Falta la selección de parches.";
        if(!packageId(profile.optString("package")))return "Falta identificar la app.";
        try{installedPackage(profile);}catch(IllegalArgumentException e){return e.getMessage();}
        if(!profile.optString("patchRepository").matches("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+"))return "Falta identificar la fuente de parches.";
        if(usesMozillaArchive(profile)&&!MOZILLA_FIREFOX_CERTIFICATE.equalsIgnoreCase(profile.optString("expectedOriginalCertificate")))
            return "El APK original debe estar firmado por Mozilla. Si su firma cambió, revisa el origen antes de continuar.";
        for(String key:new String[]{"expectedOriginalCertificate","expectedPatchedCertificate"})
            if(!profile.optString(key).matches("(?i)[0-9a-f]{64}"))return "Falta verificar la firma del original o la firma personal.";
        Object code=profile.opt("minimumVersionCode");
        if(code==null && "reddit.json".equals(filename))code=2147483647L;
        if(!(code instanceof Number))return "Falta verificar la versión instalada.";
        double version=((Number)code).doubleValue();
        if(version<1 || version>9007199254740991d || version!=Math.rint(version))return "La versión instalada no es válida.";
        String asset=profile.optString("assetName","reddit.json".equals(filename)?"Reddit.apk":"");
        if(!asset.matches("[A-Za-z0-9][A-Za-z0-9._-]*\\.apk"))return "Falta identificar el APK publicado.";
        if(profile.has("patchSources")){try{
            JSONArray sources=profile.getJSONArray("patchSources");if(sources.length()<1||sources.length()>8)return "La combinación debe contener entre una y ocho fuentes.";
            java.util.HashSet<String> repositories=new java.util.HashSet<>(),all=new java.util.HashSet<>(),summary=new java.util.HashSet<>();
            for(int i=0;i<sources.length();i++){JSONObject source=sources.getJSONObject(i);String repo=source.getString("repository");if(GitHubClient.repository(repo)==null||!repositories.add(repo.toLowerCase(java.util.Locale.ROOT)))return "La combinación contiene una fuente inválida o repetida.";
                JSONArray selected=source.getJSONArray("selectedPatches");if(selected.length()==0)return "Una fuente no tiene parches seleccionados.";java.util.HashSet<String> local=new java.util.HashSet<>();
                for(int n=0;n<selected.length();n++){String patch=selected.getString(n);if(patch.trim().isEmpty()||!local.add(patch.toLowerCase(java.util.Locale.ROOT)))return "Una fuente contiene parches vacíos o repetidos.";all.add(patch);}
                source.getJSONObject("optionOverrides");
                if(source.has("localBundle")){
                    try{PrivatePatchBundle.bind(connectedRepo,source);}
                    catch(IllegalArgumentException invalid){return invalid.getMessage();}
                }
            }for(int i=0;i<patches.length();i++)summary.add(patches.getString(i));
            if(!all.equals(summary)||!profile.getString("patchRepository").equals(sources.getJSONObject(0).getString("repository")))return "La selección resumida no coincide con sus fuentes.";
        }catch(Exception e){return "La combinación de fuentes no es válida.";}}
        return null;
    }
    static JSONObject changed(JSONObject profile,boolean enabled) throws Exception {
        return changed(profile,enabled,"");
    }
    static JSONObject changed(JSONObject profile,boolean enabled,String filename) throws Exception {
        return changed(profile,enabled,filename,"");
    }
    static JSONObject changed(JSONObject profile,boolean enabled,String filename,String connectedRepo) throws Exception {
        String problem=enabled?activationProblem(profile,filename,connectedRepo):null;
        if(problem!=null)throw new IllegalArgumentException(problem);
        JSONObject copy=new JSONObject(profile.toString());copy.put("enabled",enabled);return copy;
    }
    static List<JSONObject> fromMorphe(String text) throws Exception {
        if(text.length()>1048576)throw new IllegalArgumentException("La exportación supera 1 MB.");
        JSONObject root=new JSONObject(text.startsWith("\uFEFF")?text.substring(1):text);
        if(root.optJSONObject("selections")!=null && root.getJSONObject("selections").has("bundles"))root=root.getJSONObject("selections");
        JSONArray bundles=root.optJSONArray("bundles");
        if(bundles==null)bundles=new JSONArray().put(root);
        if(bundles.length()>200)throw new IllegalArgumentException("Demasiadas fuentes.");
        java.util.LinkedHashMap<String,JSONObject> apps=new java.util.LinkedHashMap<>();
        for(int i=0;i<bundles.length();i++) {
            JSONObject bundle=bundles.getJSONObject(i),selections=bundle.optJSONObject("selections");
            if(selections==null)continue;
            java.util.Iterator<String> packages=selections.keys();
            while(packages.hasNext()) {
                String pkg=packages.next();
                if(!pkg.matches("[A-Za-z0-9_]+(?:\\.[A-Za-z0-9_]+)+"))throw new IllegalArgumentException("Paquete no válido.");
                JSONArray patches=selections.getJSONArray(pkg);
                if(patches.length()==0)continue;
                if(patches.length()>500)throw new IllegalArgumentException("Demasiados parches.");
                for(int n=0;n<patches.length();n++)if(!(patches.get(n) instanceof String)||patches.getString(n).trim().isEmpty())throw new IllegalArgumentException("Selección de parches no válida.");
                JSONObject app=apps.get(pkg);
                if(app==null){app=new JSONObject().put("package",pkg).put("sources",new JSONArray());apps.put(pkg,app);}
                JSONObject options=bundle.optJSONObject("options");
                app.getJSONArray("sources").put(new JSONObject().put("source",bundle.optString("bundleSource"))
                    .put("name",bundle.optString("bundleName", "Fuente de Morphe"))
                    .put("patches",patches).put("options",options==null?new JSONObject():options.optJSONObject(pkg)));
                if(apps.size()>200)throw new IllegalArgumentException("Demasiadas apps.");
            }
        }
        if(apps.isEmpty())throw new IllegalArgumentException("El archivo no contiene selecciones de apps. Confirma primero el parcheo con tus elecciones en Morphe y vuelve a exportar la sección Selecciones de parches desde sus ajustes.");
        return new ArrayList<>(apps.values());
    }
    static JSONArray mergeChoices(JSONArray current,JSONArray incoming) throws Exception {
        java.util.LinkedHashMap<String,JSONObject> result=new java.util.LinkedHashMap<>();
        for(JSONArray list:new JSONArray[]{current,incoming}) {
            if(list.length()>200)throw new IllegalArgumentException("Demasiadas apps pendientes.");
            for(int i=0;i<list.length();i++) {
                JSONObject raw=list.getJSONObject(i);String pkg=raw.getString("package");
                if(!pkg.matches("[A-Za-z0-9_]+(?:\\.[A-Za-z0-9_]+)+"))throw new IllegalArgumentException("Paquete no válido.");
                JSONArray sources=raw.getJSONArray("sources");
                if(sources.length()<1||sources.length()>200)throw new IllegalArgumentException("Fuentes no válidas.");
                JSONArray clean=new JSONArray();
                for(int n=0;n<sources.length();n++) {
                    JSONObject source=sources.getJSONObject(n);JSONArray patches=source.getJSONArray("patches");
                    if(patches.length()<1||patches.length()>500)throw new IllegalArgumentException("Selección no válida.");
                    for(int x=0;x<patches.length();x++)if(!(patches.get(x) instanceof String)||patches.getString(x).trim().isEmpty())throw new IllegalArgumentException("Parche no válido.");
                    JSONObject cleanedSource=new JSONObject().put("source",source.optString("source")).put("name",source.optString("name","Fuente de Morphe")).put("patches",new JSONArray(patches.toString())).put("options",source.optJSONObject("options")==null?new JSONObject():new JSONObject(source.getJSONObject("options").toString()));
                    if(source.has("manifest")){if(!PatchSourceResolver.isManifest(source.getString("manifest")))throw new IllegalArgumentException("Manifiesto no compatible.");cleanedSource.put("manifest",source.getString("manifest"));}clean.put(cleanedSource);
                }
                result.put(pkg,new JSONObject().put("package",pkg).put("name",raw.optString("name",pkg)).put("sources",clean));
                if(result.size()>200)throw new IllegalArgumentException("Demasiadas apps pendientes.");
            }
        }
        JSONArray choices=new JSONArray(result.values());
        if(choices.toString().length()>1048576)throw new IllegalArgumentException("La selección supera 1 MB.");
        return choices;
    }
}
