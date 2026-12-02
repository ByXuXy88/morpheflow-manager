package org.morpheflow.manager;

import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.provider.DocumentsContract;
import org.json.*;

final class MorpheBridgeChecks {
    static JSONObject backup(String patch) throws Exception {
        JSONObject options=new JSONObject().put("org.example.bridge",new JSONObject().put(patch,new JSONObject().put("text","\"hola\""))).put("org.example.unselected",new JSONObject().put("githubToken","ghp_SYNTHETIC_ignored_option"));
        JSONObject bundle=new JSONObject().put("bundleSource","api").put("bundleName","Fixture").put("selections",new JSONObject().put("org.example.bridge",new JSONArray().put(patch))).put("options",options);
        return new JSONObject().put("settings",new JSONObject().put("githubToken","ghp_SYNTHETIC_ignored_setting")).put("selections",new JSONObject().put("bundles",new JSONArray().put(bundle)));
    }
    static void run(Context context,AutomationChecks.Check c) throws Exception {
        JSONObject raw=backup("Patch A");JSONArray choices=BridgeSelections.parse(raw.toString());JSONObject choice=choices.getJSONObject(0);
        c.test(choices.length()==1&&choice.getString("package").equals("org.example.bridge"),"bridge extracts a real Morphe backup shape");
        c.test(!choices.toString().contains("SYNTHETIC")&&!choices.toString().contains("settings"),"bridge never persists credentials or unselected options");
        c.test(NewAppPlan.sourcePlans(choice).getJSONObject(0).getJSONObject("optionOverrides").getJSONObject("Patch A").getString("text").equals("hola"),"bridge preserves selected encoded options");
        JSONObject muted=backup("Patch A");muted.getJSONObject("selections").getJSONArray("bundles").getJSONObject(0).put("mutedPackages",new JSONArray().put("org.example.bridge"));
        c.test(BridgeSelections.parse(muted.toString()).length()==0,"Morphe muted apps do not reappear as candidates");
        JSONObject sensitive=backup("Patch A");sensitive.getJSONObject("selections").getJSONArray("bundles").getJSONObject(0).getJSONObject("options").getJSONObject("org.example.bridge").getJSONObject("Patch A").put("accessToken","\"SYNTHETIC_secret\"");
        JSONObject protectedSnapshot=BridgeSelections.snapshot(sensitive.toString());boolean rejected=false;c.test(protectedSnapshot.getJSONArray("choices").length()==0&&protectedSnapshot.getJSONArray("issues").length()==1&&!protectedSnapshot.toString().contains("SYNTHETIC"),"sensitive selected options are isolated without persisting secrets");
        rejected=false;try{BridgeSelections.parse(raw.toString()+" garbage");}catch(Exception e){rejected=true;}c.test(rejected,"reject trailing and incomplete backup data");
        rejected=false;try{BridgeSelections.parse("{\"selections\":");}catch(Exception e){rejected=true;}c.test(rejected,"reject a backup still being written");
        String deep="{}";for(int i=0;i<60;i++)deep="["+deep+"]";rejected=false;try{BridgeSelections.parse(deep);}catch(Exception e){rejected=true;}c.test(rejected,"reject excessive JSON nesting before parsing");
        JSONObject profile=new JSONObject().put("package","org.example.bridge").put("name","Fixture").put("patchRepository","MorpheApp/morphe-patches").put("selectedPatches",new JSONArray().put("Old patch")).put("optionOverrides",new JSONObject()).put("additionalCompatibilityPatches",new JSONArray().put("Compatibility")).put("enabled",false).put("expectedOriginalCertificate","a".repeat(64)).put("expectedPatchedCertificate","b".repeat(64)).put("minimumVersionCode",123).put("minimumVersion","1.0").put("assetName","Fixture.apk").put("keepCustomField",true);
        String before=profile.toString();JSONObject updated=BridgeSelections.updatedProfile(profile,choice);
        c.test(!AutomationProfile.enabled(updated)&&updated.getBoolean("keepCustomField"),"selection update preserves pause and unrelated fields");
        c.test(before.equals(profile.toString())&&updated.getString("expectedPatchedCertificate").equals("b".repeat(64))&&updated.getInt("minimumVersionCode")==123,"selection update preserves source object signatures and version floor");
        c.test(updated.getJSONArray("additionalCompatibilityPatches").getString(0).equals("Compatibility"),"selection update keeps configured compatibility patches");
        c.test(BridgeSelections.matches(updated,choice)&&!BridgeSelections.matches(profile,choice),"proposal comparison detects actual selected patch changes");
        c.test(AutomationProfile.activationProblem(updated,"fixture.json")==null,"reviewed selection remains build-ready");
        c.test(TroubleshootingActivity.topic(new GitHubClient.GitHubFailure(401,"x")).equals("access"),"expired access points to token guidance");
        c.test(GitHubClient.writeMessage(403,false,"/contents/profiles/fixture.json").contains("Contents")&&!GitHubClient.writeMessage(403,false,"/contents/profiles/fixture.json").contains("Secrets"),"profile write guidance asks only for the required permission");
        c.test(TroubleshootingActivity.topic(new GitHubClient.GitHubFailure(403,GitHubClient.writeMessage(403,true,"/contents/profiles/fixture.json"))).equals("rate"),"rate limit is not misdiagnosed as missing write permission");
        c.test(GitHubClient.writeMessage(401,false,"/contents/profiles/fixture.json").contains("caducado"),"write authentication errors are distinct from authorization errors");
        JSONObject mixed=backup("Patch A"),unknown=new JSONObject().put("bundleSource","file:///synthetic/unsupported.mpp").put("selections",new JSONObject().put("org.example.local",new JSONArray().put("Local patch")));
        mixed.getJSONObject("selections").getJSONArray("bundles").put(unknown);JSONObject partial=BridgeSelections.snapshot(mixed.toString());
        c.test(partial.getJSONArray("choices").length()==1&&partial.getJSONArray("issues").length()==1,"unsupported app is reported without blocking supported apps");
        c.test(!partial.toString().contains("synthetic/unsupported"),"unsupported raw sources are not persisted in issue records");
        String manifestUrl="https://raw.githubusercontent.com/author/catalog/main/patches-bundle.json";
        c.test(PatchSourceResolver.isManifest(manifestUrl)&&!PatchSourceResolver.isManifest(manifestUrl+"?token=SYNTHETIC"),"only credential-free public Morphe manifest endpoints are accepted");
        c.test(PatchSourceResolver.repository(new JSONObject().put("version","1.2.3").put("download_url","https://github.com/actual/patches/releases/download/v1.2.3/patches.mpp")).equals("actual/patches"),"manifest release URL determines actual patch repository, not manifest owner");
        rejected=false;try{PatchSourceResolver.repository(new JSONObject().put("version","1.2.3-dev").put("download_url","https://github.com/actual/patches/releases/download/v1.2.3/patches.mpp"));}catch(Exception e){rejected=true;}c.test(rejected,"unstable manifest cannot be treated as stable");
        JSONObject manifestBackup=backup("Patch A");manifestBackup.getJSONObject("selections").getJSONArray("bundles").getJSONObject(0).put("bundleSource",manifestUrl);
        JSONObject mapped=BridgeSelections.snapshot(manifestBackup.toString(),source->"actual/patches");JSONObject mappedSource=mapped.getJSONArray("choices").getJSONObject(0).getJSONArray("sources").getJSONObject(0);
        c.test(mappedSource.getString("source").equals("actual/patches")&&mappedSource.getString("manifest").equals(manifestUrl),"verified manifest identity survives proposal storage for revalidation before saving");
        c.test(MorpheBridge.backupName("morphe_settings_backup-2026-12-02-120000.json")&&!MorpheBridge.backupName("morphe_signing_key-fixture.p12")&&!MorpheBridge.backupName("other.json"),"bridge only opens automatic settings backup names");

        SharedPreferences state=context.getSharedPreferences("bridge_test_only",0);String tree=DocumentsContract.buildTreeDocumentUri(BridgeFixtureProvider.AUTH,"root").toString();
        try{
            state.edit().clear().putString("folder",tree).commit();
            JSONObject key=file("key","morphe_signing_key-fixture.p12","SYNTHETIC_NEVER_READ");
            set(context,new JSONArray().put(file("old","morphe_settings_backup-2026-12-01-120000.json",backup("Old patch").toString())).put(file("new","morphe_settings_backup-2026-12-02-120000.json",raw.toString())).put(key),false);
            MorpheBridge.scan(context,state);c.test(state.getString("state","").equals("ready")&&state.getString("choices","").contains("Patch A"),"SAF scanner selects latest backup by filename");
            Bundle stats=context.getContentResolver().call(Uri.parse("content://"+BridgeFixtureProvider.AUTH),"opened",null,null);
            c.test(stats!=null&&!stats.getString("names").contains("p12")&&!stats.getString("names").contains("12-01"),"scanner does not open signing keys or older copies");
            String good=state.getString("choices","");
            set(context,new JSONArray().put(file("bad","morphe_settings_backup-2026-12-03-120000.json","{")),false);MorpheBridge.scan(context,state);
            c.test(state.getString("state","").equals("incomplete")&&good.equals(state.getString("choices","")),"partial new copy retains last valid selections");
            set(context,new JSONArray().put(file("old","morphe_settings_backup-2026-12-01-120000.json",backup("Old patch").toString())),false);MorpheBridge.scan(context,state);
            c.test(state.getString("state","").equals("older")&&good.equals(state.getString("choices","")),"older restored copies cannot roll selections back");
            set(context,new JSONArray(),true);MorpheBridge.scan(context,state);c.test(state.getString("state","").equals("permission")&&good.equals(state.getString("choices","")),"revoked folder access preserves last valid selections");
            set(context,new JSONArray().put(file("huge","morphe_settings_backup-2026-12-03-120000.json","{}").put("size",1048577)),false);MorpheBridge.scan(context,state);
            c.test(state.getString("state","").equals("incomplete")&&good.equals(state.getString("choices","")),"oversized files never replace last good state");
            set(context,new JSONArray().put(file("new","morphe_settings_backup-2026-12-03-120000.json",backup("Patch B").toString())),false);MorpheBridge.scan(context,state);String second=state.getString("choices","");MorpheBridge.scan(context,state);
            c.test(second.equals(state.getString("choices",""))&&new JSONArray(second).length()==1&&second.contains("Patch B"),"changed copies reconcile without duplicate candidates");
        }finally{state.edit().clear().commit();set(context,new JSONArray(),false);}
    }
    private static JSONObject file(String id,String name,String text) throws Exception{return new JSONObject().put("id",id).put("name",name).put("text",text);}
    private static void set(Context context,JSONArray files,boolean deny){Bundle args=new Bundle();args.putString("files",files.toString());args.putBoolean("deny",deny);context.getContentResolver().call(Uri.parse("content://"+BridgeFixtureProvider.AUTH),"set",null,args);}
}
