package org.morpheflow.manager;

import android.content.*;
import org.json.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Repository-bound app summaries and a separate snapshot of private proposals. */
final class AppCatalog {
    static final String PREFS="app_catalog";
    private static final ExecutorService worker=Executors.newSingleThreadExecutor();
    private static final AtomicBoolean queued=new AtomicBoolean(),again=new AtomicBoolean();
    static SharedPreferences prefs(Context c){return c.getSharedPreferences(PREFS,0);}
    static String repository(Context c){return c.getSharedPreferences("manager_state",0).getString("github_repository","");}
    static String fingerprint(JSONArray sources)throws Exception{return digest(BridgeSelections.canonical(BridgeSelections.comparable(sources)));}
    static String digest(String text)throws Exception{StringBuilder out=new StringBuilder();for(byte b:java.security.MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)))out.append(String.format(Locale.ROOT,"%02x",b&255));return out.toString();}
    static JSONObject summary(JSONObject entry)throws Exception{
        JSONObject p=entry.getJSONObject("profile");AutomationProfile.filename(entry.getString("file"));NewAppPlan.id(p.getString("package"));
        JSONObject row=new JSONObject().put("file",entry.getString("file")).put("package",p.getString("package")).put("name",p.optString("name",p.getString("package"))).put("enabled",AutomationProfile.enabled(p)).put("selection",fingerprint(BridgeSelections.profileSources(p)));
        if(p.has("outputPackage")){
            String output;
            try{output=AutomationProfile.installedPackage(p);}catch(IllegalArgumentException invalid){output="";}
            row.put("outputPackage",output);
        }
        return row;
    }
    static void store(Context c,String repo,JSONArray entries)throws Exception{
        JSONArray small=new JSONArray();for(int i=0;i<entries.length();i++)small.put(summary(entries.getJSONObject(i)));
        if(!repo.equals(repository(c)))return;
        prefs(c).edit().putString("repository",repo).putString("apps",small.toString()).putBoolean("success",true).putLong("checked",System.currentTimeMillis()).putLong("attempt",System.currentTimeMillis()).commit();
        SourceCatalog.profilesChanged(c,small);
    }
    static JSONArray known(Context c){SharedPreferences p=prefs(c);if(!repository(c).equals(p.getString("repository","")))return new JSONArray();try{return new JSONArray(p.getString("apps","[]"));}catch(Exception ignored){return new JSONArray();}}
    static boolean hasSnapshot(Context c){return repository(c).equals(prefs(c).getString("repository",""))&&prefs(c).contains("checked");}
    static JSONObject find(Context c,String pkg){JSONArray a=known(c);for(int i=0;i<a.length();i++)if(pkg.equals(a.optJSONObject(i).optString("package")))return a.optJSONObject(i);return null;}
    static void refresh(Context context,boolean force){Context c=context.getApplicationContext();String repo=repository(c);if(GitHubClient.repository(repo)==null)return;
        if(!force&&repo.equals(prefs(c).getString("repository",""))&&System.currentTimeMillis()-prefs(c).getLong("attempt",0)<60000)return;
        if(!queued.compareAndSet(false,true)){if(force)again.set(true);return;}
        worker.execute(()->{try{String token=new PrivateAccess(c).read(repo);JSONArray entries=GitHubClient.automationProfiles(repo,token);store(c,repo,entries);PrivatePresets.refresh(c,repo,token);new ConnectionState(c).record(repo,true);}catch(Exception e){if(repo.equals(repository(c))){prefs(c).edit().putBoolean("success",false).putString("failed_repository",repo).putString("problem_topic",TroubleshootingActivity.topic(e)).putLong("attempt",System.currentTimeMillis()).commit();new ConnectionState(c).record(repo,false);}}finally{queued.set(false);if(again.getAndSet(false))refresh(c,true);}});
    }
    static List<JSONObject> items(Context c)throws Exception{
        Map<String,JSONObject> out=new LinkedHashMap<>();JSONArray known=known(c);
        for(int i=0;i<known.length();i++){JSONObject p=known.getJSONObject(i),row=new JSONObject(p.toString());row.put("kind",p.getBoolean("enabled")?"active":"paused");out.put(p.getString("package"),row);}
        Set<String> ignored=MorpheBridge.prefs(c).getStringSet("ignored",Collections.emptySet());
        JSONArray choices=PrivatePresets.choices(c);
        for(int i=0;i<choices.length();i++){
            JSONObject choice=choices.getJSONObject(i);String pkg=choice.getString("package");boolean preset=choice.has("presetId");
            if(ignored.contains(pkg)&&!preset)continue;
            if(!out.containsKey(pkg))out.put(pkg,new JSONObject().put("package",pkg).put("name",choice.optString("name",pkg)).put("kind",hasSnapshot(c)?"new":"checking").put("privatePreset",preset));
        }
        JSONArray issues=MorpheBridge.issues(c);for(int i=0;i<issues.length();i++){String pkg=issues.getJSONObject(i).getString("package");if(!ignored.contains(pkg)&&!out.containsKey(pkg))out.put(pkg,new JSONObject().put("package",pkg).put("name",pkg).put("kind","issue"));}
        return new ArrayList<>(out.values());
    }
}
