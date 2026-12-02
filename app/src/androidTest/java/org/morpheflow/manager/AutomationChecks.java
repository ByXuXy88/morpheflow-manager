package org.morpheflow.manager;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.List;

final class AutomationChecks {
    interface Check {void test(boolean value,String label);}
    static void run(Context context,Check check) throws Exception {
        JSONObject profile=new JSONObject().put("package","org.example.app").put("name","Example")
            .put("patchRepository","author/patches").put("selectedPatches",new JSONArray().put("Keep selection"))
            .put("optionOverrides",new JSONObject().put("Keep selection",new JSONObject().put("pattern","á\\n\"value\"")))
            .put("expectedOriginalCertificate",repeat('a',64)).put("expectedPatchedCertificate",repeat('b',64))
            .put("minimumVersionCode",1234).put("assetName","Example.apk").put("customField",new JSONObject().put("keep",true));
        check.test(AutomationProfile.enabled(profile),"legacy profile defaults to enabled");
        JSONObject paused=AutomationProfile.changed(profile,false);
        check.test(!AutomationProfile.enabled(paused)&&!profile.has("enabled"),"pause does not mutate original profile");
        paused.remove("enabled");
        check.test(paused.toString().equals(profile.toString()),"toggle preserves every patch option signature and unknown field");
        check.test(AutomationProfile.enabled(AutomationProfile.changed(AutomationProfile.changed(profile,false),true)),"reactivate prepared profile");
        JSONObject incomplete=new JSONObject(profile.toString());incomplete.remove("expectedOriginalCertificate");
        boolean rejected=false;try{AutomationProfile.changed(incomplete,true);}catch(IllegalArgumentException e){rejected=true;}
        check.test(rejected,"block activation without verified original signature");
        check.test(!AutomationProfile.enabled(AutomationProfile.changed(incomplete,false)),"incomplete profile can still be paused");
        incomplete=new JSONObject(profile.toString()).put("selectionVerified",false);
        check.test(AutomationProfile.activationProblem(incomplete)!=null,"block unverified patch selection");
        incomplete=new JSONObject(profile.toString()).put("selectedPatches",new JSONArray());
        check.test(AutomationProfile.activationProblem(incomplete)!=null,"block empty patch selection");
        incomplete=new JSONObject(profile.toString()).put("minimumVersionCode",1.5);
        check.test(AutomationProfile.activationProblem(incomplete)!=null,"reject fractional versionCode");
        incomplete=new JSONObject(profile.toString()).put("minimumVersionCode",9007199254740992d);
        check.test(AutomationProfile.activationProblem(incomplete)!=null,"reject unsafe versionCode");
        incomplete=new JSONObject(profile.toString()).put("assetName","../Example.apk");
        check.test(AutomationProfile.activationProblem(incomplete)!=null,"reject invalid APK asset path");
        JSONObject reddit=new JSONObject(profile.toString());reddit.remove("minimumVersionCode");reddit.remove("assetName");
        check.test(AutomationProfile.activationProblem(reddit,"reddit.json")==null,"preserve backend Reddit defaults");
        rejected=false;try{AutomationProfile.filename("../reddit.json");}catch(IllegalArgumentException e){rejected=true;}
        check.test(rejected,"reject profile path traversal");
        JSONObject bundle=new JSONObject().put("version",1).put("bundleUid",1).put("bundleName","Mi fuente")
            .put("bundleSource","https://api.github.com/repos/author/patches/releases/latest")
            .put("selections",new JSONObject().put("org.example.app",new JSONArray().put("Mi parche")))
            .put("options",new JSONObject().put("org.example.app",new JSONObject().put("Mi parche",new JSONObject().put("text","\"áé í\""))));
        List<JSONObject> apps=AutomationProfile.fromMorphe(bundle.toString());
        check.test(apps.size()==1,"import Morphe single source selection export");
        check.test(apps.get(0).getJSONArray("sources").getJSONObject(0).getJSONObject("options").getJSONObject("Mi parche").getString("text").equals("\"áé í\""),"preserve Morphe encoded option values exactly");
        JSONObject second=new JSONObject(bundle.toString()).put("bundleName","Otra fuente");
        JSONObject multi=new JSONObject().put("version",1).put("bundles",new JSONArray().put(bundle).put(second));
        apps=AutomationProfile.fromMorphe(multi.toString());
        check.test(apps.size()==1&&apps.get(0).getJSONArray("sources").length()==2,"merge multiple sources without discarding selections");
        check.test(AutomationProfile.fromMorphe(new JSONObject().put("version",1).put("settings",new JSONObject()).put("selections",multi).toString()).size()==1,"import full Morphe settings export selection section");
        check.test(AutomationProfile.fromMorphe("\uFEFF"+bundle).size()==1,"accept UTF-8 export BOM");
        rejected=false;try{AutomationProfile.fromMorphe("{\"settings\":{}}");}catch(IllegalArgumentException e){rejected=true;}
        check.test(rejected,"reject settings without app selections");
        JSONObject bad=new JSONObject(bundle.toString()).put("selections",new JSONObject().put("../bad",new JSONArray().put("Patch")));
        rejected=false;try{AutomationProfile.fromMorphe(bad.toString());}catch(IllegalArgumentException e){rejected=true;}
        check.test(rejected,"reject invalid imported package");
        check.test(!apps.get(0).has("enabled")&&!apps.get(0).has("expectedPatchedCertificate"),"import is a pending choice never a prepared cloud profile");
        JSONArray choices=new JSONArray().put(apps.get(0));
        JSONArray merged=AutomationProfile.mergeChoices(choices,choices);
        check.test(merged.length()==1&&merged.getJSONObject(0).getJSONArray("sources").length()==2,"pending-choice backup merge preserves sources without duplicates");
        check.test(!merged.getJSONObject(0).has("enabled"),"restoring pending choices cannot activate cloud automation");
        JSONObject protectedFeed=new JSONObject().put("id","org.example.app").put("url","https://github.com/author/repo").put("additionalSettings",new JSONObject().put("github-creds","test-only-credential").put("apkFilterRegEx","^Example.apk$").toString());
        rejected=false;try{IntegrationLinks.importFeeds(protectedFeed.toString());}catch(IntegrationLinks.SensitiveConfig expected){rejected=true;}
        check.test(rejected,"reject credential-bearing Obtainium JSON before local storage");
        String protectedLink="obtainium://app/"+android.net.Uri.encode(protectedFeed.toString());
        check.test(IntegrationLinks.normalizeFeed(protectedLink)==null,"reject credentials in Obtainium deep links");
        check.test(IntegrationLinks.normalizeFeed("https://example.com/releases?access_token=test-only")==null,"reject credential-bearing feed URLs");
        protectedFeed.put("additionalSettings",new JSONObject().put("github-creds","").put("apkFilterRegEx","[A-Za-z]+\\.apk").toString());
        check.test(IntegrationLinks.importFeeds(protectedFeed.toString()).size()==1,"empty credential fields and valid regex options remain importable");
        android.graphics.drawable.Drawable icon=context.getPackageManager().getApplicationIcon(context.getPackageName());
        check.test(icon instanceof android.graphics.drawable.AdaptiveIconDrawable,"adaptive mirrored launcher icon resolves");
        android.graphics.Bitmap bitmap=android.graphics.Bitmap.createBitmap(512,512,android.graphics.Bitmap.Config.ARGB_8888);
        icon.setBounds(0,0,512,512);icon.draw(new android.graphics.Canvas(bitmap));
        try(java.io.FileOutputStream output=new java.io.FileOutputStream(new java.io.File(context.getCacheDir(),"launcher-preview.png"))){bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,output);}
        bitmap.recycle();
    }
    private static String repeat(char c,int n){char[] values=new char[n];java.util.Arrays.fill(values,c);return new String(values);}
}
