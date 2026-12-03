package org.morpheflow.manager;

import android.content.*;
import org.json.*;
import java.util.*;

final class SourceCatalogChecks {
    static void live(Context context,AutomationChecks.Check c)throws Exception{
        String repo=AppCatalog.repository(context);c.test(GitHubClient.repository(repo)!=null,"live source check has an explicitly configured repository");
        SourceCatalog.refreshBlocking(context,true);SharedPreferences p=SourceCatalog.prefs(context);c.test(repo.equals(p.getString("repository",""))&&p.getBoolean("success",false),"live source inventory completed using app-protected access");
        Set<String> expected=new HashSet<>(),actual=new HashSet<>();JSONArray profiles=GitHubClient.automationProfiles(repo,new PrivateAccess(context).read(repo));int expectedPatches=0,actualPatches=0;
        for(int i=0;i<profiles.length();i++){JSONObject profile=profiles.getJSONObject(i).getJSONObject("profile");if(!AutomationProfile.enabled(profile))continue;expected.add(profile.getString("package"));JSONArray sources=BridgeSelections.profileSources(profile);for(int n=0;n<sources.length();n++)expectedPatches+=sources.getJSONObject(n).getJSONArray("selectedPatches").length();}
        JSONArray sources=SourceCatalog.known(context);for(int i=0;i<sources.length();i++){JSONArray apps=sources.getJSONObject(i).getJSONArray("apps");for(int n=0;n<apps.length();n++){JSONObject app=apps.getJSONObject(n);actual.add(app.getString("package"));actualPatches+=app.getJSONArray("patches").length();c.test(!app.has("optionOverrides")&&!app.has("options"),"live inventory stores patch names without option values");}}
        c.test(!expected.isEmpty()&&expected.equals(actual),"live inventory contains exactly the active automated apps");c.test(expectedPatches==actualPatches,"live selected patch count matches approved cloud profiles");
    }
    static void demo(Context context)throws Exception{
        if(!android.os.Build.HARDWARE.equals("ranchu")&&!android.os.Build.HARDWARE.equals("goldfish"))throw new IllegalStateException("Synthetic gallery is emulator-only");
        JSONObject a=entry("reader","MorpheApp/morphe-patches",true),b=entry("example","amfakh/fakh-patches",true);a.getJSONObject("profile").put("name","Lector de ejemplo").put("selectedPatches",new JSONArray().put("Modo oscuro").put("Ocultar avisos"));b.getJSONObject("profile").put("name","App de demostración").put("selectedPatches",new JSONArray().put("Ocultar anuncios").put("Abrir enlaces"));
        JSONArray sources=SourceCatalog.collect(new JSONArray().put(a).put(b),e->manifest(e.getJSONObject("profile").getString("patchRepository"),"v1.0.0",hash('a')),repo->release("v1.0.0","sha256:"+hash('a')));
        for(int i=0;i<sources.length();i++){JSONObject source=sources.getJSONObject(i);source.put("published_at","2026-12-03T11:00:00Z");JSONArray apps=source.getJSONArray("apps");for(int k=0;k<apps.length();k++){JSONObject app=apps.getJSONObject(k);JSONArray details=new JSONArray(),names=app.getJSONArray("patches");for(int j=0;j<names.length();j++)details.put(new JSONObject().put("name",names.getString(j)).put("description",j==0?"Activa el estilo elegido para esta aplicación de demostración.":"Permite ajustar los elementos visibles en la interfaz.").put("versions",new JSONArray().put(new JSONObject().put("version","1.2.0").put("experimental",false))).put("color","#168A9B").put("options",new JSONArray().put(new JSONObject().put("title","Aspecto").put("description","Elige cómo se presenta la interfaz."))));app.put("details",details);}}
        String repo="example/automation";long now=System.currentTimeMillis();context.getSharedPreferences("manager_state",0).edit().putString("github_repository",repo).commit();AppCatalog.prefs(context).edit().putString("repository",repo).putLong("attempt",now).commit();SourceCatalog.prefs(context).edit().putString("repository",repo).putString("attempt_repository",repo).putLong("attempt",now).putLong("checked",now).putString("sources",sources.toString()).putBoolean("connected",true).putBoolean("success",true).commit();
    }
    private static String hash(char c){return String.join("",Collections.nCopies(64,String.valueOf(c)));}
    static JSONObject release(String version,String digest)throws Exception{return new JSONObject().put("tag_name",version).put("draft",false).put("prerelease",false).put("assets",new JSONArray().put(new JSONObject().put("name","patches.mpp").put("digest",digest)));}
    static JSONObject entry(String name,String source,boolean enabled)throws Exception{return new JSONObject().put("file",name+".json").put("profile",new JSONObject().put("package","org.example."+name).put("name",name).put("enabled",enabled).put("patchRepository",source).put("selectedPatches",new JSONArray().put("Chosen patch")).put("optionOverrides",new JSONObject().put("Chosen patch",new JSONObject().put("privateValue","not-for-inventory"))));}
    private static JSONObject manifest(String source,String version,String digest)throws Exception{return new JSONObject().put("patchSources",new JSONArray().put(new JSONObject().put("repository",source).put("version",version).put("sha256",digest)));}
    static void run(Context context,AutomationChecks.Check c)throws Exception{
        JSONObject a=entry("one","author/source",true),b=entry("two","AUTHOR/Source",true),paused=entry("paused","other/paused",false);String original=a.toString();List<String> manifests=new ArrayList<>(),requests=new ArrayList<>();
        JSONArray out=SourceCatalog.collect(new JSONArray().put(a).put(b).put(paused),e->{manifests.add(e.getString("file"));return manifest("author/source","v1",hash('a'));},repo->{requests.add(repo);return release("v1","sha256:"+hash('a'));});
        c.test(out.length()==1&&out.getJSONObject(0).getJSONArray("apps").length()==2,"source inventory groups case-insensitive identities and only active apps");
        c.test(requests.size()==1&&manifests.size()==2&&!manifests.contains("paused.json"),"shared source is checked once and paused app is never inspected");
        JSONObject app=out.getJSONObject(0).getJSONArray("apps").getJSONObject(0);
        c.test(app.getString("state").equals("same")&&out.getJSONObject(0).getInt("unverified")==0,"version and digest evidence is verified for each publication");
        c.test(app.getJSONArray("patches").getString(0).equals("Chosen patch")&&!out.toString().contains("privateValue")&&!out.toString().contains("not-for-inventory"),"only selected patch names enter source cache without option values");
        c.test(original.equals(a.toString()),"inventory never mutates profile or selection");
        out=SourceCatalog.collect(new JSONArray().put(a),e->manifest("author/source","v1",hash('a')),repo->release("v2","sha256:"+hash('b')));
        c.test(out.getJSONObject(0).getInt("changed")==1&&out.getJSONObject(0).getJSONArray("apps").getJSONObject(0).getString("state").equals("version"),"new stable source is distinct from published version without claiming an installed update");
        out=SourceCatalog.collect(new JSONArray().put(a),e->manifest("author/source","v1",hash('a')),repo->release("v1","sha256:"+hash('b')));
        c.test(out.getJSONObject(0).getJSONArray("apps").getJSONObject(0).getString("state").equals("bytes"),"same-number replacement is detected by bundle digest");
        out=SourceCatalog.collect(new JSONArray().put(a),e->manifest("author/source","v1",""),repo->release("v1","sha256:"+hash('a')));
        c.test(out.getJSONObject(0).getInt("unverified")==1&&out.getJSONObject(0).getJSONArray("apps").getJSONObject(0).getString("state").equals("unknown"),"missing publication digest cannot claim a changed or verified bundle");
        out=SourceCatalog.collect(new JSONArray().put(a),e->{throw new java.io.IOException();},repo->release("v1","sha256:"+hash('a')));
        c.test(out.getJSONObject(0).getJSONArray("apps").getJSONObject(0).getString("state").equals("unverified"),"legacy or failed manifest stays unverified while source remains visible");
        out=SourceCatalog.collect(new JSONArray().put(a),e->manifest("author/source","v1",hash('a')),repo->{throw new java.io.IOException();});
        c.test(out.getJSONObject(0).getBoolean("unavailable")&&!out.getJSONObject(0).has("latest")&&out.getJSONObject(0).getInt("unverified")==1,"source outage cannot display a verified current state");
        out=SourceCatalog.collect(new JSONArray().put(a),e->manifest("different/source","v1",hash('a')),repo->release("v1","sha256:"+hash('a')));
        c.test(out.getJSONObject(0).getInt("unverified")==1,"manifest for a different source never provides publication evidence");
        boolean stopped=false;try{SourceCatalog.collect(new JSONArray().put(a),e->{throw new InterruptedException();},repo->release("v1",""));}catch(InterruptedException expected){stopped=true;}c.test(stopped,"cancelled background scan stops instead of publishing incomplete evidence");
        JSONObject multi=entry("multiple","author/source",true);multi.getJSONObject("profile").put("patchSources",new JSONArray().put(new JSONObject().put("repository","author/source").put("selectedPatches",new JSONArray().put("Only A"))).put(new JSONObject().put("repository","other/source").put("selectedPatches",new JSONArray().put("Only B"))));
        out=SourceCatalog.collect(new JSONArray().put(multi),e->new JSONObject(),repo->release("v1",""));
        c.test(out.length()==2&&out.getJSONObject(0).getJSONArray("apps").getJSONObject(0).getJSONArray("patches").getString(0).equals("Only A")&&out.getJSONObject(1).getJSONArray("apps").getJSONObject(0).getJSONArray("patches").getString(0).equals("Only B"),"combined-source patch names stay associated with their own source");
        c.test(SourceCatalog.collect(new JSONArray().put(paused),e->{throw new AssertionError();},repo->{throw new AssertionError();}).length()==0,"paused-only collection is empty and needs no publication or source network");
        SharedPreferences manager=context.getSharedPreferences("manager_state",0),cache=SourceCatalog.prefs(context);String beforeRepo=manager.getString("github_repository","");Map<String,?> before=new HashMap<>(cache.getAll());
        try{manager.edit().putString("github_repository","example/other").commit();cache.edit().putString("repository","example/first").putString("sources",out.toString()).putBoolean("running",true).commit();c.test(SourceCatalog.known(context).length()==0,"source cache does not cross repository boundary");c.test(!SourceCatalog.running(context),"stale persisted running marker does not disable manual refresh after process death");}
        finally{manager.edit().putString("github_repository",beforeRepo).commit();SharedPreferences.Editor edit=cache.edit().clear();for(Map.Entry<String,?> e:before.entrySet()){Object v=e.getValue();if(v instanceof String)edit.putString(e.getKey(),(String)v);else if(v instanceof Boolean)edit.putBoolean(e.getKey(),(Boolean)v);else if(v instanceof Long)edit.putLong(e.getKey(),(Long)v);else if(v instanceof Integer)edit.putInt(e.getKey(),(Integer)v);}edit.commit();}
    }
}
