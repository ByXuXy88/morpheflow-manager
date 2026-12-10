package org.morpheflow.manager;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Repository-bound proposals only. Opening a proposal never writes a profile. */
final class PrivatePresets {
    private static final String PATH=".morpheflow/app-presets.json";
    private static final int MAX_BYTES=256*1024,MAX_PRESETS=20;
    private static final Set<String> PRESET_FIELDS=new HashSet<>(Arrays.asList("presetId","package","name","sources"));
    private static final Set<String> SOURCE_FIELDS=new HashSet<>(Arrays.asList("source","name","patches","options","localBundle"));

    static JSONArray parse(String repo,String text)throws Exception {
        if(text.length()>MAX_BYTES)throw invalid();
        BridgeSelections.boundedJson(text);
        JSONTokener parser=new JSONTokener(text);
        Object json=parser.nextValue();
        if(!(json instanceof JSONObject)||parser.nextClean()!=0)throw invalid();
        JSONObject root=(JSONObject)json;
        if(root.length()!=2||!Integer.valueOf(1).equals(root.get("schemaVersion")))throw invalid();
        JSONArray presets=root.getJSONArray("presets");
        if(presets.length()>MAX_PRESETS||BridgeSelections.sensitive(root,0))throw invalid();
        Set<String> ids=new HashSet<>(),packages=new HashSet<>();
        for(int i=0;i<presets.length();i++){
            JSONObject preset=presets.getJSONObject(i);
            if(preset.length()!=PRESET_FIELDS.size()+(preset.has("originalSource")?1:0))throw invalid();
            String id=preset.getString("presetId"),pkg=preset.getString("package");
            if(!(preset.opt("presetId") instanceof String)||!(preset.opt("package") instanceof String)
                ||!id.matches("[a-z][a-z0-9-]{0,79}")||!ids.add(id)||!packages.add(pkg))throw invalid();
            NewAppPlan.id(pkg);
            if(!AutomationProfile.validOriginalSource(preset))throw invalid();
            name(preset.get("name"));
            JSONArray sources=preset.getJSONArray("sources");
            for(int n=0;n<sources.length();n++){
                JSONObject source=sources.getJSONObject(n);
                Iterator<String> fields=source.keys();
                while(fields.hasNext())if(!SOURCE_FIELDS.contains(fields.next()))throw invalid();
                if(!(source.opt("source") instanceof String))throw invalid();
                name(source.get("name"));
                if(source.has("options")){
                    Iterator<String> keys=source.getJSONObject("options").keys();
                    JSONArray selected=source.getJSONArray("patches");
                    Set<String> patches=new HashSet<>();
                    for(int j=0;j<selected.length();j++)patches.add(selected.getString(j));
                    while(keys.hasNext())if(!patches.contains(keys.next()))throw invalid();
                }
            }
            JSONArray plans=NewAppPlan.sourcePlans(preset);
            if(!PrivatePatchBundle.has(plans)||BridgeSelections.sensitive(plans,0))throw invalid();
            for(int n=0;n<plans.length();n++){
                JSONObject plan=plans.getJSONObject(n);
                if(plan.has("localBundle"))PrivatePatchBundle.bind(repo,plan);
            }
        }
        return presets;
    }

    private static void name(Object value){
        if(!(value instanceof String)||((String)value).trim().isEmpty()||((String)value).length()>120||((String)value).matches("(?s).*\\p{Cntrl}.*"))throw invalid();
    }

    private static IllegalArgumentException invalid(){return new IllegalArgumentException("El catálogo de selecciones privadas no es válido.");}

    interface Reader {byte[] read()throws Exception;}
    static JSONArray load(String repo,Reader reader)throws Exception {
        byte[] data;
        try{data=reader.read();}
        catch(GitHubClient.GitHubFailure failure){if(failure.code==404)return new JSONArray();throw failure;}
        if(data.length>MAX_BYTES)throw invalid();
        return parse(repo,StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(data)).toString());
    }

    static synchronized void refresh(Context context,String repo,String token){
        if(!repo.equals(AppCatalog.repository(context)))return;
        try{
            refresh(AppCatalog.prefs(context),repo,()->AppCatalog.repository(context),
                ()->GitHubClient.isPrivate(repo,token)?GitHubClient.rawContent(repo,PATH,token,MAX_BYTES):"{\"schemaVersion\":1,\"presets\":[]}".getBytes(StandardCharsets.UTF_8));
        }catch(Exception unavailable){/* A failed refresh retains the last valid snapshot for this repository. */}
    }

    static void refresh(SharedPreferences cache,String repo,java.util.function.Supplier<String> selected,Reader reader)throws Exception {
        JSONArray presets=load(repo,reader);
        if(repo.equals(selected.get()))cache.edit().putString("preset_repository",repo).putString("private_presets",presets.toString()).commit();
    }

    static JSONArray known(SharedPreferences cache,String repo){
        if(repo.isEmpty()||!repo.equals(cache.getString("preset_repository","")))return new JSONArray();
        try{return new JSONArray(cache.getString("private_presets","[]"));}catch(JSONException invalid){return new JSONArray();}
    }

    static JSONObject choice(Context context,String pkg,String presetId){
        JSONArray choices=known(AppCatalog.prefs(context),AppCatalog.repository(context));
        for(int i=0;i<choices.length();i++){
            JSONObject choice=choices.optJSONObject(i);
            if(choice!=null&&choice.optString("package").equals(pkg)&&choice.optString("presetId").equals(presetId))return choice;
        }
        return null;
    }

    static JSONArray choices(Context context)throws Exception {
        JSONArray saved=new JSONArray(context.getSharedPreferences("manager_state",0).getString("morphe_automation_choices","[]"));
        JSONArray imported=AutomationProfile.mergeChoices(saved,MorpheBridge.choices(context));
        return mergeChoices(imported,known(AppCatalog.prefs(context),AppCatalog.repository(context)));
    }

    static JSONArray mergeChoices(JSONArray imported,JSONArray presets)throws JSONException {
        Map<String,JSONObject> byPackage=new LinkedHashMap<>();
        for(JSONArray group:Arrays.asList(imported,presets))for(int i=0;i<group.length();i++){
            JSONObject choice=group.getJSONObject(i);
            byPackage.put(choice.getString("package"),choice);
        }
        return new JSONArray(byPackage.values());
    }
}
