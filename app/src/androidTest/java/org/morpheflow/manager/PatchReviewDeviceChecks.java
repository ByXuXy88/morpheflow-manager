package org.morpheflow.manager;

import android.app.Instrumentation;
import android.app.UiAutomation;
import android.content.Context;
import android.content.Intent;
import android.os.ParcelFileDescriptor;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.io.InputStream;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import org.json.JSONArray;
import org.json.JSONObject;

/** Emulator-only fixtures for exercising the real Android shade and review screen, offline. */
final class PatchReviewDeviceChecks {
    private static final String MUSIC = "a".repeat(64);
    private static final String REDDIT = "b".repeat(64);
    private static final String FRESH = "c".repeat(64);

    static void run(Instrumentation test, BiConsumer<Boolean,String> check) throws Exception {
        Context context=test.getTargetContext();
        if (!android.os.Build.PRODUCT.startsWith("sdk_") ||
            !"ranchu".equals(android.os.Build.HARDWARE)) throw new AssertionError("Emulator required");
        UiAutomation ui=test.getUiAutomation();
        android.app.NotificationManager notifications=context.getSystemService(android.app.NotificationManager.class);
        notifications.cancelAll();
        context.getSharedPreferences("patch_review_notifications",Context.MODE_PRIVATE).edit().clear().commit();
        shell(ui,"cmd statusbar collapse");
        shell(ui,"cmd appops set " + context.getPackageName() + " POST_NOTIFICATION allow");
        JSONObject music=proposal(MUSIC,"YouTube Music","9.35.54")
            .put("kept",new JSONArray().put(patch("Downloads","Añade controles para descargar.")
                .put("previousName","Save downloads")))
            .put("removed",new JSONArray().put(patch("Sonos Cast","Envía el audio a un equipo Sonos.")))
            .put("added",new JSONArray().put(patch("Third-party lyrics","Permite usar fuentes de letras externas.")));
        JSONObject reddit=proposal(REDDIT,"Reddit","2026.40.0")
            .put("blockers",new JSONArray().put("Falta la dependencia imprescindible: Download location."));
        store(context,music,reddit);
        check.accept(PatchReviewNotifications.notify(context,music),"Music posts an Android notification");
        check.accept(PatchReviewNotifications.notify(context,reddit),"Reddit posts an independent Android notification");
        check.accept(!PatchReviewNotifications.notify(context,music),"same exact candidate does not notify twice");
        long matching=java.util.Arrays.stream(notifications.getActiveNotifications())
            .filter(row->MUSIC.equals(row.getTag())||REDDIT.equals(row.getTag()))
            .filter(row->row.getNotification().contentIntent!=null).count();
        check.accept(matching==2,"two native notifications are active with independent detail actions");
        android.app.Activity musicPage=test.startActivitySync(PatchReviewActivity.detailIntent(context,MUSIC)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        check.accept(view(test,musicPage,"YouTube Music")!=null&&view(test,musicPage,"Se mantienen")!=null
            &&view(test,musicPage,"Se quitan")!=null&&view(test,musicPage,"Se añaden")!=null,
            "Music detail renders all three lists on Android");
        android.app.Activity redditPage=test.startActivitySync(PatchReviewActivity.detailIntent(context,REDDIT)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        View accept=view(test,redditPage,"Aceptar este candidato");
        check.accept(view(test,redditPage,"Falta la dependencia imprescindible: Download location.")!=null
            &&view(test,redditPage,"Conservar mi versión")!=null&&accept!=null&&!accept.isEnabled(),
            "missing dependency disables acceptance");
    }

    static void withoutNotifications(Instrumentation test,BiConsumer<Boolean,String> check) throws Exception {
        Context context=test.getTargetContext();
        if (!android.os.Build.PRODUCT.startsWith("sdk_") ||
            !"ranchu".equals(android.os.Build.HARDWARE)) throw new AssertionError("Emulator required");
        check.accept(!PatchReviewNotifications.enabled(context),"Android has notification permission disabled");
        JSONObject fresh=proposal(FRESH,"Aplicación recién añadida","1.0");
        store(context,proposal(MUSIC,"YouTube Music","9.35.54"),proposal(REDDIT,"Reddit","2026.40.0"),fresh);
        check.accept(!PatchReviewNotifications.notify(context,fresh),"disabled Android notification permission suppresses posts");
        android.app.Activity inbox=test.startActivitySync(new Intent(context,PatchReviewActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        check.accept(view(test,inbox,"Aplicación recién añadida · 1.0")!=null
            &&view(test,inbox,"Los avisos de Android están desactivados. Las propuestas siguen disponibles aquí.")!=null,
            "offline inbox includes a fresh profile even with notifications disabled");
    }

    private static JSONObject proposal(String id,String name,String version) throws Exception {
        return new JSONObject().put("id",id).put("appName",name).put("previousVersion",version)
            .put("candidateVersion",version).put("candidateVersionCode",1).put("status","pending")
            .put("referenceKind","last-published").put("referenceSelectionKind","effective")
            .put("installedMatched",false).put("kept",new JSONArray()).put("removed",new JSONArray())
            .put("added",new JSONArray()).put("blockers",new JSONArray());
    }

    private static JSONObject patch(String name,String description) throws Exception {
        return new JSONObject().put("name",name).put("description",description);
    }

    private static void store(Context context,JSONObject... rows) {
        JSONArray inbox=new JSONArray();
        for(JSONObject row:rows)inbox.put(row);
        if(!context.getSharedPreferences("patch_review_inbox",Context.MODE_PRIVATE).edit()
            .putString(AppCatalog.repository(context),inbox.toString()).commit())throw new AssertionError("Fixture not saved");
    }

    private static View view(Instrumentation test,android.app.Activity activity,String text) {
        AtomicReference<View> result=new AtomicReference<>();
        test.runOnMainSync(()->result.set(find(activity.findViewById(android.R.id.content),text)));
        return result.get();
    }

    private static View find(View view,String text) {
        if(view instanceof TextView && text.contentEquals(((TextView)view).getText()))return view;
        if(view instanceof ViewGroup){
            ViewGroup group=(ViewGroup)view;
            for(int i=0;i<group.getChildCount();i++){
                View found=find(group.getChildAt(i),text);
                if(found!=null)return found;
            }
        }
        return null;
    }

    private static void shell(UiAutomation ui,String command) throws Exception {
        try(InputStream result=new ParcelFileDescriptor.AutoCloseInputStream(ui.executeShellCommand(command))){
            result.transferTo(java.io.OutputStream.nullOutputStream());
        }
    }
}
