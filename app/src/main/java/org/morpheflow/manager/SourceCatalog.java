package org.morpheflow.manager;

import android.content.*;
import org.json.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Read-only source inventory. Cached evidence describes publications, never installed APKs. */
final class SourceCatalog {
    private static final String PREFS="source_catalog";
    private static final ExecutorService worker=Executors.newSingleThreadExecutor();
    private static final AtomicBoolean queued=new AtomicBoolean();
    private static final AtomicBoolean again=new AtomicBoolean();
    interface ManifestReader {JSONObject read(JSONObject entry)throws Exception;}
    interface ReleaseReader {JSONObject read(String repository)throws Exception;}
    interface PrivateReader {JSONObject read(JSONObject source)throws Exception;}
    static SharedPreferences prefs(Context c){return c.getSharedPreferences(PREFS,0);}
    static boolean running(Context c){return queued.get()&&AppCatalog.repository(c).equals(prefs(c).getString("attempt_repository",""));}
    static JSONArray known(Context c){SharedPreferences p=prefs(c);if(!AppCatalog.repository(c).equals(p.getString("repository","")))return new JSONArray();try{return new JSONArray(p.getString("sources","[]"));}catch(Exception ignored){return new JSONArray();}}
    static void profilesChanged(Context c,JSONArray summary)throws Exception{
        SharedPreferences p=prefs(c);String repo=AppCatalog.repository(c),revision=AppCatalog.digest(BridgeSelections.canonical(summary));
        if(!repo.equals(p.getString("inventory_repository",""))||!revision.equals(p.getString("inventory_revision",""))){p.edit().putString("inventory_repository",repo).putString("inventory_revision",revision).commit();refresh(c,true);}
    }
    static JSONArray collect(JSONArray entries,ManifestReader manifests,ReleaseReader releases)throws Exception{
        return collect(entries,manifests,releases,source->{throw new IllegalArgumentException("Fuente privada sin comprobar.");});
    }
    static JSONArray collect(JSONArray entries,ManifestReader manifests,ReleaseReader releases,PrivateReader privateFiles)throws Exception{
        if(entries.length()>200)throw new IllegalArgumentException("El inventario supera el límite de comprobación.");
        Map<String,JSONObject> groups=new LinkedHashMap<>(),privateSources=new HashMap<>();
        Map<JSONObject,JSONObject> privateBuilds=new IdentityHashMap<>();
        for(int i=0;i<entries.length();i++){
            JSONObject entry=entries.getJSONObject(i),p=entry.getJSONObject("profile");if(!AutomationProfile.enabled(p))continue;String file=entry.getString("file");AutomationProfile.filename(file);String pkg=p.getString("package");NewAppPlan.id(pkg);
            JSONObject manifest=null;try{manifest=manifests.read(entry);}catch(Exception unavailable){if(unavailable instanceof InterruptedException)throw unavailable;}
            JSONArray sources=BridgeSelections.profileSources(p);
            for(int n=0;n<sources.length();n++){
                JSONObject source=sources.getJSONObject(n);String repo=GitHubClient.repository(source.getString("repository"));
                if(repo==null)throw new IllegalArgumentException("Fuente de automatización no compatible.");
                boolean local=PublishedBuild.privateSource(source);
                String key=repo.toLowerCase(Locale.ROOT);
                if(local){
                    try{key+="/"+AppCatalog.digest(BridgeSelections.canonical(PrivatePatchBundle.descriptor(source)));}
                    catch(Exception invalid){key+="/invalid";}
                    privateSources.putIfAbsent(key,source);
                }
                JSONObject g=groups.get(key);
                if(g==null){
                    if(groups.size()>=64)throw new IllegalArgumentException("Demasiadas fuentes para una comprobación.");
                    g=new JSONObject().put("repository",repo).put("apps",new JSONArray());
                    if(local)g.put("privateBundle",true).put("name",source.optString("name","Fuente privada"));
                    groups.put(key,g);
                }
                JSONArray selected=source.getJSONArray("selectedPatches"),names=new JSONArray();for(int j=0;j<selected.length();j++)names.put(selected.getString(j));
                JSONObject app=new JSONObject().put("package",pkg).put("name",p.optString("name",pkg)).put("file",file).put("patches",names);
                if(manifest!=null){
                    JSONArray used=manifest.optJSONArray("patchSources");
                    if(used!=null)for(int j=0;j<used.length();j++){
                        JSONObject built=used.getJSONObject(j);
                        if(repo.equalsIgnoreCase(built.optString("repository"))){
                            if(!local&&PublishedBuild.privateSource(built))break;
                            app.put("built",new JSONObject().put("version",built.optString("version")).put("sha256",built.optString("sha256")));
                            if(local)privateBuilds.put(app,built);
                            break;
                        }
                    }
                }
                g.getJSONArray("apps").put(app);
            }
        }
        JSONArray out=new JSONArray();
        for(Map.Entry<String,JSONObject> group:groups.entrySet()){
            JSONObject g=group.getValue(),latest=null,verified=null,localSource=privateSources.get(group.getKey());
            try{
                if(localSource!=null){
                    JSONObject evidence=privateFiles.read(localSource);
                    g.put("latest",evidence.getString("version"));
                    verified=evidence;
                }
                else {
                    latest=releases.read(g.getString("repository"));
                    g.put("latest",GitHubClient.stablePatchBundleVersion(latest)).put("published_at",latest.optString("published_at"));
                }
            }catch(Exception unavailable){if(unavailable instanceof InterruptedException)throw unavailable;g.put("unavailable",true);}
             JSONArray apps=g.getJSONArray("apps");int changed=0,unverified=0;
            for(int i=0;i<apps.length();i++){
                JSONObject app=apps.getJSONObject(i),built=app.optJSONObject("built");String state="unverified";
                try{
                    if(verified!=null&&privateBuilds.containsKey(app))state=PublishedBuild.localSourceState(privateBuilds.get(app),verified).getString("state");
                    else if(latest!=null&&built!=null)state=PublishedBuild.sourceState(built,latest).getString("state");
                }catch(Exception unavailable){state="unverified";}
                if(state.equals("version")||state.equals("bytes"))changed++;else if(!state.equals("same"))unverified++;
                app.put("state",state);
            }
            g.put("changed",changed).put("unverified",unverified);out.put(g);
        }
        return out;
    }
    static void refresh(Context context,boolean force){Context c=context.getApplicationContext();if(claim(c,force))worker.execute(()->load(c));}
    static void refreshBlocking(Context context,boolean force){Context c=context.getApplicationContext();if(claim(c,force))load(c);}
    private static boolean claim(Context context,boolean force){
        Context c=context.getApplicationContext();String repo=AppCatalog.repository(c);SharedPreferences p=prefs(c);long now=System.currentTimeMillis();
        if(!force&&repo.equals(p.getString("attempt_repository",""))&&now-p.getLong("attempt",0)<3600000)return false;
        if(!queued.compareAndSet(false,true)){if(force)again.set(true);return false;}
        p.edit().putString("attempt_repository",repo).putLong("attempt",now).putBoolean("running",true).apply();
        return true;
    }
    private static void load(Context c){String repo=AppCatalog.repository(c);SharedPreferences p=prefs(c);try{
            long deadline=System.nanoTime()+180000000000L;String token=new PrivateAccess(c).read(repo);boolean connected=GitHubClient.repository(repo)!=null&&!token.isEmpty();
            if(GitHubClient.repository(repo)!=null&&token.isEmpty())throw new GitHubClient.GitHubFailure("Conecta GitHub para consultar tus fuentes.");
            JSONArray entries=connected?GitHubClient.automationProfiles(repo,token):new JSONArray(),published=connected?PublishedBuild.releases(repo,token):new JSONArray();
            JSONArray result=collect(entries,entry->{if(Thread.currentThread().isInterrupted()||System.nanoTime()>deadline)throw new InterruptedException();return PublishedBuild.latestFromReleases(repo,entry.getString("file"),entry.getJSONObject("profile"),token,published);},source->{if(Thread.currentThread().isInterrupted()||System.nanoTime()>deadline)throw new InterruptedException();return PublicPatchRelease.latest(source);},source->{
                if(Thread.currentThread().isInterrupted()||System.nanoTime()>deadline)throw new InterruptedException();
                return PrivatePatchBundle.verify(repo,token,source);
            });
            SourceAppearance.enrich(c,result);
            if(repo.equals(AppCatalog.repository(c)))p.edit().putString("repository",repo).putString("sources",result.toString()).putBoolean("success",true).putBoolean("connected",connected).putLong("checked",System.currentTimeMillis()).commit();
        }catch(Exception error){if(repo.equals(AppCatalog.repository(c))){SharedPreferences.Editor edit=p.edit();if(!repo.equals(p.getString("repository","")))edit.putString("sources","[]").remove("checked").putBoolean("connected",false);edit.putString("repository",repo).putBoolean("success",false).putString("problem_topic",TroubleshootingActivity.topic(error)).commit();}}
        finally{p.edit().putBoolean("running",false).commit();queued.set(false);if(again.getAndSet(false))refresh(c,true);}
    }
}
