package org.morpheflow.manager;

import org.json.*;
import java.util.*;

/** Only the allowlisted selection data crosses the Morphe backup boundary. */
final class BridgeSelections {
    static void boundedJson(String text) {
        if(text.length()>1048576)throw new IllegalArgumentException("La copia supera 1 MB.");
        boolean quoted=false,escaped=false;int depth=0;
        for(char c:text.toCharArray()){
            if(quoted){if(escaped)escaped=false;else if(c=='\\')escaped=true;else if(c=='\"')quoted=false;}
            else if(c=='\"')quoted=true;
            else if(c=='{'||c=='['){if(++depth>48)throw new IllegalArgumentException("La copia es demasiado compleja.");}
            else if(c=='}'||c==']')depth--;
        }
    }
    static boolean sensitive(Object value,int depth) throws Exception {
        if(depth>32)return true;
        if(value instanceof JSONObject){JSONObject object=(JSONObject)value;Iterator<String> keys=object.keys();while(keys.hasNext()){
            String key=keys.next(),clean=key.replaceAll("[^A-Za-z]","").toLowerCase(Locale.ROOT);Object item=object.opt(key);
            if(clean.matches(".*(?:password|credential|authorization|privatekey|keystore|clientsecret|apikey|accesstoken|githubtoken|gitlabtoken).*|token")&&item!=null&&item!=JSONObject.NULL&&!item.toString().isEmpty())return true;
            if(sensitive(item,depth+1))return true;
        }}else if(value instanceof JSONArray){JSONArray items=(JSONArray)value;for(int i=0;i<items.length();i++)if(sensitive(items.get(i),depth+1))return true;}
        else if(value instanceof String){String s=(String)value;if(s.matches("(?s).*(?:github_pat_|gh[pousr]_[A-Za-z0-9]|-----BEGIN .*PRIVATE KEY).*"))return true;
            String t=s.trim();if((t.startsWith("{")&&t.endsWith("}"))||(t.startsWith("[")&&t.endsWith("]"))){try{if(sensitive(new JSONTokener(t).nextValue(),depth+1))return true;}catch(JSONException ignored){}}
        }return false;
    }
    static JSONArray parse(String text) throws Exception {return snapshot(text).getJSONArray("choices");}
    interface Resolver {String resolve(String source) throws Exception;}
    static JSONObject snapshot(String text) throws Exception {return snapshot(text,source->source);}
    static JSONObject snapshot(String text,Resolver resolver) throws Exception {
        boundedJson(text);JSONTokener parser=new JSONTokener(text.startsWith("\uFEFF")?text.substring(1):text);Object value=parser.nextValue();
        if(!(value instanceof JSONObject)||parser.nextClean()!=0)throw new IllegalArgumentException("La copia todavía no está completa.");
        JSONObject root=(JSONObject)value,section=root.optJSONObject("selections");
        if(section==null||section.optJSONArray("bundles")==null)throw new IllegalArgumentException("El archivo no es una copia automática de Morphe con selecciones.");
        // Never pass settings, credentials, signing keys, sets or unrelated option entries downstream.
        JSONArray bundles=section.getJSONArray("bundles"),cleanBundles=new JSONArray(),issues=new JSONArray();Set<String> blocked=new LinkedHashSet<>();
        if(bundles.length()>200)throw new IllegalArgumentException("Demasiadas fuentes.");
        for(int i=0;i<bundles.length();i++){
            JSONObject raw=bundles.getJSONObject(i),selected=raw.optJSONObject("selections"),kept=new JSONObject(),options=new JSONObject();
            if(selected==null)continue;Set<String> muted=new HashSet<>();JSONArray excluded=raw.optJSONArray("mutedPackages");if(excluded!=null)for(int n=0;n<excluded.length();n++)muted.add(excluded.optString(n));
            Iterator<String> packages=selected.keys();while(packages.hasNext()){
                String pkg=packages.next();NewAppPlan.id(pkg);if(muted.contains(pkg))continue;JSONArray patches=selected.getJSONArray(pkg);if(patches.length()==0)continue;kept.put(pkg,new JSONArray(patches.toString()));
                JSONObject all=raw.optJSONObject("options"),appOptions=all==null?null:all.optJSONObject(pkg),chosenOptions=new JSONObject();
                if(appOptions!=null)for(int n=0;n<patches.length();n++){String patch=patches.getString(n);if(appOptions.has(patch))chosenOptions.put(patch,appOptions.getJSONObject(patch));}
                if(sensitive(patches,0)||sensitive(chosenOptions,0)){blocked.add(pkg);kept.remove(pkg);continue;}
                options.put(pkg,chosenOptions);
            }
            if(kept.length()>0)cleanBundles.put(new JSONObject().put("bundleSource",raw.optString("bundleSource")).put("bundleName","Fuente de Morphe").put("selections",kept).put("options",options));
        }
        for(String pkg:blocked)issues.put(new JSONObject().put("package",pkg).put("problem","sensitive"));
        if(cleanBundles.length()==0)return new JSONObject().put("choices",new JSONArray()).put("issues",issues);
        List<JSONObject> imported=AutomationProfile.fromMorphe(new JSONObject().put("bundles",cleanBundles).toString());JSONArray result=new JSONArray();
        for(JSONObject app:imported){if(blocked.contains(app.getString("package")))continue;try{
            // Validate every source and encoded option before persisting a proposal. An unsupported
            // source becomes an explicit per-app issue, rather than silently dropping a source.
            JSONArray incomingSources=app.getJSONArray("sources");for(int n=0;n<incomingSources.length();n++){JSONObject item=incomingSources.getJSONObject(n);String rawSource=item.optString("source");if(PatchSourceResolver.isManifest(rawSource))item.put("source",resolver.resolve(rawSource)).put("manifest",rawSource);}
            JSONArray plans=NewAppPlan.sourcePlans(app),sources=new JSONArray();if(sensitive(plans,0))throw new IllegalArgumentException("Fuente no compatible");
            for(int i=0;i<plans.length();i++){JSONObject p=plans.getJSONObject(i),original=app.getJSONArray("sources").getJSONObject(i);
                JSONObject savedSource=new JSONObject().put("source",p.getString("repository")).put("name",p.getString("repository")).put("patches",p.getJSONArray("selectedPatches")).put("options",original.optJSONObject("options")==null?new JSONObject():original.getJSONObject("options"));if(original.has("manifest"))savedSource.put("manifest",original.getString("manifest"));sources.put(savedSource);
            }
            result.put(new JSONObject().put("package",app.getString("package")).put("name",app.getString("package")).put("sources",sources));
        }catch(Exception unsupported){issues.put(new JSONObject().put("package",app.getString("package")).put("problem","source_or_options"));}}return new JSONObject().put("choices",AutomationProfile.mergeChoices(new JSONArray(),result)).put("issues",issues);
    }
    static String canonical(Object value) throws Exception {
        if(value instanceof JSONObject){JSONObject obj=(JSONObject)value;List<String> keys=new ArrayList<>();Iterator<String> it=obj.keys();while(it.hasNext())keys.add(it.next());Collections.sort(keys);StringBuilder out=new StringBuilder("{");for(String key:keys)out.append(JSONObject.quote(key)).append(':').append(canonical(obj.get(key))).append(',');return out.append('}').toString();}
        if(value instanceof JSONArray){StringBuilder out=new StringBuilder("[");JSONArray array=(JSONArray)value;for(int i=0;i<array.length();i++)out.append(canonical(array.get(i))).append(',');return out.append(']').toString();}
        return value==null||value==JSONObject.NULL?"null":value instanceof String?JSONObject.quote((String)value):value.toString();
    }
    static JSONArray comparable(JSONArray plans) throws Exception {
        JSONArray out=new JSONArray();for(int i=0;i<plans.length();i++){JSONObject source=plans.getJSONObject(i);List<String> names=new ArrayList<>();JSONArray selected=source.getJSONArray("selectedPatches");for(int n=0;n<selected.length();n++)names.add(selected.getString(n));Collections.sort(names);
            JSONObject entry=new JSONObject().put("repository",source.getString("repository").toLowerCase(Locale.ROOT)).put("patches",new JSONArray(names)).put("options",source.optJSONObject("optionOverrides")==null?new JSONObject():source.getJSONObject("optionOverrides"));
            if(source.has("localBundle"))entry.put("localBundle",PrivatePatchBundle.descriptor(source));
            out.put(entry);
        }return out;
    }
    static JSONArray profileSources(JSONObject profile) throws Exception {
        if(profile.has("patchSources"))return profile.getJSONArray("patchSources");
        return new JSONArray().put(new JSONObject().put("repository",profile.getString("patchRepository")).put("selectedPatches",profile.getJSONArray("selectedPatches")).put("optionOverrides",profile.optJSONObject("optionOverrides")==null?new JSONObject():profile.getJSONObject("optionOverrides")).put("additionalCompatibilityPatches",profile.optJSONArray("additionalCompatibilityPatches")==null?new JSONArray():profile.getJSONArray("additionalCompatibilityPatches")));
    }
    static boolean matches(JSONObject profile,JSONObject choice) throws Exception {return canonical(comparable(profileSources(profile))).equals(canonical(comparable(NewAppPlan.sourcePlans(choice))));}
    static JSONObject updatedProfile(JSONObject profile,JSONObject choice) throws Exception {
        if(!profile.optString("package").equals(choice.optString("package")))throw new IllegalArgumentException("La selección pertenece a otra app.");
        JSONObject updated=new JSONObject(profile.toString());JSONArray desired=NewAppPlan.sourcePlans(choice),old=profileSources(profile);LinkedHashSet<String> all=new LinkedHashSet<>();
        if(PrivatePatchBundle.has(old)||PrivatePatchBundle.has(desired))
            throw new IllegalArgumentException("Revisa manualmente los parches de la fuente privada en tu repositorio.");
        for(int i=0;i<desired.length();i++){JSONObject source=desired.getJSONObject(i);for(int n=0;n<old.length();n++){JSONObject previous=old.getJSONObject(n);if(source.getString("repository").equalsIgnoreCase(previous.getString("repository"))&&previous.has("additionalCompatibilityPatches"))source.put("additionalCompatibilityPatches",previous.getJSONArray("additionalCompatibilityPatches"));}
            JSONArray selected=source.getJSONArray("selectedPatches");for(int n=0;n<selected.length();n++)all.add(selected.getString(n));}
        updated.put("patchRepository",desired.getJSONObject(0).getString("repository")).put("selectedPatches",new JSONArray(all)).put("selectionSource","Morphe backup; user reviewed");
        if(desired.length()==1){updated.remove("patchSources");updated.put("optionOverrides",desired.getJSONObject(0).getJSONObject("optionOverrides")).put("additionalCompatibilityPatches",desired.getJSONObject(0).getJSONArray("additionalCompatibilityPatches"));}
        else updated.put("patchSources",desired).put("optionOverrides",new JSONObject()).put("additionalCompatibilityPatches",new JSONArray());
        return updated;
    }
}
