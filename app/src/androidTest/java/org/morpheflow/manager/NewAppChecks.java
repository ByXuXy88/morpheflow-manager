package org.morpheflow.manager;

import android.content.Context;
import org.json.JSONObject;
import org.json.JSONArray;

final class NewAppChecks {
    static void realMorpheExport(android.app.Instrumentation runner,AutomationChecks.Check check) throws Exception {
        java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();
        try(java.io.InputStream input=runner.getContext().getAssets().open("morphe-2.9-universal-selection.json")){byte[] buffer=new byte[4096];int n;while((n=input.read(buffer))!=-1)bytes.write(buffer,0,n);}
        JSONObject choice=AutomationProfile.fromMorphe(bytes.toString("UTF-8")).get(0);String before=choice.toString();
        check.test(NewAppPlan.sourceRepository(choice).equals("MorpheApp/morphe-patches")&&before.equals(choice.toString()),"real Morphe 2.9 API-source export resolves without changing its selections");
        JSONObject original=new JSONObject().put("package","com.vialsoft.radarbot_free").put("name","Radarbot").put("versionName","9.35.29").put("versionCode",447).put("targetSdk",36).put("certificateSha256",repeat('b')).put("hasNativeLibraries",false);
        JSONObject profile=NewAppPlan.build(choice,original,null,repeat('a')).getJSONObject("profile");
        check.test(profile.getString("name").equals("Radarbot")&&profile.getString("patchRepository").equals("MorpheApp/morphe-patches")&&profile.getJSONArray("selectedPatches").getString(0).equals("Change installer source"),"uninstalled app uses its original APK label and preserves its real Morphe patch");
        JSONObject unknown=new JSONObject(choice.toString());unknown.getJSONArray("sources").getJSONObject(0).put("source","local");
        reject(check,()->NewAppPlan.sourceRepository(unknown),"local-only Morphe source cannot be guessed as an official remote repository");
    }
    static void run(Context context,AutomationChecks.Check check) throws Exception {
        String originalCert=repeat('a'),personal=repeat('b');
        JSONObject source=new JSONObject().put("source","https://api.github.com/repos/author/patches/releases/latest")
            .put("name","Mi fuente").put("patches",new JSONArray().put("Chosen patch"))
            .put("options",new JSONObject().put("Chosen patch",new JSONObject().put("text","\"áéí\"").put("enabled","true").put("limit","42").put("list","[\"one\",\"two\"]").put("empty","null")));
        JSONObject choice=new JSONObject().put("package","org.example.app").put("name","Example (+)").put("sources",new JSONArray().put(source));
        JSONObject original=new JSONObject().put("package","org.example.app").put("versionName","2.0").put("versionCode",20).put("targetSdk",35).put("certificateSha256",originalCert).put("hasNativeLibraries",false);
        check.test(NewAppPlan.sourceRepository(choice).equals("author/patches"),"derive exact patch repository from Morphe API export URL");
        String before=choice.toString();JSONObject plan=NewAppPlan.build(choice,original,null,personal),profile=plan.getJSONObject("profile");
        check.test(before.equals(choice.toString()),"preparing a new app does not mutate imported selections");
        check.test(plan.getString("file").equals(NewAppPlan.id("org.example.app")+".json")&&profile.getString("assetName").startsWith("Example-")&&NewAppPlan.id("org.example.app").length()==NewAppPlan.id("org.example.app.lite").length(),"new app gets deterministic profile IDs without prefix collisions and a readable APK name");
        check.test(profile.getLong("minimumVersionCode")==20&&profile.has("originalVersionEvidence")&&!profile.has("installedVersionEvidence"),"first installation uses explicit original APK version evidence");
        check.test(profile.getJSONArray("selectedPatches").toString().equals(source.getJSONArray("patches").toString())&&profile.getJSONArray("additionalCompatibilityPatches").length()==0,"new app preserves exactly the chosen patches");
        JSONObject options=profile.getJSONObject("optionOverrides").getJSONObject("Chosen patch");
        check.test(options.getString("text").equals("áéí")&&options.getBoolean("enabled")&&options.getInt("limit")==42&&options.getJSONArray("list").length()==2&&options.isNull("empty"),"decode Morphe serialized option values without losing types");
        check.test(!profile.getBoolean("requiresNativeLibraries"),"pure Java APK evidence does not invent native libraries");
        JSONObject installed=new JSONObject(original.toString()).put("certificateSha256",personal).put("versionCode",30).put("versionName","3.0").put("hasNativeLibraries",true);
        JSONObject existing=NewAppPlan.build(choice,original,installed,personal).getJSONObject("profile");
        check.test(existing.getLong("minimumVersionCode")==30&&existing.getBoolean("requiresNativeLibraries"),"installed version and native requirements remain protected");
        reject(check,()->NewAppPlan.build(choice,new JSONObject(original.toString()).put("package","other.app"),null,personal),"reject original APK from another package");
        reject(check,()->NewAppPlan.build(choice,new JSONObject(original.toString()).put("certificateSha256",personal),null,personal),"reject already patched APK as an original");
        reject(check,()->NewAppPlan.build(choice,original,new JSONObject(installed.toString()).put("certificateSha256",repeat('c')),personal),"block automation setup over a conflicting installed signer");
        reject(check,()->NewAppPlan.build(choice,new JSONObject(original.toString()).put("versionCode",1.5),null,personal),"reject fractional original version evidence");
        JSONObject combined=new JSONObject(choice.toString());combined.getJSONArray("sources").put(source);
        reject(check,()->NewAppPlan.sourceRepository(combined),"multiple patch sources cannot be silently reduced to one");
        reject(check,()->NewAppPlan.build(combined,original,null,personal),"duplicate source repository cannot create ambiguous bundle options");
        JSONObject second=new JSONObject(source.toString()).put("source","second/patches").put("options",new JSONObject().put("Chosen patch",new JSONObject().put("enabled","false").put("limit","99")));
        combined.put("sources",new JSONArray().put(source).put(second));
        JSONObject multi=NewAppPlan.build(combined,original,null,personal).getJSONObject("profile");
        check.test(multi.getJSONArray("patchSources").length()==2&&multi.getJSONArray("selectedPatches").length()==1,"combined profile retains both source identities and a deduplicated display summary");
        check.test(multi.getJSONArray("patchSources").getJSONObject(0).getJSONObject("optionOverrides").getJSONObject("Chosen patch").getBoolean("enabled")&&!multi.getJSONArray("patchSources").getJSONObject(1).getJSONObject("optionOverrides").getJSONObject("Chosen patch").getBoolean("enabled"),"same named patches retain different typed option values in each source");
        check.test(AutomationProfile.activationProblem(multi,"example.json")==null,"valid combined profile can be selected for automation");
        JSONObject broken=new JSONObject(multi.toString()).put("selectedPatches",new JSONArray().put("Lost patch"));
        check.test(AutomationProfile.activationProblem(broken,"example.json")!=null,"flattened source mismatch cannot activate a combined profile");
        JSONObject unsupported=new JSONObject(choice.toString());unsupported.getJSONArray("sources").getJSONObject(0).put("source","https://evil.test/author/patches");
        reject(check,()->NewAppPlan.sourceRepository(unsupported),"reject unsupported patch host before profile creation");
        JSONObject wrongEndpoint=new JSONObject(choice.toString());wrongEndpoint.getJSONArray("sources").getJSONObject(0).put("source","https://api.github.com/repos/author/patches/contents/other.json");
        reject(check,()->NewAppPlan.sourceRepository(wrongEndpoint),"arbitrary GitHub files are not mistaken for release patch sources");
        reject(check,()->NewAppPlan.build(choice,new JSONObject(original.toString()).put("versionName","2.0-beta"),null,personal),"block unstable version floors before creating a cloud profile");
        JSONObject release=new JSONObject().put("tag_name","v1.0").put("assets",new JSONArray().put(new JSONObject().put("name","patches.mpp")));
        check.test(GitHubClient.stablePatchBundleVersion(release).equals("v1.0"),"identify an unambiguous stable patch bundle");
        reject(check,()->GitHubClient.stablePatchBundleVersion(new JSONObject(release.toString()).put("prerelease",true)),"prerelease bundles cannot be accepted as stable");
        JSONObject ambiguous=new JSONObject(release.toString());ambiguous.getJSONArray("assets").put(new JSONObject().put("name","other.mpp"));
        reject(check,()->GitHubClient.stablePatchBundleVersion(ambiguous),"multiple bundles cannot silently select another Morphe source");
        JSONArray profiles=new JSONArray().put(new JSONObject().put("profile",new JSONObject().put("expectedPatchedCertificate",personal)));
        check.test(NewAppPlan.personalCertificate(profiles).equals(personal),"reuse public signing identity from existing MorpheFlow profiles");
        profiles.put(new JSONObject().put("profile",new JSONObject().put("expectedPatchedCertificate",repeat('c'))));
        reject(check,()->NewAppPlan.personalCertificate(profiles),"conflicting cloud signing identities require review");
        String link=NewAppPlan.obtainium("owner/repo",profile);
        JSONObject app=new JSONObject(android.net.Uri.parse(link).getPath().substring(1)),settings=new JSONObject(app.getString("additionalSettings"));
        check.test(settings.getBoolean("releaseDateAsVersion")&&!settings.getBoolean("versionDetection")&&settings.getString("installerMode").equals("shizuku"),"new app Obtainium handoff follows dated builds and existing installer mode");
        check.test(java.util.regex.Pattern.matches(settings.getString("apkFilterRegEx"),profile.getString("assetName"))&&!java.util.regex.Pattern.matches(settings.getString("apkFilterRegEx"),profile.getString("assetName").replace(".apk","Xapk")),"APK filter escapes the filename and matches only its exact asset");
        check.test(java.util.regex.Pattern.compile(settings.getString("filterReleaseTitlesByRegEx")).matcher("Example (+) 2.0").find()&&settings.getString("allowedSigningCertHashes").equals(personal),"release title escaping and signer pin survive handoff");
        java.io.File appFile=new java.io.File(context.getApplicationInfo().sourceDir);
        JSONObject actual=OriginalApkInfo.inspect(context,android.net.Uri.fromFile(appFile),context.getPackageName());
        check.test(actual.getString("package").equals(context.getPackageName())&&actual.getString("certificateSha256").matches("[0-9a-f]{64}"),"read real APK public identity using Android archive parser");
        check.test(actual.getLong("versionCode")>=7,"read real APK version floor");
        JSONObject installedIdentity=OriginalApkInfo.installed(context,context.getPackageName());
        check.test(actual.getString("certificateSha256").equals(installedIdentity.getString("certificateSha256"))&&actual.getJSONArray("certificateHistory").toString().equals(installedIdentity.getJSONArray("certificateHistory").toString()),"archive inspection retains the current signer and full verified rotation history");
        checkOriginalBundle(context, check, appFile, actual, ".apkm", "base.apk");
        checkOriginalBundle(context, check, appFile, actual, ".xapk", context.getPackageName() + ".apk");
        String[] leaked=context.getCacheDir().list((dir,name)->name.startsWith("morpheflow-original-")||name.startsWith("morpheflow-parts-"));
        check.test(leaked!=null&&leaked.length==0,"temporary original APK copy is removed after inspection");
        try(java.io.FileOutputStream file=new java.io.FileOutputStream(new java.io.File(context.getCacheDir(),"new-app-profile-fixture.json"))){file.write(profile.toString(2).getBytes(java.nio.charset.StandardCharsets.UTF_8));}
    }
    private static void checkOriginalBundle(android.content.Context context, AutomationChecks.Check check,
                                            java.io.File apk, JSONObject expected, String extension, String baseName) throws Exception {
        java.io.File bundle = java.io.File.createTempFile("original-fixture-", extension, context.getCacheDir());
        try {
            try (java.util.zip.ZipOutputStream zip = new java.util.zip.ZipOutputStream(new java.io.FileOutputStream(bundle))) {
                zip.putNextEntry(new java.util.zip.ZipEntry(baseName));
                java.nio.file.Files.copy(apk.toPath(), zip);
            }
            JSONObject actual = OriginalApkInfo.inspect(context, android.net.Uri.fromFile(bundle), context.getPackageName());
            check.test(actual.getString("package").equals(expected.getString("package"))
                && actual.getLong("versionCode") == expected.getLong("versionCode")
                && actual.getString("certificateSha256").equals(expected.getString("certificateSha256"))
                && actual.getInt("archiveParts") == 1, extension + " uses the original base APK identity");
            try (java.util.zip.ZipOutputStream zip = new java.util.zip.ZipOutputStream(new java.io.FileOutputStream(bundle))) {
                zip.putNextEntry(new java.util.zip.ZipEntry(baseName));
                java.nio.file.Files.copy(apk.toPath(), zip);
                zip.closeEntry();
                zip.putNextEntry(new java.util.zip.ZipEntry("split_config.arm64_v8a.apk"));
                java.io.ByteArrayOutputStream invalid = new java.io.ByteArrayOutputStream();
                try (java.util.zip.ZipOutputStream part = new java.util.zip.ZipOutputStream(invalid)) {
                    part.putNextEntry(new java.util.zip.ZipEntry("lib/arm64-v8a/libfixture.so"));
                    part.write(1);
                }
                invalid.writeTo(zip);
            }
            reject(check, () -> OriginalApkInfo.inspect(context, android.net.Uri.fromFile(bundle),
                context.getPackageName()), extension + " rejects an APK part without a manifest");
        } finally {
            bundle.delete();
        }
    }

    static void realOriginalArchives(android.content.Context context, AutomationChecks.Check check) throws Exception {
        for (String extension : new String[]{".xapk", ".apkm"}) {
            if (extension.equals(".xapk") && android.os.Build.VERSION.SDK_INT < 32) continue;
            java.io.File file = new java.io.File(context.getCacheDir(), "original" + extension);
            String pkg = extension.equals(".xapk") ? "com.vialsoft.radarbot_free" : "com.github.android";
            JSONObject actual = OriginalApkInfo.inspect(context, android.net.Uri.fromFile(file), pkg);
            check.test(pkg.equals(actual.getString("package")) && actual.getInt("archiveParts") > 1
                && actual.getLong("versionCode") > 0 && actual.getString("certificateSha256").matches("[a-f0-9]{64}"),
                extension + " reads an actual multi-APK package and its signed identity");
        }
    }

    interface Action {void run() throws Exception;}
    private static void reject(AutomationChecks.Check check,Action action,String name) throws Exception {boolean rejected=false;try{action.run();}catch(IllegalArgumentException|GitHubClient.GitHubFailure e){rejected=true;}check.test(rejected,name);}
    private static String repeat(char c){char[] chars=new char[64];java.util.Arrays.fill(chars,c);return new String(chars);}
}
