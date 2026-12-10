package org.morpheflow.manager;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class PrivatePresetChecks {
    private static final String REPO="fixture/private",PACKAGE="org.mozilla.firefox";
    private static final String ROOT=".morpheflow/patch-sources/",PATCH="Fixture patch";
    private static final byte[] MPP="PK\u0003\u0004fixture".getBytes(StandardCharsets.UTF_8);

    interface Attempt {void run()throws Exception;}
    static boolean rejects(Attempt action)throws Exception {
        try{action.run();return false;}catch(IllegalArgumentException|JSONException expected){return true;}
    }

    private static byte[] bytes(Object value){return value.toString().getBytes(StandardCharsets.UTF_8);}
    private static String hash(char c){return String.join("",Collections.nCopies(64,String.valueOf(c)));}
    private static JSONObject fixture()throws Exception {
        String digest=AppCatalog.digest(new String(MPP,StandardCharsets.UTF_8));
        JSONObject meta=new JSONObject().put("source","fixture.mpp").put("sha256",digest);
        JSONArray metadata=new JSONArray().put(new JSONObject().put("meta",meta).put("patches",new JSONObject().put(PATCH,new JSONObject().put("enabled",false))));
        JSONObject local=new JSONObject().put("path",ROOT+"fixture.mpp").put("metadataPath",ROOT+"fixture.json")
            .put("version","0.1.0-dev").put("sha256",digest).put("metadataSha256",AppCatalog.digest(metadata.toString()));
        JSONObject choice=new JSONObject().put("presetId","firefox-fixture").put("package",PACKAGE).put("name","Firefox")
            .put("originalSource","mozilla-archive").put("sources",new JSONArray().put(new JSONObject().put("source",REPO).put("name","Fixture bundle")
            .put("patches",new JSONArray().put(PATCH)).put("options",new JSONObject().put(PATCH,new JSONObject().put("stringList","[\"first\",\"second\"]")))
            .put("localBundle",local)));
        return new JSONObject().put("choice",choice).put("metadata",metadata);
    }

    private static JSONObject catalog(JSONObject choice)throws Exception {
        return new JSONObject().put("schemaVersion",1).put("presets",new JSONArray().put(choice));
    }

    static void run(Context context,AutomationChecks.Check c)throws Exception {
        JSONObject fixture=fixture(),choice=fixture.getJSONObject("choice");
        JSONObject document=catalog(choice);
        JSONArray presets=PrivatePresets.parse(REPO,document.toString());
        JSONObject selected=presets.getJSONObject(0);
        c.test(!selected.has("enabled")&&!selected.has("expectedPatchedCertificate")&&selected.getString("originalSource").equals("mozilla-archive"),"private catalog only provides a proposal");
        JSONObject imported=new JSONObject().put("package",PACKAGE).put("name","Backup selection");
        c.test(PrivatePresets.mergeChoices(new JSONArray().put(imported),presets).getJSONObject(0).getString("presetId").equals("firefox-fixture"),"exact private selection takes precedence over stale backup for the same package");
        c.test(rejects(()->PrivatePresets.parse("fixture/other",document.toString())),"private preset cannot point outside the connected repository");
        c.test(rejects(()->PrivatePresets.parse(REPO,catalog(new JSONObject(choice.toString()).put("enabled",true)).toString())),"preset cannot request automatic activation");
        c.test(rejects(()->PrivatePresets.parse(REPO,catalog(new JSONObject(choice.toString()).put("package","com.example.other")).toString())),"Mozilla archive provider is restricted to Firefox");
        c.test(rejects(()->PrivatePresets.parse(REPO,catalog(new JSONObject(choice.toString()).put("originalSource","https://example.test/")).toString())),"original provider forbids arbitrary URLs");
        c.test(rejects(()->PrivatePresets.parse(REPO,catalog(new JSONObject(choice.toString()).put("name","ghp_Example")).toString())),"credential-shaped values are excluded from presets");
        c.test(rejects(()->PrivatePresets.parse(REPO,new JSONObject(document.toString()).put("expectedPatchedCertificate",hash('a')).toString())),"signing fields are excluded from presets");
        c.test(PrivatePresets.load(REPO,()->{throw new GitHubClient.GitHubFailure(404,"fixture");}).length()==0,"missing preset file means no proposals");
        SharedPreferences cache=context.getSharedPreferences("private_preset_checks",0);
        try{
            PrivatePresets.refresh(cache,REPO,()->REPO,()->bytes(document));
            try{PrivatePresets.refresh(cache,REPO,()->REPO,()->{throw new IOException();});}catch(IOException expected){}
            c.test(PrivatePresets.known(cache,REPO).length()==1,"transient errors keep same-repository snapshot");
            c.test(PrivatePresets.known(cache,"fixture/other").length()==0,"cache is invisible after repository change");
            PrivatePresets.refresh(cache,REPO,()->"fixture/other",()->{throw new GitHubClient.GitHubFailure(404,"fixture");});
            c.test(PrivatePresets.known(cache,REPO).length()==1,"an in-flight result cannot replace the snapshot after switching repositories");
            PrivatePresets.refresh(cache,REPO,()->REPO,()->{throw new GitHubClient.GitHubFailure(404,"fixture");});
            c.test(PrivatePresets.known(cache,REPO).length()==0,"confirmed absence clears previous proposals");
        }finally{cache.edit().clear().commit();}

        JSONObject source=NewAppPlan.sourcePlans(selected).getJSONObject(0);
        JSONObject descriptor=PrivatePatchBundle.descriptor(source);
        for(String invalid:Arrays.asList(ROOT+"../bundle.mpp",ROOT+"%2e%2e/bundle.mpp",ROOT+"bad\\bundle.mpp",ROOT+"CON.mpp","https://example.test/bundle.mpp")){
            JSONObject altered=new JSONObject(source.toString());
            altered.getJSONObject("localBundle").put("path",invalid);
            c.test(rejects(()->PrivatePatchBundle.descriptor(altered)),"source rejects traversal or unsafe path");
        }
        JSONObject badDigest=new JSONObject(source.toString());badDigest.getJSONObject("localBundle").put("sha256","abc");
        c.test(rejects(()->PrivatePatchBundle.descriptor(badDigest)),"source requires SHA-256 pins");
        List<String> reads=new ArrayList<>();
        PrivatePatchBundle.Reader reader=(path,max)->{reads.add(path);return path.endsWith(".json")?bytes(fixture.getJSONArray("metadata")):MPP;};
        c.test(rejects(()->PrivatePatchBundle.verify("fixture/other",source,reader))&&reads.isEmpty(),"cross-repository bundle fails before reading files");
        c.test(PrivatePatchBundle.verify(REPO,source,reader).toString().equals(descriptor.toString())&&reads.size()==2,"private source verifies both file digests and CLI metadata");
        c.test(rejects(()->PrivatePatchBundle.verify(REPO,source,(path,max)->path.endsWith(".json")?bytes(fixture.getJSONArray("metadata")):new byte[]{0})),"replaced MPP cannot masquerade as the pinned bundle");
        c.test(rejects(()->PrivatePatchBundle.verify(REPO,source,(path,max)->path.endsWith(".json")?bytes("[]"):MPP)),"replaced metadata cannot masquerade as the pinned metadata");
        JSONObject wrongNames=new JSONObject(source.toString()).put("selectedPatches",new JSONArray().put("Absent fixture patch"));
        c.test(rejects(()->PrivatePatchBundle.verify(REPO,wrongNames,reader)),"selected patch must be present in pinned metadata");

        JSONObject original=new JSONObject().put("package",PACKAGE).put("certificateSha256",AutomationProfile.MOZILLA_FIREFOX_CERTIFICATE).put("versionCode",123).put("versionName","160.0");
        JSONObject installed=new JSONObject(original.toString()).put("certificateSha256",hash('a'));
        JSONObject plan=NewAppPlan.build(selected,original,installed,hash('a'),REPO),profile=plan.getJSONObject("profile");
        String filename=plan.getString("file");
        c.test(Boolean.FALSE.equals(profile.opt("enabled"))&&!profile.has("localPublicationVerification"),"new private profile stays paused and contains no unverified publication receipt");
        JSONObject activePlan=new JSONObject(plan.toString());
        activePlan.getJSONObject("profile").put("enabled",true);
        c.test(rejects(()->GitHubClient.createAutomation(REPO,activePlan,"")),"direct creation of an active private profile is rejected before repository access");
        JSONObject normal=new JSONObject(selected.toString());
        normal.remove("presetId");normal.remove("originalSource");
        JSONObject normalSource=normal.getJSONArray("sources").getJSONObject(0);
        normalSource.remove("localBundle");normalSource.put("source","MorpheApp/morphe-patches");
        c.test(AutomationProfile.enabled(NewAppPlan.build(normal,original,installed,hash('a'),REPO).getJSONObject("profile")),"ordinary preparation still creates an active profile");
        JSONObject engine=new JSONObject();
        c.test(GitHubClient.sourceEngineProblem(engine,true,true,false).contains("fuentes privadas"),"preparation requires an explicit local bundle capability");
        engine.put("localPatchBundles",true);
        c.test(GitHubClient.sourceEngineProblem(engine,true,true,false).contains("aislada"),"local preparation also requires isolated signing capability");
        engine.put("isolatedLocalSigning",true);
        c.test(GitHubClient.sourceEngineProblem(engine,true,true,false).contains("Mozilla"),"Mozilla archive capability is required alongside both local capabilities");
        engine.put("mozillaArchiveOriginal","true");
        c.test(GitHubClient.sourceEngineProblem(engine,false,true,false)!=null,"Mozilla archive capability must be a boolean even for a public patch source");
        engine.put("mozillaArchiveOriginal",true);
        c.test(GitHubClient.sourceEngineProblem(engine,true,true,false)==null&&GitHubClient.sourceEngineProblem(new JSONObject(),false,false,false)==null,"compatible engine and ordinary single-source preparation are accepted");
        c.test(profile.getString("originalSource").equals("mozilla-archive")&&BridgeSelections.matches(profile,selected),"single-source profile preserves verified private bundle and Firefox original provider");
        c.test(profile.getJSONArray("patchSources").getJSONObject(0).getJSONObject("optionOverrides").getJSONObject(PATCH).getJSONArray("stringList").length()==2,"encoded preset option survives normalization with its JSON type");
        c.test(AutomationProfile.activationProblem(profile,filename,REPO)==null&&AutomationProfile.activationProblem(profile,filename,"fixture/other")!=null,"activation uses destination repository binding");
        c.test(rejects(()->NewAppPlan.build(selected,original,new JSONObject(installed.toString()).put("certificateSha256",hash('c')),hash('a'),REPO)),"installed app must use the personal certificate");
        c.test(rejects(()->NewAppPlan.build(selected,new JSONObject(original.toString()).put("package","com.example.other"),installed,hash('a'),REPO)),"original APK must match package");
        c.test(rejects(()->NewAppPlan.build(selected,new JSONObject(original.toString()).put("certificateSha256",hash('b')),installed,hash('a'),REPO)),"Mozilla archive rejects a Firefox APK signed by a third party");
        c.test(rejects(()->BridgeSelections.updatedProfile(profile,selected)),"Morphe selection update cannot replace manual private source review");
        JSONObject changed=new JSONObject(source.toString());changed.getJSONObject("localBundle").put("metadataSha256",hash('c'));
        c.test(!AppCatalog.fingerprint(new JSONArray().put(source)).equals(AppCatalog.fingerprint(new JSONArray().put(changed))),"options fingerprint includes the private metadata pin");

        JSONObject built=new JSONObject().put("repository",REPO).put("type","local").put("version",descriptor.getString("version"))
            .put("sha256",descriptor.getString("sha256")).put("localBundle",descriptor);
        c.test(PublishedBuild.localSourceState(built,descriptor).getString("state").equals("same"),"publication comparison verifies version, MPP and metadata");
        c.test(PublishedBuild.localSourceState(built,changed.getJSONObject("localBundle")).getString("state").equals("bytes"),"publication comparison detects changed metadata without version change");
        JSONArray sources=SourceCatalog.collect(new JSONArray().put(activePlan),entry->new JSONObject().put("patchSources",new JSONArray().put(built)),
            repo->{throw new AssertionError("private source queried as a public release");},entry->PrivatePatchBundle.verify(REPO,entry,reader));
        c.test(SourceAppearance.title(sources.getJSONObject(0)).equals("Fixture bundle")
            &&sources.getJSONObject(0).getJSONArray("apps").getJSONObject(0).getString("state").equals("same"),"inventory verifies and names private source without a public request");
        c.test(!sources.toString().contains("stringList")&&!sources.toString().contains("metadataPath"),"inventory omits private option values and metadata paths");
        SharedPreferences manager=context.getSharedPreferences("manager_state",0),apps=AppCatalog.prefs(context);
        String previous=manager.getString("github_repository",""),previousPresetRepo=apps.getString("preset_repository",""),previousPresets=apps.getString("private_presets","[]");
        String previousRepo=apps.getString("repository","");
        boolean checked=apps.contains("checked");
        try{
            manager.edit().putString("github_repository",REPO).commit();
            apps.edit().putString("repository",REPO).putLong("checked",1L).putString("preset_repository",REPO).putString("private_presets",presets.toString()).commit();
            JSONObject row=null;
            for(JSONObject candidate:AppCatalog.items(context))if(PACKAGE.equals(candidate.optString("package")))row=candidate;
            c.test(row!=null&&row.getString("kind").equals("new")&&row.optBoolean("privatePreset"),"preset appears as a pending app until an actual profile exists");
        }finally{
            manager.edit().putString("github_repository",previous).commit();
            SharedPreferences.Editor restore=apps.edit().putString("repository",previousRepo).putString("preset_repository",previousPresetRepo).putString("private_presets",previousPresets);
            if(!checked)restore.remove("checked");
            restore.commit();
        }
    }
}
