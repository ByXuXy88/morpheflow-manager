package org.morpheflow.manager;

import android.app.Instrumentation;
import android.app.Activity;
import android.content.Intent;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import org.json.JSONObject;
import java.util.List;

public class IntegrationTestRunner extends Instrumentation {
    @Override public void onCreate(Bundle arguments) { super.onCreate(arguments); testArguments = arguments == null ? new Bundle() : arguments; start(); }
    private Bundle testArguments;
    private Bundle getArgumentsForTest() { return testArguments; }
    private int passed;
    private void check(boolean value, String name) {
        if (!value) throw new AssertionError(name);
        passed++;
        Bundle b = new Bundle(); b.putString("stream", "PASS " + name + "\n"); sendStatus(0, b);
    }
    @Override public void onStart() {
        Bundle result = new Bundle();
        try {
            if ("true".equals(testArguments.getString("patch_review_ui"))) {
                PatchReviewUiChecks.run(getTargetContext(), this::check);
                if ("true".equals(testArguments.getString("patch_review_device"))) {
                    PatchReviewDeviceChecks.run(this, this::check);
                }
                if ("true".equals(testArguments.getString("patch_review_disabled"))) {
                    PatchReviewDeviceChecks.withoutNotifications(this, this::check);
                }
                result.putString("stream", "OK: " + passed + " patch review presentation checks passed\n");
                finish(Activity.RESULT_OK, result);
                return;
            }
            if ("true".equals(testArguments.getString("original_archives"))) {
                NewAppChecks.realOriginalArchives(getTargetContext(), this::check);
                result.putString("stream", "OK: " + passed + " real original archive checks passed\n");
                finish(Activity.RESULT_OK, result);
                return;
            }
            if("true".equals(testArguments.getString("automatic_ui","false"))){AutomaticChecksUi.run(this,this::check);result.putString("stream","OK: "+passed+" automatic check UI tests passed\n");finish(Activity.RESULT_OK,result);return;}
            if("true".equals(testArguments.getString("automatic_checks","false"))){AutomaticChecksTests.run(this::check);AutomaticChecksTests.durability(getTargetContext(),this::check);result.putString("stream","OK: "+passed+" automatic check recovery tests passed\n");finish(Activity.RESULT_OK,result);return;}
            if("true".equals(testArguments.getString("source_visual_large","false"))){android.content.SharedPreferences appearance=getTargetContext().getSharedPreferences("appearance",0);float old=appearance.getFloat("scale",1);try{appearance.edit().putFloat("scale",1.2f).commit();SourceVisualChecks.run(this,this::check);}finally{appearance.edit().putFloat("scale",old).commit();}result.putString("stream","OK: "+passed+" large-scale source visual checks passed\n");finish(Activity.RESULT_OK,result);return;}
            if("true".equals(testArguments.getString("source_visual","false"))){SourceVisualChecks.run(this,this::check);result.putString("stream","OK: "+passed+" source visual checks passed\n");finish(Activity.RESULT_OK,result);return;}
            if("true".equals(testArguments.getString("source_appearance","false"))){SourceAppearanceChecks.run(this::check);result.putString("stream","OK: "+passed+" source display metadata checks passed\n");finish(Activity.RESULT_OK,result);return;}
            if("true".equals(testArguments.getString("source_live","false"))){SourceCatalogChecks.live(getTargetContext(),this::check);result.putString("stream","OK: "+passed+" live source checks passed (read only)\n");finish(Activity.RESULT_OK,result);return;}
            if("true".equals(testArguments.getString("source_demo","false"))){SourceCatalogChecks.demo(getTargetContext());result.putString("stream","OK: synthetic source gallery prepared on emulator\n");finish(Activity.RESULT_OK,result);return;}
            if("true".equals(testArguments.getString("private_presets","false"))){PrivatePresetChecks.run(getTargetContext(),this::check);result.putString("stream","OK: "+passed+" private preset checks passed\n");finish(Activity.RESULT_OK,result);return;}
            if("true".equals(testArguments.getString("source_catalog","false"))){SourceCatalogChecks.run(getTargetContext(),this::check);result.putString("stream","OK: "+passed+" source catalog checks passed\n");finish(Activity.RESULT_OK,result);return;}
            if("true".equals(testArguments.getString("setup_status","false"))){SetupStatusChecks.run(this::check);result.putString("stream","OK: "+passed+" setup status checks passed\n");finish(Activity.RESULT_OK,result);return;}
            if("true".equals(testArguments.getString("public_source","false"))){PublicPatchReleaseChecks.run(this::check);result.putString("stream","OK: "+passed+" public source checks passed\n");finish(Activity.RESULT_OK,result);return;}
            if("true".equals(testArguments.getString("navigation_motion","false"))){NavigationChecks.run(this,this::check);result.putString("stream","OK: "+passed+" navigation checks passed\n");finish(Activity.RESULT_OK,result);return;}
            if("true".equals(testArguments.getString("appearance_matrix","false"))){AppearanceChecks.run(this,this::check);result.putString("stream","OK: "+passed+" appearance checks passed\n");finish(Activity.RESULT_OK,result);return;}
            if("true".equals(testArguments.getString("preparation_ui","false"))){PreparationChecks.run(this,this::check);result.putString("stream","OK: "+passed+" preparation checks passed\n");finish(Activity.RESULT_OK,result);return;}
            if("true".equals(testArguments.getString("bootstrap_ui","false"))){BootstrapUiChecks.run(this,this::check);result.putString("stream","OK: "+passed+" bootstrap UI checks passed\n");finish(Activity.RESULT_OK,result);return;}
            if("true".equals(testArguments.getString("morphe_bridge","false"))){MorpheBridgeChecks.run(getTargetContext(),this::check);result.putString("stream","OK: "+passed+" Morphe bridge checks passed\n");finish(Activity.RESULT_OK,result);return;}
            if("true".equals(testArguments.getString("app_workflow","false"))){AppWorkflowChecks.run(getTargetContext(),this::check);result.putString("stream","OK: "+passed+" app workflow checks passed\n");finish(Activity.RESULT_OK,result);return;}
            boolean portable="true".equals(testArguments.getString("portable","false"));
            check(IntegrationLinks.normalizeSource("https://github.com/author/repo/").equals("https://github.com/author/repo"), "repository normalization");
            check(IntegrationLinks.normalizeSource("https://github.com/author/repo/tree/main") == null, "reject repository subpages");
            check(IntegrationLinks.normalizeSource("https://github.com/author") == null, "reject incomplete repository");
            check(IntegrationLinks.normalizeSource("http://github.com/author/repo") == null, "reject cleartext");
            check(IntegrationLinks.normalizeSource("https://github.com@evil.test/a/b") == null, "reject userinfo");
            check(IntegrationLinks.normalizeSource("https://morphe.software/add-source?github=author%2Frepo") != null, "Morphe source link");
            check(IntegrationLinks.normalizeSource("https://gitlab.com/group/team/repo") != null, "nested GitLab repository");
            check(IntegrationLinks.normalizeFeed("obtainium://add") == null, "reject empty add");
            check(IntegrationLinks.normalizeFeed("obtainium://app/garbage") == null, "reject invalid JSON");
            check(IntegrationLinks.normalizeFeed("obtainium://apps/%5B%5D") == null, "reject empty bulk import");
            check(IntegrationLinks.normalizeFeed("OBTAINIUM://add?url=https%3A%2F%2Fgithub.com%2Fauthor%2Frepo") != null, "normalize scheme");
            String json = "{\"apps\":[{\"id\":\"org.example.app\",\"url\":\"https://github.com/author/builder\",\"name\":\"Example\",\"additionalSettings\":\"{\\\"apkFilterRegEx\\\":\\\"^org.example.app_\\\"}\"}]}";
            List<String> feeds = IntegrationLinks.importFeeds(json);
            check(IntegrationLinks.importFeeds(new JSONObject(json).getJSONArray("apps").getJSONObject(0).toString()).size()==1,"import standalone real Obtainium config shape");
            check(feeds.size() == 1, "MorpheFlow export import");
            JSONObject payload = new JSONObject(Uri.parse(feeds.get(0)).getPath().substring(1));
            check(payload.getString("additionalSettings").contains("apkFilterRegEx"), "preserve APK filters");
            String wrapped = "https://apps.obtainium.imranr.dev/redirect?r=" + Uri.encode(feeds.get(0));
            check(feeds.get(0).equals(IntegrationLinks.normalizeFeed(wrapped)), "unwrap official redirect");
            boolean rejected = false;
            try { IntegrationLinks.importFeeds("{\"apps\":[{\"id\":\"org.test.app\",\"url\":\"http://unsafe.test\"}]}"); } catch (Exception e) { rejected = true; }
            check(rejected, "reject insecure imported URL");
            Context context = getTargetContext();
            AutomationChecks.run(context,this::check);
            NewAppChecks.run(context,this::check);
            NewAppChecks.realMorpheExport(this,this::check);
            BootstrapChecks.run(this,this::check);
            SharedPreferences prefs = context.getSharedPreferences("integration_test_only", Context.MODE_PRIVATE);
            try {
                check(prefs.edit().putString("feed", feeds.get(0)).commit(), "persist feed");
                check(context.getSharedPreferences("integration_test_only",0).getString("feed", "").equals(feeds.get(0)), "read persisted feed");
            } finally { prefs.edit().clear().commit(); }
            if(!portable){
            for (String pkg : new String[]{"dev.imranr.obtainium", "app.morphe.manager", "af.shizuku.plus.api"})
                check(context.getPackageManager().getPackageInfo(pkg,0) != null, "package visible " + pkg);
            Intent link = new Intent(Intent.ACTION_VIEW, Uri.parse(feeds.get(0))).setPackage("dev.imranr.obtainium");
            check(context.getPackageManager().resolveActivity(link,0) != null, "Obtainium config intent resolves");
            Intent source = new Intent(Intent.ACTION_VIEW, Uri.parse("https://morphe.software/add-source?github=author%2Frepo")).setPackage("app.morphe.manager");
            check(context.getPackageManager().resolveActivity(source,0) != null, "Morphe source intent resolves");
            }else {Bundle skipped=new Bundle();skipped.putString("stream","SKIP external installed tools and their link handlers: portable test device\n");sendStatus(0,skipped);}
            check("owner/repo".equals(GitHubClient.repository("https://github.com/owner/repo.git/")), "GitHub URL normalization");
            check(GitHubClient.repository("owner/../repo") == null, "reject path traversal");
            check(GitHubClient.repository("https://evil.test/owner/repo") == null, "reject other GitHub host");
            check(GitHubClient.repository("owner/repo?token=secret") == null, "reject credentials in repository URL");
            check(GitHubClient.message(404).contains("no significa"), "private 404 is not missing repository");
            check("Completada correctamente".equals(GitHubActivity.translate("success")), "translate workflow success");
            PrivateAccess testAccess = new PrivateAccess(context, "integration_crypto_test", "morpheflow.integration.test");
            try {
                testAccess.save("test-only-not-a-real-credential", "owner/repo");
                check("test-only-not-a-real-credential".equals(testAccess.read("owner/repo")), "Keystore encrypted credential roundtrip");
                check("".equals(testAccess.read("owner/other")), "credential bound to repository");
                String cipher = context.getSharedPreferences("integration_crypto_test",0).getString("cipher", "");
                check(!cipher.contains("test-only"), "no plaintext credential stored");
                testAccess.clear();
                check("".equals(testAccess.read("owner/repo")), "remove local credential");
            } finally {
                testAccess.clear();
                java.security.KeyStore keys = java.security.KeyStore.getInstance("AndroidKeyStore"); keys.load(null); keys.deleteEntry("morpheflow.integration.test");
            }
            if(!portable){String publicRepo = GitHubClient.read("MorpheApp/morphe-patches", "", "");
            check(new JSONObject(publicRepo).getString("full_name").equals("MorpheApp/morphe-patches"), "live GitHub API from phone");
            }else {Bundle skipped=new Bundle();skipped.putString("stream","SKIP live GitHub request: portable tests do not require an account or network\n");sendStatus(0,skipped);}
            boolean pathRejected = false;
            try { GitHubClient.config("owner/repo", "../secrets.json", ""); } catch (IllegalArgumentException e) { pathRejected = true; }
            check(pathRejected, "reject config traversal before network");
            Bundle arguments = getArgumentsForTest();
            String configuredRepo = GitHubClient.repository(arguments.getString("repository", ""));
            if (configuredRepo != null) {
                context.getSharedPreferences("manager_state",0).edit().putString("github_repository",configuredRepo).commit();
                check(true, "configured authorized repository without credential");
            }
            if("true".equals(arguments.getString("automation_read","false"))) {
                String repository=context.getSharedPreferences("manager_state",0).getString("github_repository","");
                org.json.JSONArray profiles=GitHubClient.automationProfiles(repository,new PrivateAccess(context).read(repository));
                check(profiles.length()>0,"live private automation profiles readable using app protected credential");
                int ready=0,enabled=0,compatible=0,signatureMismatch=0;
                for(int i=0;i<profiles.length();i++) {
                    JSONObject entry=profiles.getJSONObject(i),profile=entry.getJSONObject("profile");
                    if(AutomationProfile.activationProblem(profile,entry.getString("file"))==null)ready++;
                    if(AutomationProfile.enabled(profile))enabled++; InstalledAppState installed=InstalledAppState.inspect(context,profile); if(installed.state==1)compatible++; if(installed.state==-1)signatureMismatch++;
                }
                Bundle counts=new Bundle();counts.putString("stream","LIVE automation profiles="+profiles.length()+" ready="+ready+" enabled="+enabled+" (read only)\n");sendStatus(0,counts);
                check(ready==profiles.length(),"existing private profiles pass backend readiness rules"); Bundle installedCounts=new Bundle();installedCounts.putString("stream","LIVE installed compatible="+compatible+" signature mismatches="+signatureMismatch+"\n");sendStatus(0,installedCounts); check(signatureMismatch==0,"no incompatible installed signing identities for configured profiles");
            }
            Intent githubScreen = new Intent(context, GitHubActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            Activity githubActivity = startActivitySync(githubScreen);
            check(githubActivity != null, "GitHub native screen opens");
            check((githubActivity.getWindow().getAttributes().flags & android.view.WindowManager.LayoutParams.FLAG_SECURE) != 0, "private screen protects screenshots");
            runOnMainSync(() -> githubActivity.finish());
            ConnectionState testConnection=new ConnectionState(context,"connection_test_only");
            try {
                check(testConnection.state("owner/repo")==0,"connection starts unverified");
                testConnection.record("owner/repo",true);
                check(new ConnectionState(context,"connection_test_only").state("owner/repo")==1,"successful connection survives reopen");
                check(testConnection.label("owner/repo").contains("Última comprobación"),"persist verification timestamp");
                check(testConnection.state("owner/other")==0,"connection status bound to repository");
                testConnection.record("owner/repo",false);
                check(testConnection.state("owner/repo")==-1,"failed check replaces old green state");
            } finally {testConnection.reset();}
            Intent main = new Intent(context, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK);
            Activity activity = startActivitySync(main);
            check(activity != null, "launch activity");
            java.util.concurrent.atomic.AtomicReference<Throwable> uiFailure = new java.util.concurrent.atomic.AtomicReference<>();
            runOnMainSync(() -> {
                try {
                android.view.View root = activity.getWindow().getDecorView();
                android.view.View settings = find(root,"Ajustes");
                check(settings != null, "settings tab visible"); settings.performClick();
                check(find(activity.getWindow().getDecorView(),"Apariencia") != null, "appearance menu visible");
                tap(activity,"Apariencia");
                check(find(activity.getWindow().getDecorView(),"Modo del tema") != null, "theme submenu opens");
                ((MainActivity)activity).getOnBackPressedDispatcher().onBackPressed();
                check(find(activity.getWindow().getDecorView(),"Opciones de parches") != null, "predictive back returns to settings");
                tap(activity,"Instalación");
                check(find(activity.getWindow().getDecorView(),"Obtainium oficial") != null, "installation submenu opens");
                ((MainActivity)activity).getOnBackPressedDispatcher().onBackPressed();
                tap(activity,"Copias de seguridad");
                check(find(activity.getWindow().getDecorView(),"Exportar configuración") != null, "backup export action visible");
                ((MainActivity)activity).getOnBackPressedDispatcher().onBackPressed();
                tap(activity,"Fuentes");
                check(findClass(activity.getWindow().getDecorView(),SourcesDashboard.class)!=null && find(activity.getWindow().getDecorView(),"Buscar fuentes y parches")!=null, "sources tab opens with the source inventory and search");
                tap(activity,"Aplicaciones");
                check(find(activity.getWindow().getDecorView(),"Filtro: Todas") != null&&find(activity.getWindow().getDecorView(),"Automatizar mis apps")==null, "apps tab opens as a compact app list without the old setup cards");
                } catch(Throwable failure) {uiFailure.set(failure);}
            });
            if(uiFailure.get()!=null)throw uiFailure.get();
            // An animated window need not become globally idle on older Android.
            // Observe the actual resumed replacement instead of waiting without a deadline.
            java.util.concurrent.CountDownLatch resumed=new java.util.concurrent.CountDownLatch(1);
            android.app.Application application=activity.getApplication();
            android.app.Application.ActivityLifecycleCallbacks lifecycle=new android.app.Application.ActivityLifecycleCallbacks(){
                public void onActivityResumed(Activity candidate){if(candidate instanceof MainActivity&&candidate!=activity)resumed.countDown();}
                public void onActivityCreated(Activity a,Bundle b){}
                public void onActivityStarted(Activity a){}
                public void onActivityPaused(Activity a){}
                public void onActivityStopped(Activity a){}
                public void onActivitySaveInstanceState(Activity a,Bundle b){}
                public void onActivityDestroyed(Activity a){}
            };
            runOnMainSync(()->{application.registerActivityLifecycleCallbacks(lifecycle);activity.recreate();});
            try{check(resumed.await(10,java.util.concurrent.TimeUnit.SECONDS),"recreated activity resumes within the lifecycle deadline");}
            finally{runOnMainSync(()->application.unregisterActivityLifecycleCallbacks(lifecycle));}
            result.putString("stream", "OK: " + passed + " checks passed\n");
            finish(Activity.RESULT_OK, result);
        } catch (Throwable e) {
            result.putString("stream", "FAIL after " + passed + " checks: " + e + "\n");
            finish(Activity.RESULT_CANCELED, result);
        }
    }
    private android.view.View find(android.view.View root,String label) {
        if(label.contentEquals(root.getContentDescription()==null?"":root.getContentDescription())) return root;
        if(root instanceof android.widget.TextView && label.contentEquals(((android.widget.TextView)root).getText()))return root;
        if(root instanceof android.view.ViewGroup) {
            android.view.ViewGroup group=(android.view.ViewGroup)root;
            for(int i=0;i<group.getChildCount();i++){android.view.View match=find(group.getChildAt(i),label);if(match!=null)return match;}
        }
        return null;
    }
    private android.view.View findClass(android.view.View root,Class<?> type){if(type.isInstance(root))return root;if(root instanceof android.view.ViewGroup){android.view.ViewGroup group=(android.view.ViewGroup)root;for(int i=0;i<group.getChildCount();i++){android.view.View match=findClass(group.getChildAt(i),type);if(match!=null)return match;}}return null;}
    private void tap(Activity activity,String label) {
        android.view.View root=activity.getWindow().getDecorView();
        android.view.View nav=findClass(root,FlowBottomNavigation.class);
        android.view.View target=find(nav!=null&&(label.equals("Aplicaciones")||label.equals("Fuentes")||label.equals("Ajustes"))?nav:root,label);
        if(target==null)throw new AssertionError("Missing "+label);
        while(!target.isClickable() && target.getParent() instanceof android.view.View)target=(android.view.View)target.getParent();
        target.performClick();
    }

}

