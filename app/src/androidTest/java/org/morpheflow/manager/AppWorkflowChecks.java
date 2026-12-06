package org.morpheflow.manager;

import android.content.*;
import org.json.*;

/** No real credentials or writes: standing-consent boundary and publication evidence fixtures. */
final class AppWorkflowChecks {
    static final String OLD="morphe_settings_backup-2026-12-02-120000.json",NEW="morphe_settings_backup-2026-12-02-130000.json";
    static JSONObject choice(String name)throws Exception{return BridgeSelections.parse(MorpheBridgeChecks.backup(name).toString()).getJSONObject(0);}
    static JSONObject profile(JSONObject choice)throws Exception{return new JSONObject().put("name","Fixture").put("package","org.example.bridge").put("patchRepository","MorpheApp/morphe-patches").put("selectedPatches",NewAppPlan.sourcePlans(choice).getJSONObject(0).getJSONArray("selectedPatches")).put("optionOverrides",NewAppPlan.sourcePlans(choice).getJSONObject(0).getJSONObject("optionOverrides")).put("additionalCompatibilityPatches",new JSONArray()).put("expectedOriginalCertificate","a".repeat(64)).put("expectedPatchedCertificate","b".repeat(64)).put("minimumVersionCode",123).put("minimumVersion","1.0").put("assetName","Fixture.apk").put("enabled",false).put("preserveCustom",true);}
    static JSONObject config(JSONObject cloud,JSONObject local)throws Exception{return MorpheFollow.configuration("owner/fixture",new JSONObject().put("file","fixture.json").put("sha","r1").put("profile",cloud),local,"content://fixture/root",OLD);}
    static final class Remote implements MorpheFollow.Remote {
        JSONObject profile;int reads,writes;boolean fail;Runnable afterRead;
        Remote(JSONObject p)throws Exception{profile=new JSONObject(p.toString());}
        public JSONObject load(String file)throws Exception{reads++;if(afterRead!=null)afterRead.run();return new JSONObject().put("file",file).put("sha","r"+writes).put("profile",new JSONObject(profile.toString()));}
        public void save(JSONObject entry,JSONObject choice)throws Exception{if(fail)throw new GitHubClient.GitHubFailure(401,"Synthetic rejected credential");writes++;profile=BridgeSelections.updatedProfile(profile,choice);}
    }
    static void arm(SharedPreferences state,SharedPreferences bridge,JSONObject config,JSONObject incoming,String file)throws Exception{state.edit().clear().putString("apps",new JSONObject().put("org.example.bridge",config).toString()).commit();bridge.edit().clear().putString("folder","content://fixture/root").putString("state","ready").putString("last_file",file).putString("choices",new JSONArray().put(incoming).toString()).commit();}
    static void run(Context context,AutomationChecks.Check c)throws Exception{
        JSONObject old=choice("Old patch"),local=choice("Local patch"),next=choice("Next patch"),cloud=profile(old),config=config(cloud,local);
        c.test(MorpheFollow.decision(config,cloud,local,OLD).equals("unchanged"),"enabling follow never overwrites an existing different cloud selection");
        c.test(MorpheFollow.decision(config,cloud,local,NEW).equals("unchanged"),"new backup with unchanged Morphe choices does not overwrite cloud choices");
        c.test(MorpheFollow.decision(config,cloud,next,NEW).equals("apply"),"a future changed Morphe selection can follow standing consent");
        JSONObject edited=profile(choice("Manual GitHub change"));c.test(MorpheFollow.decision(config,edited,next,NEW).equals("conflict"),"concurrent cloud selection changes require explicit review");
        JSONObject otherSource=new JSONObject(next.toString());otherSource.getJSONArray("sources").getJSONObject(0).put("source","other/patches");c.test(MorpheFollow.decision(config,cloud,otherSource,NEW).equals("source"),"standing consent cannot silently expand to another patch source");
        JSONObject otherCert=new JSONObject(cloud.toString()).put("expectedPatchedCertificate","c".repeat(64));c.test(MorpheFollow.decision(config,otherCert,next,NEW).equals("signature"),"changed signing identity blocks automatic selection writes");
        JSONObject otherApp=new JSONObject(next.toString()).put("package","org.example.other");c.test(MorpheFollow.decision(config,cloud,otherApp,NEW).equals("package"),"another package cannot borrow an app follow consent");
        JSONObject small=AppCatalog.summary(new JSONObject().put("file","fixture.json").put("profile",cloud));c.test(small.getBoolean("enabled")==false&&!small.toString().contains("optionOverrides")&&!small.toString().contains("expectedPatchedCertificate")&&!small.toString().contains("Old patch"),"home cache keeps identity and hashes, not option values or full profiles");
        c.test(AppCatalog.fingerprint(BridgeSelections.profileSources(cloud)).equals(small.getString("selection")),"home comparison fingerprint uses the full scoped selection");
        Context fixture=new ContextWrapper(context){@Override public SharedPreferences getSharedPreferences(String name,int mode){return super.getSharedPreferences("workflow_catalog_fixture_"+name,mode);}};
        try{
            fixture.getSharedPreferences("manager_state",0).edit().putString("github_repository","owner/fixture").commit();MorpheBridge.prefs(fixture).edit().putString("choices",new JSONArray().put(local).toString()).commit();
            c.test(AppCatalog.items(fixture).get(0).getString("kind").equals("checking"),"first-load candidates are not misrepresented as missing cloud automations");
            AppCatalog.store(fixture,"owner/fixture",new JSONArray().put(new JSONObject().put("file","fixture.json").put("profile",cloud)));
            c.test(AppCatalog.items(fixture).size()==1&&AppCatalog.items(fixture).get(0).getString("kind").equals("paused"),"home combines Morphe and cloud by package without duplicate cards");
            MorpheBridge.prefs(fixture).edit().putStringSet("ignored",new java.util.HashSet<>(java.util.Arrays.asList("org.example.bridge"))).commit();c.test(AppCatalog.items(fixture).size()==1,"hiding a Morphe proposal never hides an existing cloud automation");
            AppCatalog.prefs(fixture).edit().putBoolean("success",false).commit();c.test(AppCatalog.known(fixture).length()==1,"a failed refresh preserves the last verified home inventory");
            fixture.getSharedPreferences("manager_state",0).edit().putString("github_repository","other/repository").commit();c.test(AppCatalog.known(fixture).length()==0&&!AppCatalog.hasSnapshot(fixture),"repository changes cannot expose a previous repository home cache");
        }finally{for(String name:new String[]{"manager_state",AppCatalog.PREFS,MorpheBridge.PREFS,MorpheFollow.PREFS})fixture.getSharedPreferences(name,0).edit().clear().commit();}
        SharedPreferences state=context.getSharedPreferences("follow_test_only",0),bridge=context.getSharedPreferences("follow_bridge_test_only",0);
        try{
            Remote remote=new Remote(cloud);arm(state,bridge,config,local,NEW);MorpheFollow.sync(state,bridge,"owner/fixture",remote);c.test(remote.reads==0&&remote.writes==0,"unchanged backups need no GitHub request or write");
            arm(state,bridge,config,next,NEW);MorpheFollow.sync(state,bridge,"owner/fixture",remote);c.test(remote.writes==1&&BridgeSelections.matches(remote.profile,next)&&!remote.profile.getBoolean("enabled")&&remote.profile.getBoolean("preserveCustom")&&remote.profile.getInt("minimumVersionCode")==123,"automatic changed selection preserves pause signature floors and unrelated fields");
            MorpheFollow.sync(state,bridge,"owner/fixture",remote);c.test(remote.writes==1,"repeated copy cannot duplicate an automatic write");
            arm(state,bridge,config,next,NEW);remote=new Remote(edited);MorpheFollow.sync(state,bridge,"owner/fixture",remote);c.test(remote.writes==0&&MorpheFollow.entries(state).getJSONObject("org.example.bridge").getString("status").equals("conflict"),"a conflicting cloud edit is retained and shown for review");
            arm(state,bridge,config,next,NEW);remote=new Remote(cloud);remote.fail=true;MorpheFollow.sync(state,bridge,"owner/fixture",remote);c.test(remote.writes==0&&MorpheFollow.entries(state).getJSONObject("org.example.bridge").getString("morphe").equals(config.getString("morphe"))&&MorpheFollow.entries(state).getJSONObject("org.example.bridge").getString("status").equals("error"),"rejected access never records a change as synchronized");
            remote.fail=false;MorpheFollow.sync(state,bridge,"owner/fixture",remote);c.test(remote.writes==1&&MorpheFollow.entries(state).getJSONObject("org.example.bridge").getString("status").equals("synced"),"an access recovery retries the pending selection without rearming");
            arm(state,bridge,config,next,NEW);remote=new Remote(profile(next));MorpheFollow.sync(state,bridge,"owner/fixture",remote);c.test(remote.writes==0&&MorpheFollow.entries(state).getJSONObject("org.example.bridge").getString("status").equals("synced"),"already committed matching selection is acknowledged without another write");
            arm(state,bridge,config,next,NEW);remote=new Remote(cloud);MorpheFollow.sync(state,bridge,"different/repository",remote);c.test(remote.reads==0&&remote.writes==0,"consent is bound to the exact GitHub repository");
            arm(state,bridge,config,next,NEW);bridge.edit().putString("folder","content://other/root").commit();remote=new Remote(cloud);MorpheFollow.sync(state,bridge,"owner/fixture",remote);c.test(remote.reads==0&&remote.writes==0,"replacing the backup folder cannot inherit standing consent");
            arm(state,bridge,config,next,NEW);bridge.edit().putString("state","incomplete").commit();remote=new Remote(cloud);MorpheFollow.sync(state,bridge,"owner/fixture",remote);c.test(remote.reads==0,"a failed or incomplete scan cannot drive a cloud write");
            arm(state,bridge,config,next,NEW);remote=new Remote(cloud);remote.afterRead=()->state.edit().putString("apps","{}").commit();MorpheFollow.sync(state,bridge,"owner/fixture",remote);c.test(remote.writes==0&&MorpheFollow.entries(state).length()==0,"disabling during the preflight read cancels the later write and stays disabled");
            state.edit().clear().commit();remote=new Remote(cloud);MorpheFollow.sync(state,bridge,"owner/fixture",remote);c.test(remote.reads==0&&remote.writes==0,"new apps and apps without consent are never enrolled automatically");
        }finally{state.edit().clear().commit();bridge.edit().clear().commit();}

        JSONObject manifest=new JSONObject().put("schemaVersion",2).put("package","org.example.bridge").put("tag","fixture-1").put("version","1.0").put("versionCode",123).put("sha256","d".repeat(64)).put("certificateSha256","b".repeat(64)).put("patchSources",new JSONArray().put(new JSONObject().put("repository","MorpheApp/morphe-patches").put("version","v2.4.0").put("sha256","e".repeat(64))));
        JSONObject release=new JSONObject().put("tag_name","fixture-1").put("assets",new JSONArray().put(new JSONObject().put("name","Fixture.apk").put("digest","sha256:"+"d".repeat(64))));
        PublishedBuild.validate(cloud,release,manifest);c.test(true,"publication evidence binds package release signing identity and APK digest");
        String[][] renamedPackages={
            {"com.google.android.youtube","app.morphe.android.youtube"},
            {"com.google.android.apps.youtube.music","app.morphe.android.apps.youtube.music"}
        };
        for(String[] packages:renamedPackages){
            JSONObject renamed=new JSONObject(cloud.toString()).put("package",packages[0]).put("outputPackage",packages[1]);
            JSONObject row=AppCatalog.summary(new JSONObject().put("file","fixture.json").put("profile",renamed));
            c.test(packages[0].equals(row.getString("package"))&&packages[1].equals(AutomationProfile.installedPackage(row)),"home keeps its source profile key and resolves the patched installation: "+packages[1]);
            PublishedBuild.validate(renamed,release,new JSONObject(manifest.toString()).put("package",packages[1]));
            boolean stockRejected=false;
            try{PublishedBuild.validate(renamed,release,new JSONObject(manifest.toString()).put("package",packages[0]));}catch(IllegalArgumentException e){stockRejected=true;}
            c.test(stockRejected,"the original package cannot pass as a renamed published build");
        }
        c.test(AutomationProfile.installedPackage(cloud).equals(cloud.getString("package")),"unchanged profiles still use the original package");
        JSONObject invalidOutput=new JSONObject(cloud.toString()).put("outputPackage",JSONObject.NULL).put("enabled",true);
        boolean invalidRejected=false;try{AutomationProfile.installedPackage(invalidOutput);}catch(IllegalArgumentException e){invalidRejected=true;}
        c.test(invalidRejected,"malformed output IDs never fall back to the original package");
        boolean rejected=false;try{PublishedBuild.validate(cloud,release,new JSONObject(manifest.toString()).put("package","org.other.app"));}catch(Exception e){rejected=true;}c.test(rejected,"another app manifest cannot describe the selected installation");
        rejected=false;try{PublishedBuild.validate(cloud,release,new JSONObject(manifest.toString()).put("certificateSha256","c".repeat(64)));}catch(Exception e){rejected=true;}c.test(rejected,"a publication with another signing certificate is not trusted");
        rejected=false;try{PublishedBuild.validate(cloud,release,new JSONObject(manifest.toString()).put("tag","other-tag"));}catch(Exception e){rejected=true;}c.test(rejected,"manifest cannot be borrowed from another publication");
        JSONObject badAsset=new JSONObject(release.toString());badAsset.getJSONArray("assets").getJSONObject(0).put("digest","sha256:"+"f".repeat(64));rejected=false;try{PublishedBuild.validate(cloud,badAsset,manifest);}catch(Exception e){rejected=true;}c.test(rejected,"mismatched release-asset digest is rejected before hashing the installation");
        c.test(PublishedBuild.signedAssetUrl("https://release-assets.githubusercontent.com/asset?temporary=signature")&&!PublishedBuild.signedAssetUrl("https://release-assets.githubusercontent.com.evil.test/asset")&&!PublishedBuild.signedAssetUrl("http://release-assets.githubusercontent.com/asset")&&!PublishedBuild.signedAssetUrl("https://user@release-assets.githubusercontent.com/asset"),"asset redirects reject cleartext userinfo and lookalike domains");
        JSONObject builtSource=manifest.getJSONArray("patchSources").getJSONObject(0),sourceRelease=new JSONObject().put("tag_name","v2.4.0").put("assets",new JSONArray().put(new JSONObject().put("name","patches.mpp").put("digest","sha256:"+"e".repeat(64))));
        c.test(PublishedBuild.sourceState(builtSource,sourceRelease).getString("state").equals("same"),"current patch-source equality checks the bundle digest as well as its tag");
        sourceRelease.getJSONArray("assets").getJSONObject(0).put("digest","sha256:"+"f".repeat(64));c.test(PublishedBuild.sourceState(builtSource,sourceRelease).getString("state").equals("bytes"),"a replaced patch asset is detected even if its version number stays the same");
        sourceRelease.getJSONArray("assets").getJSONObject(0).remove("digest");c.test(PublishedBuild.sourceState(builtSource,sourceRelease).getString("state").equals("unknown"),"missing public bundle digest is not shown as verified current bytes");
        sourceRelease.put("tag_name","v2.5.0");c.test(PublishedBuild.sourceState(builtSource,sourceRelease).getString("state").equals("version"),"another source version is separate from the installed app version");
        android.content.pm.PackageInfo own=context.getPackageManager().getPackageInfo(context.getPackageName(),android.os.Build.VERSION.SDK_INT>=28?android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES:android.content.pm.PackageManager.GET_SIGNATURES);android.content.pm.Signature[] signers=android.os.Build.VERSION.SDK_INT>=28?own.signingInfo.getApkContentsSigners():own.signatures;String cert=hex(java.security.MessageDigest.getInstance("SHA-256").digest(signers[0].toByteArray()));
        JSONObject ownProfile=new JSONObject().put("package",context.getPackageName()).put("expectedPatchedCertificate",cert);java.security.MessageDigest digest=java.security.MessageDigest.getInstance("SHA-256");try(java.io.InputStream in=new java.io.FileInputStream(own.applicationInfo.sourceDir)){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)digest.update(b,0,n);}String actual=hex(digest.digest());
        c.test(PublishedBuild.installed(context,ownProfile,new JSONObject().put("sha256",actual)).getString("state").equals("same"),"installed APK equality is established by its actual bytes and signing identity");
        c.test(PublishedBuild.installed(context,ownProfile,new JSONObject().put("sha256","0".repeat(64))).getString("state").equals("different"),"same app version cannot stand in for matching APK bytes");
        JSONObject renamedInstalled=new JSONObject(ownProfile.toString()).put("package","org.example.stock").put("outputPackage",context.getPackageName());
        c.test(InstalledAppState.inspect(context,renamedInstalled).state==1,"verify the actual installed APK under the output identity instead of the source ID");
        c.test(PublishedBuild.installed(context,renamedInstalled,new JSONObject().put("sha256",actual)).getString("state").equals("same"),"hash installed bytes using the renamed output package");
        c.test(InstalledAppState.inspect(context,renamedInstalled.put("expectedPatchedCertificate","0".repeat(64))).state==-1,"an output package match does not bypass signature verification");
        c.test(PublishedBuild.installed(context,new JSONObject(ownProfile.toString()).put("expectedPatchedCertificate","0".repeat(64)),new JSONObject().put("sha256",actual)).getString("state").equals("signature"),"matching bytes do not bypass the expected signing identity");
    }
    private static String hex(byte[] bytes){StringBuilder out=new StringBuilder();for(byte b:bytes)out.append(String.format(java.util.Locale.ROOT,"%02x",b&255));return out.toString();}
}
